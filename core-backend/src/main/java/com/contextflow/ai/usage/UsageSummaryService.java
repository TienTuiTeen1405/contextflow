package com.contextflow.ai.usage;

import com.contextflow.ai.dto.UsageSummaryResponse;
import com.contextflow.ai.dto.UsageSummaryResponse.QuotaView;
import com.contextflow.ai.usage.UsageSummaryRepository.CounterTotals;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.identity.service.CurrentUserProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UsageSummaryService {
    private static final Pattern PERIOD_PATTERN = Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");
    private static final int RECENT_LIMIT = 50;

    private final CurrentUserProvider currentUserProvider;
    private final UsageSummaryRepository summaryRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public UsageSummaryResponse getSummary(String periodYmParam) {
        UUID userId = currentUserProvider.getCurrentUserId();
        YearMonth period = resolvePeriod(periodYmParam);
        String periodYm = period.toString();

        Instant fromInclusive = period.atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant toExclusive =
                period.plusMonths(1).atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC);

        CounterTotals totals =
                summaryRepository
                        .findUserCounter(userId, periodYm)
                        .orElse(new CounterTotals(0L, 0L, 0L));
        long totalTokens = totals.getInputTokens() + totals.getOutputTokens();

        Optional<Long> maxMonthlyOpt = summaryRepository.findEffectiveMonthlyTokenLimit(userId);
        QuotaView quota =
                QuotaView.builder()
                        .maxMonthlyTokens(maxMonthlyOpt.orElse(null))
                        .quotaRemainingTokens(
                                maxMonthlyOpt
                                        .map(limit -> Math.max(0L, limit - totalTokens))
                                        .orElse(null))
                        .build();

        return UsageSummaryResponse.builder()
                .periodYm(periodYm)
                .totalInputTokens(totals.getInputTokens())
                .totalOutputTokens(totals.getOutputTokens())
                .totalTokens(totalTokens)
                .totalRequests(totals.getRequests())
                .quota(quota)
                .byProject(summaryRepository.aggregateByProject(userId, fromInclusive, toExclusive))
                .byTaskType(
                        summaryRepository.aggregateByTaskType(userId, fromInclusive, toExclusive))
                .recentRecords(
                        summaryRepository.findRecentRecords(
                                userId, fromInclusive, toExclusive, RECENT_LIMIT))
                .build();
    }

    private YearMonth resolvePeriod(String periodYmParam) {
        if (periodYmParam == null || periodYmParam.isBlank()) {
            return YearMonth.now(clock.withZone(ZoneOffset.UTC));
        }
        String trimmed = periodYmParam.trim();
        if (!PERIOD_PATTERN.matcher(trimmed).matches()) {
            throw ApiProblem.invalid("periodYm must follow YYYY-MM.");
        }
        try {
            return YearMonth.parse(trimmed);
        } catch (DateTimeParseException ex) {
            throw ApiProblem.invalid("periodYm must follow YYYY-MM.");
        }
    }
}
