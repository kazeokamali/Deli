package com.example.takeout.server.ordering;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.takeout.model.order.OrderCreateRequest;
import com.example.takeout.model.order.OrderResponse;
import com.example.takeout.server.TakeoutApplication;
import com.example.takeout.server.ordering.internal.OrderService;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(
        classes = TakeoutApplication.class,
        properties = {
                "app.store-status.backend=memory",
                "app.order.timeout-scheduler-enabled=false"
        }
)
@Testcontainers(disabledWithoutDocker = true)
class OrderIdempotencyMySqlTest {
    private static final int CONCURRENT_REQUESTS = 8;
    private static final long USER_ID = 900_001L;
    private static final long CATEGORY_ID = 900_002L;
    private static final long DISH_ID = 900_003L;
    private static final long ADDRESS_ID = 900_004L;

    @Container
    @ServiceConnection
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.39");

    @Autowired
    private OrderService orderService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void concurrentRetriesShouldCreateExactlyOneOrder() throws Exception {
        seedCheckoutFixture();
        String idempotencyKey = "concurrent-checkout-001";
        ExecutorService executor = Executors.newFixedThreadPool(CONCURRENT_REQUESTS);
        CountDownLatch ready = new CountDownLatch(CONCURRENT_REQUESTS);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<OrderResponse>> futures = new ArrayList<>();
            for (int index = 0; index < CONCURRENT_REQUESTS; index++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("concurrent requests did not become ready");
                    }
                    return orderService.create(
                            USER_ID,
                            new OrderCreateRequest(ADDRESS_ID, "concurrent checkout"),
                            idempotencyKey
                    );
                }));
            }

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<Long> orderIds = new ArrayList<>();
            for (Future<OrderResponse> future : futures) {
                orderIds.add(future.get(30, TimeUnit.SECONDS).id());
            }

            assertThat(orderIds).hasSize(CONCURRENT_REQUESTS).containsOnly(orderIds.getFirst());
            assertThat(count("customer_order", "user_id", USER_ID)).isEqualTo(1);
            assertThat(count("order_submission", "user_id", USER_ID)).isEqualTo(1);
            assertThat(count("order_item", "order_id", orderIds.getFirst())).isEqualTo(1);
            assertThat(count("cart_item", "user_id", USER_ID)).isZero();
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT order_id FROM order_submission WHERE user_id = ? AND idempotency_key = ?",
                    Long.class,
                    USER_ID,
                    idempotencyKey
            )).isEqualTo(orderIds.getFirst());
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private long count(String table, String column, long value) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?",
                Long.class,
                value
        );
        return count == null ? 0 : count;
    }

    private void seedCheckoutFixture() {
        jdbcTemplate.update("""
                INSERT INTO app_user (id, username, password_hash, display_name, enabled)
                VALUES (?, 'mysql_concurrency_user', 'unused-test-hash', 'Concurrency User', 1)
                """, USER_ID);
        jdbcTemplate.update("""
                INSERT INTO category (id, name, type, sort_order, enabled)
                VALUES (?, 'MySQL Concurrency Category', 'DISH', 1, 1)
                """, CATEGORY_ID);
        jdbcTemplate.update("""
                INSERT INTO dish (id, category_id, name, price, enabled)
                VALUES (?, ?, 'MySQL Concurrency Dish', 19.90, 1)
                """, DISH_ID, CATEGORY_ID);
        jdbcTemplate.update("""
                INSERT INTO user_address (
                    id, user_id, label, receiver_name, phone,
                    province, city, district, detail, is_default
                ) VALUES (?, ?, 'HOME', 'Test User', '13800000000',
                    'Test Province', 'Test City', 'Test District', 'No. 1', 1)
                """, ADDRESS_ID, USER_ID);
        jdbcTemplate.update("""
                INSERT INTO cart_item (
                    user_id, item_type, item_id, item_name,
                    unit_price, quantity, selected
                ) VALUES (?, 'DISH', ?, 'MySQL Concurrency Dish', 19.90, 2, 1)
                """, USER_ID, DISH_ID);
    }
}
