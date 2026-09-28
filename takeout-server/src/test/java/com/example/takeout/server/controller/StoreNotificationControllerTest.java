package com.example.takeout.server.controller;

import static com.example.takeout.server.notification.internal.RealtimeNotificationListener.ADMIN_ORDER_TOPIC;
import static com.example.takeout.server.notification.internal.RealtimeNotificationListener.STORE_STATUS_TOPIC;
import static com.example.takeout.server.notification.internal.RealtimeNotificationListener.USER_DESTINATION_PREFIX;
import static com.example.takeout.server.notification.internal.RealtimeNotificationListener.USER_ORDER_QUEUE;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.takeout.model.notification.OrderNotificationResponse;
import com.example.takeout.model.notification.OrderNotificationType;
import com.example.takeout.model.order.OrderStatus;
import com.example.takeout.model.store.StoreStatus;
import com.example.takeout.model.store.StoreStatusResponse;
import com.example.takeout.server.TakeoutApplication;
import com.example.takeout.server.store.StoreStatusService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.UUID;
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

@SpringBootTest(classes = TakeoutApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StoreNotificationControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StoreStatusService storeStatusService;

    @MockitoBean
    private SimpMessagingTemplate messagingTemplate;

    @BeforeEach
    void setUp() {
        storeStatusService.update(StoreStatus.OPEN);
        clearInvocations(messagingTemplate);
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM order_item");
        jdbcTemplate.update("DELETE FROM customer_order");
        jdbcTemplate.update("DELETE FROM cart_item");
        jdbcTemplate.update("DELETE FROM user_address");
        jdbcTemplate.update("DELETE FROM app_user");
        jdbcTemplate.update("DELETE FROM set_meal_dish");
        jdbcTemplate.update("DELETE FROM set_meal");
        jdbcTemplate.update("DELETE FROM dish");
        jdbcTemplate.update("DELETE FROM category");
        storeStatusService.update(StoreStatus.OPEN);
        clearInvocations(messagingTemplate);
    }

    @Test
    void storeStatusShouldBePublicAndAdminManaged() throws Exception {
        mockMvc.perform(get("/api/store/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"));

        mockMvc.perform(put("/api/admin/store/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isUnauthorized());

        UserSession user = registerUser();
        mockMvc.perform(put("/api/admin/store/status")
                        .header("Authorization", bearer(user.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isForbidden());

        String adminToken = adminLogin();
        mockMvc.perform(put("/api/admin/store/status")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        mockMvc.perform(get("/api/store/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));
        verify(messagingTemplate).convertAndSend(
                eq(STORE_STATUS_TOPIC),
                (Object) argThat(message -> ((StoreStatusResponse) message).status()
                        == StoreStatus.CLOSED)
        );
    }

    @Test
    void closedStoreShouldRejectCheckoutWithoutConsumingCart() throws Exception {
        CheckoutFixture fixture = prepareCheckout();
        storeStatusService.update(StoreStatus.CLOSED);

        mockMvc.perform(post("/api/user/orders")
                        .header("Authorization", bearer(fixture.user().token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrderRequest(
                                fixture.addressId(),
                                "closed-store test"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("store is closed"));

        mockMvc.perform(get("/api/user/cart")
                        .header("Authorization", bearer(fixture.user().token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)));
    }

    @Test
    void committedOrderActionsShouldPublishScopedNotifications() throws Exception {
        OrderFixture fixture = createOrder();
        clearInvocations(messagingTemplate);

        mockMvc.perform(post("/api/user/orders/{id}/pay", fixture.orderId())
                        .header("Authorization", bearer(fixture.user().token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_ACCEPTANCE"));

        verifyOrderTopic(OrderNotificationType.NEW_ORDER, OrderStatus.PENDING_ACCEPTANCE);
        verifyUserQueue(
                fixture.user().id(),
                OrderNotificationType.ORDER_STATUS_CHANGED,
                OrderStatus.PENDING_ACCEPTANCE
        );
        clearInvocations(messagingTemplate);

        mockMvc.perform(post("/api/user/orders/{id}/remind", fixture.orderId())
                        .header("Authorization", bearer(fixture.user().token())))
                .andExpect(status().isOk());

        verifyOrderTopic(OrderNotificationType.ORDER_REMINDER, OrderStatus.PENDING_ACCEPTANCE);
        verify(messagingTemplate, never()).convertAndSendToUser(
                eq(USER_DESTINATION_PREFIX + fixture.user().id()),
                eq(USER_ORDER_QUEUE),
                org.mockito.ArgumentMatchers.any()
        );
        clearInvocations(messagingTemplate);

        mockMvc.perform(post("/api/admin/orders/{id}/accept", fixture.orderId())
                        .header("Authorization", bearer(fixture.adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PREPARING"));

        verifyOrderTopic(OrderNotificationType.ORDER_STATUS_CHANGED, OrderStatus.PREPARING);
        verifyUserQueue(
                fixture.user().id(),
                OrderNotificationType.ORDER_STATUS_CHANGED,
                OrderStatus.PREPARING
        );
    }

    @Test
    void reminderShouldValidateOrderStateAndOwnership() throws Exception {
        OrderFixture fixture = createOrder();

        mockMvc.perform(post("/api/user/orders/{id}/remind", fixture.orderId())
                        .header("Authorization", bearer(fixture.user().token())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("order cannot be reminded now"));

        mockMvc.perform(post("/api/user/orders/{id}/pay", fixture.orderId())
                        .header("Authorization", bearer(fixture.user().token())))
                .andExpect(status().isOk());
        UserSession other = registerUser();
        mockMvc.perform(post("/api/user/orders/{id}/remind", fixture.orderId())
                        .header("Authorization", bearer(other.token())))
                .andExpect(status().isNotFound());
    }

    private void verifyOrderTopic(OrderNotificationType type, OrderStatus status) {
        verify(messagingTemplate).convertAndSend(
                eq(ADMIN_ORDER_TOPIC),
                (Object) argThat(message -> notificationMatches(message, type, status))
        );
    }

    private void verifyUserQueue(long userId, OrderNotificationType type, OrderStatus status) {
        verify(messagingTemplate).convertAndSendToUser(
                eq(USER_DESTINATION_PREFIX + userId),
                eq(USER_ORDER_QUEUE),
                argThat(message -> notificationMatches(message, type, status))
        );
    }

    private boolean notificationMatches(
            Object message,
            OrderNotificationType type,
            OrderStatus status
    ) {
        return message instanceof OrderNotificationResponse notification
                && notification.type() == type
                && notification.status() == status;
    }

    private OrderFixture createOrder() throws Exception {
        CheckoutFixture checkout = prepareCheckout();
        MvcResult result = mockMvc.perform(post("/api/user/orders")
                        .header("Authorization", bearer(checkout.user().token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrderRequest(
                                checkout.addressId(),
                                "notification test"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return new OrderFixture(
                checkout.adminToken(),
                checkout.user(),
                responseData(result).path("id").asLong()
        );
    }

    private CheckoutFixture prepareCheckout() throws Exception {
        String adminToken = adminLogin();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        MvcResult category = mockMvc.perform(post("/api/admin/categories")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest("Notify " + suffix, "DISH", 1)
                        )))
                .andExpect(status().isCreated())
                .andReturn();
        long categoryId = responseData(category).path("id").asLong();

        MvcResult dish = mockMvc.perform(post("/api/admin/dishes")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new DishRequest(
                                categoryId,
                                "Notify Dish " + suffix,
                                new BigDecimal("16.00"),
                                "/uploads/notify.jpg",
                                "notification test dish",
                                true
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long dishId = responseData(dish).path("id").asLong();

        UserSession user = registerUser();
        MvcResult address = mockMvc.perform(post("/api/user/addresses")
                        .header("Authorization", bearer(user.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddressRequest(
                                "Home",
                                "Notify Receiver",
                                "13800138000",
                                "Zhejiang",
                                "Hangzhou",
                                "Xihu",
                                "Notify Road",
                                true
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long addressId = responseData(address).path("id").asLong();

        mockMvc.perform(post("/api/user/cart/items")
                        .header("Authorization", bearer(user.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CartItemRequest("DISH", dishId, 2)
                        )))
                .andExpect(status().isCreated());
        return new CheckoutFixture(adminToken, user, addressId);
    }

    private UserSession registerUser() throws Exception {
        String username = "notify_" + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 24);
        MvcResult result = mockMvc.perform(post("/api/user/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(
                                username,
                                "password123",
                                "Notification User"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode data = responseData(result);
        return new UserSession(data.path("userId").asLong(), data.path("accessToken").asText());
    }

    private String adminLogin() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return responseData(result).path("accessToken").asText();
    }

    private JsonNode responseData(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record UserSession(long id, String token) {
    }

    private record CheckoutFixture(String adminToken, UserSession user, long addressId) {
    }

    private record OrderFixture(String adminToken, UserSession user, long orderId) {
    }

    private record RegisterRequest(String username, String password, String displayName) {
    }

    private record CategoryRequest(String name, String type, int sortOrder) {
    }

    private record DishRequest(
            long categoryId,
            String name,
            BigDecimal price,
            String imageUrl,
            String description,
            boolean enabled
    ) {
    }

    private record AddressRequest(
            String label,
            String receiverName,
            String phone,
            String province,
            String city,
            String district,
            String detail,
            boolean isDefault
    ) {
    }

    private record CartItemRequest(String itemType, long itemId, int quantity) {
    }

    private record OrderRequest(long addressId, String remark) {
    }
}
