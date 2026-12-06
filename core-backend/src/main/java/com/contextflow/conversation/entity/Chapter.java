package com.contextflow.conversation.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.*;

@Entity
@Table(name = "chapters", schema = "contextflow")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Chapter {
    @Id private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID projectId;

    @Column(nullable = false, updatable = false)
    private UUID conversationId;

    @Column(nullable = false, updatable = false)
    private UUID mainStageId;

    private String title;
    private int displayOrder;
    private Long startSequenceNo;
    private Long endSequenceNo;
    private long sourceRevision;
    private Instant updatedAt;

    @Column(updatable = false)
    private Instant createdAt;
}
