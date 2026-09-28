package com.example.takeout.server.notification;

import static com.example.takeout.server.notification.internal.RealtimeNotificationListener.ADMIN_ORDER_TOPIC;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.takeout.model.notification.NotificationOutbox;
import com.example.takeout.model.notification.NotificationOutboxStatus;
import com.example.takeout.model.notification.OrderNotificationResponse;
import com.example.takeout.model.notification.OrderNotificationType;
import com.example.takeout.model.order.CustomerOrder;
import com.example.takeout.model.order.OrderStatus;
import com.example.takeout.model.order.PaymentStatus;
import com.example.takeout.server.TakeoutApplication;
import com.example.takeout.server.notification.internal.NotificationOutboxAdminService;
import com.example.takeout.server.notification.internal.NotificationOutboxClaimService;
import com.example.takeout.server.notification.internal.NotificationOutboxMapper;
import com.example.takeout.server.notification.internal.ReliableNotificationDispatcher;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(classes = TakeoutApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReliableNotificationOutboxTest {
    @Autowired
    private OrderNotificationPublisher publisher;

    @Autowired
    private NotificationOutboxMapper outboxMapper;

    @Autowired
    private NotificationOutboxClaimService claimService;

    @Autowired
    private ReliableNotificationDispatcher dispatcher;

    @Autowired
    private NotificationOutboxAdminService adminService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SimpMessagingTemplate messagingTemplate;

    private TransactionTemplate transactions;

    @BeforeEach
    void setUp() {
        transactions = new TransactionTemplate(transactionManager);
        jdbcTemplate.update("DELETE FROM notification_outbox");
        clearInvocations(messagingTemplate);
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM notification_outbox");
    }

    @Test
    void committedBusinessTransactionShouldPersistThenPublishEvent() throws Exception {
        publishInTransaction();

        NotificationOutbox outbox = onlyOutbox();
        assertThat(outbox.getStatus()).isEqualTo(NotificationOutboxStatus.PUBLISHED);
        assertThat(outbox.getAttemptCount()).isEqualTo(1);
        assertThat(outbox.getPublishedAt()).isNotNull();
        OrderNotificationResponse payload = objectMapper.readValue(
                outbox.getPayload(),
                OrderNotificationResponse.class
        );
        assertThat(payload.eventId()).isEqualTo(outbox.getEventId());
        verify(messagingTemplate).convertAndSend(eq(ADMIN_ORDER_TOPIC), (Object) any());
    }

    @Test
    void rolledBackBusinessTransactionShouldLeaveNoOutboxMessage() {
        assertThatThrownBy(() -> transactions.executeWithoutResult(ignored -> {
            publisher.publish(
                    OrderNotificationAudience.ADMIN,
                    OrderNotificationType.NEW_ORDER,
                    order()
            );
            throw new IllegalStateException("roll back business transaction");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(outboxMapper.selectCount(null)).isZero();
        verifyNoInteractions(messagingTemplate);
    }

    @Test
    void failedDeliveryShouldRetryAndEventuallyBecomeDead() {
        doThrow(new IllegalStateException("broker offline"))
                .when(messagingTemplate)
                .convertAndSend(eq(ADMIN_ORDER_TOPIC), (Object) any());

        publishInTransaction();
        NotificationOutbox outbox = onlyOutbox();
        assertThat(outbox.getStatus()).isEqualTo(NotificationOutboxStatus.PENDING);
        assertThat(outbox.getAttemptCount()).isEqualTo(1);

        forceDue(outbox.getId());
        dispatcher.dispatchPending();
        forceDue(outbox.getId());
        dispatcher.dispatchPending();

        outbox = outboxMapper.selectById(outbox.getId());
        assertThat(outbox.getStatus()).isEqualTo(NotificationOutboxStatus.DEAD);
        assertThat(outbox.getAttemptCount()).isEqualTo(3);
        assertThat(outbox.getLastError()).contains("broker offline");

        reset(messagingTemplate);
        adminService.replayDead(outbox.getId());

        outbox = outboxMapper.selectById(outbox.getId());
        assertThat(outbox.getStatus()).isEqualTo(NotificationOutboxStatus.PUBLISHED);
        assertThat(outbox.getAttemptCount()).isEqualTo(1);
        verify(messagingTemplate).convertAndSend(eq(ADMIN_ORDER_TOPIC), (Object) any());
    }

    @Test
    void concurrentWorkersShouldClaimMessageOnlyOnce() throws Exception {
        doThrow(new IllegalStateException("hold for claiming test"))
                .when(messagingTemplate)
                .convertAndSend(eq(ADMIN_ORDER_TOPIC), (Object) any());
        publishInTransaction();
        NotificationOutbox outbox = onlyOutbox();
        forceDue(outbox.getId());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<NotificationOutbox> first = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return claimService.claimById(outbox.getId(), "worker-a");
            });
            Future<NotificationOutbox> second = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return claimService.claimById(outbox.getId(), "worker-b");
            });
            start.countDown();

            List<NotificationOutbox> claims = Arrays.asList(
                    first.get(10, TimeUnit.SECONDS),
                    second.get(10, TimeUnit.SECONDS)
            );
            assertThat(claims.stream().filter(java.util.Objects::nonNull).count()).isEqualTo(1);
            assertThat(claims.stream().filter(java.util.Objects::isNull).count()).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void outboxOperationsShouldBeVisibleOnlyToAdministrators() throws Exception {
        publishInTransaction();

        mockMvc.perform(get("/api/admin/notifications/outbox/stats"))
                .andExpect(status().isUnauthorized());

        String token = adminToken();
        mockMvc.perform(get("/api/admin/notifications/outbox/stats")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pending").value(0))
                .andExpect(jsonPath("$.data.published").value(1))
                .andExpect(jsonPath("$.data.dead").value(0));

        mockMvc.perform(get("/api/admin/notifications/outbox")
                        .header("Authorization", "Bearer " + token)
                        .param("status", "PUBLISHED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].aggregateId").value(42));
    }

    private void publishInTransaction() {
        transactions.executeWithoutResult(ignored -> publisher.publish(
                OrderNotificationAudience.ADMIN,
                OrderNotificationType.NEW_ORDER,
                order()
        ));
    }

    private CustomerOrder order() {
        CustomerOrder order = new CustomerOrder();
        order.setId(42L);
        order.setOrderNumber("outbox-order-42");
        order.setUserId(7L);
        order.setStatus(OrderStatus.PENDING_ACCEPTANCE);
        order.setPaymentStatus(PaymentStatus.PAID);
        return order;
    }

    private NotificationOutbox onlyOutbox() {
        return outboxMapper.selectOne(Wrappers.<NotificationOutbox>lambdaQuery());
    }

    private void forceDue(long id) {
        jdbcTemplate.update(
                "UPDATE notification_outbox SET next_attempt_at = ? WHERE id = ?",
                LocalDateTime.now().minusSeconds(1),
                id
        );
    }

    private String adminToken() throws Exception {
        MvcResult result = mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                        "/api/admin/auth/login"
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"username\":\"admin\",\"password\":\"123456\"}")
                )
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data")
                .path("accessToken")
                .asText();
    }
}
