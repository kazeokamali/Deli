package com.example.takeout.server.notification.internal;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.model.notification.NotificationOutbox;
import com.example.takeout.model.notification.NotificationOutboxItemResponse;
import com.example.takeout.model.notification.NotificationOutboxStatsResponse;
import com.example.takeout.model.notification.NotificationOutboxStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class NotificationOutboxAdminService {
    private final NotificationOutboxMapper mapper;
    private final ApplicationEventPublisher eventPublisher;

    public NotificationOutboxAdminService(
            NotificationOutboxMapper mapper,
            ApplicationEventPublisher eventPublisher
    ) {
        this.mapper = mapper;
        this.eventPublisher = eventPublisher;
    }

    public NotificationOutboxStatsResponse stats() {
        return new NotificationOutboxStatsResponse(
                count(NotificationOutboxStatus.PENDING),
                count(NotificationOutboxStatus.PROCESSING),
                count(NotificationOutboxStatus.PUBLISHED),
                count(NotificationOutboxStatus.DEAD)
        );
    }

    public List<NotificationOutboxItemResponse> findRecent(
            NotificationOutboxStatus status,
            int limit
    ) {
        return mapper.findRecentByStatus(status, limit).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public void replayDead(long id) {
        if (mapper.replayDead(id, LocalDateTime.now()) != 1) {
            NotificationOutbox existing = mapper.selectById(id);
            if (existing == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "outbox message not found");
            }
            throw new BusinessException(ErrorCode.CONFLICT, "only dead messages can be replayed");
        }
        eventPublisher.publishEvent(new OutboxReadyEvent(id));
    }

    private long count(NotificationOutboxStatus status) {
        return mapper.selectCount(Wrappers.<NotificationOutbox>lambdaQuery()
                .eq(NotificationOutbox::getStatus, status));
    }

    private NotificationOutboxItemResponse toResponse(NotificationOutbox outbox) {
        return new NotificationOutboxItemResponse(
                outbox.getId(),
                outbox.getEventId(),
                outbox.getAggregateType(),
                outbox.getAggregateId(),
                outbox.getEventType(),
                outbox.getAudience(),
                outbox.getStatus(),
                outbox.getAttemptCount(),
                outbox.getNextAttemptAt(),
                outbox.getLastError(),
                outbox.getCreatedAt(),
                outbox.getPublishedAt()
        );
    }
}
