package com.example.takeout.server.notification.internal;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.takeout.model.notification.NotificationOutbox;
import com.example.takeout.model.notification.NotificationOutboxStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface NotificationOutboxMapper extends BaseMapper<NotificationOutbox> {
    @Select("""
            SELECT id, event_id, aggregate_type, aggregate_id, event_type, audience,
                   payload, status, attempt_count, next_attempt_at, locked_at,
                   locked_by, last_error, created_at, published_at
            FROM notification_outbox
            WHERE (status = 'PENDING' AND next_attempt_at <= #{now})
               OR (status = 'PROCESSING' AND locked_at <= #{staleBefore})
            ORDER BY created_at, id
            LIMIT #{limit}
            """)
    List<NotificationOutbox> findDispatchCandidates(
            @Param("now") LocalDateTime now,
            @Param("staleBefore") LocalDateTime staleBefore,
            @Param("limit") int limit
    );

    @Update("""
            UPDATE notification_outbox
            SET status = 'PROCESSING',
                attempt_count = attempt_count + 1,
                locked_at = #{now},
                locked_by = #{workerId}
            WHERE id = #{id}
              AND ((status = 'PENDING' AND next_attempt_at <= #{now})
                OR (status = 'PROCESSING' AND locked_at <= #{staleBefore}))
            """)
    int claimDue(
            @Param("id") long id,
            @Param("workerId") String workerId,
            @Param("now") LocalDateTime now,
            @Param("staleBefore") LocalDateTime staleBefore
    );

    @Update("""
            UPDATE notification_outbox
            SET status = 'PROCESSING',
                attempt_count = attempt_count + 1,
                locked_at = #{now},
                locked_by = #{workerId}
            WHERE id = #{id} AND status = 'PENDING'
            """)
    int claimReady(
            @Param("id") long id,
            @Param("workerId") String workerId,
            @Param("now") LocalDateTime now
    );

    @Update("""
            UPDATE notification_outbox
            SET status = 'PUBLISHED',
                published_at = #{now},
                locked_at = NULL,
                locked_by = NULL,
                last_error = NULL
            WHERE id = #{id}
              AND status = 'PROCESSING'
              AND locked_by = #{workerId}
            """)
    int markPublished(
            @Param("id") long id,
            @Param("workerId") String workerId,
            @Param("now") LocalDateTime now
    );

    @Update("""
            UPDATE notification_outbox
            SET status = 'PENDING',
                next_attempt_at = #{nextAttemptAt},
                locked_at = NULL,
                locked_by = NULL,
                last_error = #{lastError}
            WHERE id = #{id}
              AND status = 'PROCESSING'
              AND locked_by = #{workerId}
            """)
    int reschedule(
            @Param("id") long id,
            @Param("workerId") String workerId,
            @Param("nextAttemptAt") LocalDateTime nextAttemptAt,
            @Param("lastError") String lastError
    );

    @Update("""
            UPDATE notification_outbox
            SET status = 'DEAD',
                locked_at = NULL,
                locked_by = NULL,
                last_error = #{lastError}
            WHERE id = #{id}
              AND status = 'PROCESSING'
              AND locked_by = #{workerId}
            """)
    int markDead(
            @Param("id") long id,
            @Param("workerId") String workerId,
            @Param("lastError") String lastError
    );

    @Update("""
            UPDATE notification_outbox
            SET status = 'PENDING',
                attempt_count = 0,
                next_attempt_at = #{now},
                locked_at = NULL,
                locked_by = NULL,
                last_error = NULL,
                published_at = NULL
            WHERE id = #{id} AND status = 'DEAD'
            """)
    int replayDead(@Param("id") long id, @Param("now") LocalDateTime now);

    @Select("""
            SELECT id, event_id, aggregate_type, aggregate_id, event_type, audience,
                   payload, status, attempt_count, next_attempt_at, locked_at,
                   locked_by, last_error, created_at, published_at
            FROM notification_outbox
            WHERE status = #{status}
            ORDER BY id DESC
            LIMIT #{limit}
            """)
    List<NotificationOutbox> findRecentByStatus(
            @Param("status") NotificationOutboxStatus status,
            @Param("limit") int limit
    );
}
