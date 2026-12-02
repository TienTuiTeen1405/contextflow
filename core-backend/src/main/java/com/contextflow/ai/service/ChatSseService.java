package com.contextflow.ai.service;

import com.contextflow.ai.repository.AiRequestEventRecord;
import com.contextflow.ai.repository.AiRequestEventRepository;
import com.contextflow.ai.repository.ChatRequestRepository;
import com.contextflow.ai.repository.ChatRequestRepository.OwnedRequestStatusRow;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.identity.service.CurrentUserProvider;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class ChatSseService {
    private static final Duration EVENT_TTL = Duration.ofHours(24);
    private static final Set<String> TERMINAL_EVENTS =
            Set.of("assistant.completed", "request.failed", "request.cancelled");
    private static final Set<String> TERMINAL_STATUSES = Set.of("COMPLETED", "FAILED", "CANCELLED");

    private final CurrentUserProvider currentUserProvider;
    private final ChatRequestRepository chatRequestRepository;
    private final AiRequestEventRepository eventRepository;
    private final SseEventBroadcaster broadcaster;
    private final Clock clock;
    private final long heartbeatSeconds;
    private final ScheduledExecutorService heartbeatExecutor = Executors.newScheduledThreadPool(2);

    public ChatSseService(
            CurrentUserProvider currentUserProvider,
            ChatRequestRepository chatRequestRepository,
            AiRequestEventRepository eventRepository,
            SseEventBroadcaster broadcaster,
            Clock clock,
            @Value("${contextflow.ai.sse.heartbeat-seconds:15}") long heartbeatSeconds) {
        this.currentUserProvider = currentUserProvider;
        this.chatRequestRepository = chatRequestRepository;
        this.eventRepository = eventRepository;
        this.broadcaster = broadcaster;
        this.clock = clock;
        this.heartbeatSeconds = Math.max(1L, heartbeatSeconds);
    }

    @PreDestroy
    public void shutdown() {
        heartbeatExecutor.shutdownNow();
    }

    public SseEmitter streamEvents(UUID requestId, String cursorParam, String lastEventIdHeader) {
        UUID userId = currentUserProvider.getCurrentUserId();
        OwnedRequestStatusRow row =
                chatRequestRepository
                        .findOwnedRequestStatus(requestId, userId)
                        .filter(found -> !"DELETED".equals(found.getProjectStatus()))
                        .orElseThrow(ApiProblem::missing);

        if ("DELETING".equals(row.getProjectStatus())) {
            throw new ApiProblem(ErrorCode.PROJECT_DELETING, "Project is being deleted.");
        }

        Instant finishedAt = row.getResponse().getFinishedAt();
        if (finishedAt != null && clock.instant().isAfter(finishedAt.plus(EVENT_TTL))) {
            throw new ApiProblem(
                    ErrorCode.SSE_CURSOR_EXPIRED, "SSE event stream has expired after 24 hours.");
        }

        long afterEventId = parseCursor(lastEventIdHeader, cursorParam);
        long committedLastEventId = row.getResponse().getLastEventId();
        if (afterEventId > committedLastEventId) {
            throw new ApiProblem(
                    ErrorCode.INVALID_SSE_CURSOR, "SSE cursor exceeds the latest committed event.");
        }

        SseSession session = new SseSession(afterEventId);
        // Subscribe before reading backlog so no live event falls into the handoff gap.
        Runnable unsubscribe = broadcaster.subscribe(requestId, session::onLiveEvent);
        ScheduledFuture<?> heartbeatTask =
                heartbeatExecutor.scheduleAtFixedRate(
                        session::sendHeartbeat,
                        heartbeatSeconds,
                        heartbeatSeconds,
                        TimeUnit.SECONDS);

        session.attachTeardown(() -> {
            heartbeatTask.cancel(false);
            unsubscribe.run();
        });

        List<AiRequestEventRecord> backlog =
                eventRepository.findEventsAfter(requestId, afterEventId);
        session.finishReplay(backlog, TERMINAL_STATUSES.contains(row.getResponse().getStatus()));
        return session.emitter;
    }

    private static long parseCursor(String lastEventIdHeader, String cursorParam) {
        String raw =
                lastEventIdHeader != null && !lastEventIdHeader.isBlank()
                        ? lastEventIdHeader.trim()
                        : (cursorParam != null && !cursorParam.isBlank()
                                ? cursorParam.trim()
                                : null);
        if (raw == null) {
            return 0L;
        }
        try {
            long parsed = Long.parseLong(raw);
            if (parsed < 0L) {
                throw new ApiProblem(
                        ErrorCode.INVALID_SSE_CURSOR, "SSE cursor must be non-negative.");
            }
            return parsed;
        } catch (NumberFormatException ex) {
            throw new ApiProblem(ErrorCode.INVALID_SSE_CURSOR, "SSE cursor must be numeric.");
        }
    }

    private static final class SseSession {
        private final SseEmitter emitter = new SseEmitter(0L);
        private final List<AiRequestEventRecord> bufferedLive = new ArrayList<>();
        private Runnable teardown = () -> {};
        private boolean replaying = true;
        private boolean closed;
        private long lastSentEventId;

        private SseSession(long afterEventId) {
            this.lastSentEventId = afterEventId;
        }

        private synchronized void attachTeardown(Runnable action) {
            this.teardown = action;
            Runnable once =
                    () -> {
                        synchronized (SseSession.this) {
                            if (closed) {
                                return;
                            }
                            closed = true;
                        }
                        teardown.run();
                    };
            emitter.onCompletion(once);
            emitter.onTimeout(() -> {
                once.run();
                emitter.complete();
            });
            emitter.onError(ex -> once.run());
        }

        private synchronized void finishReplay(
                List<AiRequestEventRecord> backlog, boolean initiallyTerminal) {
            if (closed) {
                return;
            }
            boolean sawTerminal = deliverBatch(backlog);
            if (!closed && !sawTerminal && !bufferedLive.isEmpty()) {
                sawTerminal = deliverBatch(bufferedLive);
            }
            bufferedLive.clear();
            replaying = false;
            if (!closed && (sawTerminal || initiallyTerminal)) {
                closeCleanly();
            }
        }

        private synchronized void onLiveEvent(AiRequestEventRecord event) {
            if (closed) {
                return;
            }
            if (replaying) {
                bufferedLive.add(event);
                return;
            }
            if (sendSingle(event) && TERMINAL_EVENTS.contains(event.getEventType())) {
                closeCleanly();
            }
        }

        private synchronized void sendHeartbeat() {
            if (closed || replaying) {
                return;
            }
            try {
                emitter.send(SseEmitter.event().comment(" keep-alive"));
            } catch (IOException | IllegalStateException ex) {
                closeCleanly();
            }
        }

        private boolean deliverBatch(List<AiRequestEventRecord> events) {
            for (AiRequestEventRecord event : events) {
                if (!sendSingle(event)) {
                    return false;
                }
                if (TERMINAL_EVENTS.contains(event.getEventType())) {
                    return true;
                }
            }
            return false;
        }

        private boolean sendSingle(AiRequestEventRecord event) {
            if (closed || event.getEventId() <= lastSentEventId) {
                return !closed;
            }
            try {
                emitter.send(
                        SseEmitter.event()
                                .id(String.valueOf(event.getEventId()))
                                .name(event.getEventType())
                                .data(event.getPayloadJson(), MediaType.APPLICATION_JSON));
                lastSentEventId = event.getEventId();
                return true;
            } catch (IOException | IllegalStateException ex) {
                closeCleanly();
                return false;
            }
        }

        private void closeCleanly() {
            if (closed) {
                return;
            }
            closed = true;
            teardown.run();
            emitter.complete();
        }
    }
}
