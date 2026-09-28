package com.example.takeout.server.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.takeout.model.payment.MockPaymentCallbackRequest;
import com.example.takeout.server.TakeoutApplication;
import com.example.takeout.server.ordering.internal.MockPaymentCallbackController;
import com.example.takeout.server.ordering.internal.OrderTimeoutService;
import com.example.takeout.server.ordering.internal.PaymentSignatureService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = TakeoutApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PaymentReliabilityControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PaymentSignatureService signatureService;

    @Autowired
    private OrderTimeoutService orderTimeoutService;

    @Test
    void idempotencyKeyShouldReturnOriginalOrderWithoutRepeatingCheckout() throws Exception {
        CheckoutFixture fixture = prepareCheckout("idempotent");
        String requestBody = objectMapper.writeValueAsString(
                new CreateOrderRequest(fixture.addressId(), "idempotent checkout")
        );
        String idempotencyKey = "checkout-" + UUID.randomUUID();

        MvcResult first = createOrder(fixture.userToken(), requestBody, idempotencyKey, 201);
        MvcResult repeated = createOrder(fixture.userToken(), requestBody, idempotencyKey, 201);
        long orderId = responseData(first).path("id").asLong();

        org.assertj.core.api.Assertions.assertThat(responseData(repeated).path("id").asLong())
                .isEqualTo(orderId);
        org.assertj.core.api.Assertions.assertThat(
                responseData(repeated).path("orderNumber").asText()
        ).isEqualTo(responseData(first).path("orderNumber").asText());

        mockMvc.perform(get("/api/user/orders")
                        .header("Authorization", bearer(fixture.userToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));
        mockMvc.perform(get("/api/user/cart")
                        .header("Authorization", bearer(fixture.userToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(0));

        prepareAdditionalCartItem(fixture);
        createOrder(fixture.userToken(), requestBody, "short", 400);
    }

    @Test
    void signedCallbackShouldPayOnceAndRejectInvalidReplays() throws Exception {
        OrderFixture fixture = createOrderFixture("callback");
        MvcResult paymentResult = mockMvc.perform(post(
                                "/api/user/orders/{orderId}/payment",
                                fixture.orderId()
                        )
                        .header("Authorization", bearer(fixture.userToken())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        JsonNode payment = responseData(paymentResult);
        MockPaymentCallbackRequest callback = new MockPaymentCallbackRequest(
                payment.path("paymentNumber").asText(),
                "provider-" + UUID.randomUUID(),
                payment.path("amount").decimalValue()
        );

        performCallback(callback, signatureService.sign(callback), 200)
                .andExpect(jsonPath("$.data.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.providerTransactionId")
                        .value(callback.providerTransactionId()));
        performCallback(callback, signatureService.sign(callback), 200)
                .andExpect(jsonPath("$.data.status").value("SUCCESS"));

        mockMvc.perform(get("/api/user/orders/{id}", fixture.orderId())
                        .header("Authorization", bearer(fixture.userToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_ACCEPTANCE"))
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"));

        MockPaymentCallbackRequest conflicting = new MockPaymentCallbackRequest(
                callback.paymentNumber(),
                "provider-" + UUID.randomUUID(),
                callback.amount()
        );
        performCallback(conflicting, signatureService.sign(conflicting), 409);
        performCallback(callback, "invalid-signature", 401);

        String otherUserToken = registerUser("other");
        mockMvc.perform(get("/api/user/orders/{orderId}/payment", fixture.orderId())
                        .header("Authorization", bearer(otherUserToken)))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidCallbackShapeAndMissingSignatureShouldBeBadRequests() throws Exception {
        MockPaymentCallbackRequest invalidScale = new MockPaymentCallbackRequest(
                "payment-number",
                "provider-transaction",
                new BigDecimal("10.001")
        );
        mockMvc.perform(post("/api/payments/mock/callback")
                        .header(MockPaymentCallbackController.SIGNATURE_HEADER, "signature")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidScale)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/payments/mock/callback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MockPaymentCallbackRequest(
                                "payment-number",
                                "provider-transaction",
                                new BigDecimal("10.00")
                        ))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void lateSuccessfulCallbackShouldBeRecordedAsRefunded() throws Exception {
        OrderFixture fixture = createOrderFixture("late-refund");
        JsonNode payment = responseData(mockMvc.perform(post(
                                "/api/user/orders/{orderId}/payment",
                                fixture.orderId()
                        )
                        .header("Authorization", bearer(fixture.userToken())))
                .andExpect(status().isCreated())
                .andReturn());

        mockMvc.perform(post("/api/user/orders/{id}/cancel", fixture.orderId())
                        .header("Authorization", bearer(fixture.userToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"changed my mind\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        MockPaymentCallbackRequest callback = new MockPaymentCallbackRequest(
                payment.path("paymentNumber").asText(),
                "late-" + UUID.randomUUID(),
                payment.path("amount").decimalValue()
        );
        performCallback(callback, signatureService.sign(callback), 200)
                .andExpect(jsonPath("$.data.status").value("REFUNDED"));
        mockMvc.perform(get("/api/user/orders/{id}", fixture.orderId())
                        .header("Authorization", bearer(fixture.userToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.paymentStatus").value("REFUNDED"));
    }

    @Test
    void timeoutJobShouldCloseExpiredOrderAndPendingPaymentOnlyOnce() throws Exception {
        OrderFixture fixture = createOrderFixture("timeout");
        mockMvc.perform(post("/api/user/orders/{orderId}/payment", fixture.orderId())
                        .header("Authorization", bearer(fixture.userToken())))
                .andExpect(status().isCreated());
        jdbcTemplate.update(
                "UPDATE customer_order SET created_at = ? WHERE id = ?",
                Timestamp.valueOf(LocalDateTime.now().minusHours(1)),
                fixture.orderId()
        );

        org.assertj.core.api.Assertions.assertThat(orderTimeoutService.closeExpiredOrders())
                .isEqualTo(1);
        org.assertj.core.api.Assertions.assertThat(orderTimeoutService.closeExpiredOrders())
                .isZero();

        mockMvc.perform(get("/api/user/orders/{id}", fixture.orderId())
                        .header("Authorization", bearer(fixture.userToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.paymentStatus").value("UNPAID"))
                .andExpect(jsonPath("$.data.cancelReason")
                        .value(OrderTimeoutService.TIMEOUT_REASON));
        mockMvc.perform(get("/api/user/orders/{orderId}/payment", fixture.orderId())
                        .header("Authorization", bearer(fixture.userToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));
    }

    private org.springframework.test.web.servlet.ResultActions performCallback(
            MockPaymentCallbackRequest callback,
            String signature,
            int expectedStatus
    ) throws Exception {
        return mockMvc.perform(post("/api/payments/mock/callback")
                        .header(MockPaymentCallbackController.SIGNATURE_HEADER, signature)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(callback)))
                .andExpect(status().is(expectedStatus));
    }

    private OrderFixture createOrderFixture(String prefix) throws Exception {
        CheckoutFixture checkout = prepareCheckout(prefix);
        MvcResult order = createOrder(
                checkout.userToken(),
                objectMapper.writeValueAsString(new CreateOrderRequest(
                        checkout.addressId(),
                        prefix + " order"
                )),
                "checkout-" + UUID.randomUUID(),
                201
        );
        return new OrderFixture(
                checkout.userToken(),
                responseData(order).path("id").asLong()
        );
    }

    private CheckoutFixture prepareCheckout(String prefix) throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String adminToken = adminLogin();
        MvcResult category = mockMvc.perform(post("/api/admin/categories")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest(prefix + " " + suffix, "DISH", 1)
                        )))
                .andExpect(status().isCreated())
                .andReturn();
        long categoryId = responseData(category).path("id").asLong();
        MvcResult dish = mockMvc.perform(post("/api/admin/dishes")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new DishRequest(
                                categoryId,
                                prefix + " dish " + suffix,
                                new BigDecimal("18.80"),
                                "/uploads/payment-test.jpg",
                                "payment reliability test dish",
                                true
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long dishId = responseData(dish).path("id").asLong();
        String userToken = registerUser(prefix);
        MvcResult address = mockMvc.perform(post("/api/user/addresses")
                        .header("Authorization", bearer(userToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddressRequest(
                                "Home",
                                "Payment User",
                                "13800138000",
                                "Zhejiang",
                                "Hangzhou",
                                "Xihu",
                                "Payment Road " + suffix,
                                true
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long addressId = responseData(address).path("id").asLong();

        mockMvc.perform(post("/api/user/cart/items")
                        .header("Authorization", bearer(userToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CartItemRequest("DISH", dishId, 2)
                        )))
                .andExpect(status().isCreated());
        return new CheckoutFixture(userToken, addressId, dishId);
    }

    private void prepareAdditionalCartItem(CheckoutFixture fixture) throws Exception {
        mockMvc.perform(post("/api/user/cart/items")
                        .header("Authorization", bearer(fixture.userToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CartItemRequest("DISH", fixture.dishId(), 1)
                        )))
                .andExpect(status().isCreated());
    }

    private MvcResult createOrder(
            String userToken,
            String requestBody,
            String idempotencyKey,
            int expectedStatus
    ) throws Exception {
        return mockMvc.perform(post("/api/user/orders")
                        .header("Authorization", bearer(userToken))
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().is(expectedStatus))
                .andReturn();
    }

    private String registerUser(String prefix) throws Exception {
        String username = "pay_" + UUID.randomUUID().toString()
                .replace("-", "")
                .substring(0, 24);
        MvcResult result = mockMvc.perform(post("/api/user/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(
                                username,
                                "password123",
                                "Payment User"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return responseData(result).path("accessToken").asText();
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

    private record CheckoutFixture(String userToken, long addressId, long dishId) {
    }

    private record OrderFixture(String userToken, long orderId) {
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

    private record CreateOrderRequest(long addressId, String remark) {
    }
}
