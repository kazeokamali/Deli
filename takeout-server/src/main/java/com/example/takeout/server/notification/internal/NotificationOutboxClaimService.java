package com.example.takeout.server.notification.internal;

import com.example.takeout.model.notification.NotificationOutbox;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationOutboxClaimService {
    private final NotificationOutboxMapper mapper;
    private final NotificationOutboxProperties properties;

    public NotificationOutboxClaimService(
            NotificationOutboxMapper mapper,
            NotificationOutboxProperties properties
    ) {
        this.mapper = mapper;
        this.properties = properties;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public List<NotificationOutbox> claimAvailable(String workerId) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime staleBefore = now.minus(properties.lockTimeout());
        List<NotificationOutbox> claimed = new ArrayList<>();
        for (NotificationOutbox candidate : mapper.findDispatchCandidates(
                now,
                staleBefore,
                properties.batchSize()
        )) {
            if (mapper.claimDue(candidate.getId(), workerId, now, staleBefore) == 1) {
                claimed.add(mapper.selectById(candidate.getId()));
            }
        }
        return claimed;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public NotificationOutbox claimById(long id, String workerId) {
        LocalDateTime now = LocalDateTime.now();
        return mapper.claimReady(id, workerId, now) == 1
                ? mapper.selectById(id)
                : null;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markPublished(long id, String workerId) {
        mapper.markPublished(id, workerId, LocalDateTime.now());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(
            NotificationOutbox message,
            String workerId,
            String error,
            Duration retryDelay
    ) {
        if (message.getAttemptCount() >= properties.maxAttempts()) {
            mapper.markDead(message.getId(), workerId, error);
            return;
        }
        mapper.reschedule(
                message.getId(),
                workerId,
                LocalDateTime.now().plus(retryDelay),
                error
        );
    }
}
