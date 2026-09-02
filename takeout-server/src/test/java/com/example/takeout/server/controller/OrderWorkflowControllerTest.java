package com.example.takeout.server.controller;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.takeout.server.TakeoutApplication;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = TakeoutApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrderWorkflowControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void orderEndpointsShouldEnforceAuthenticationAndRoles() throws Exception {
        mockMvc.perform(get("/api/user/orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40100));

        String userToken = register("order_role_user");
        String adminToken = adminLogin();
        mockMvc.perform(get("/api/admin/orders")
                        .header("Authorization", bearer(userToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/user/orders")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void orderShouldSnapshotLatestPriceAddressAndSelectedCartItems() throws Exception {
        String adminToken = adminLogin();
        long categoryId = createCategory(adminToken, "Order Snapshot Dishes", "DISH", 1);
        long selectedDishId = createDish(
                adminToken,
                categoryId,
                "Order Snapshot Selected",
                "10.00"
        );
        long remainingDishId = createDish(
                adminToken,
                categoryId,
                "Order Snapshot Remaining",
                "8.00"
        );
        String userToken = register("order_snapshot");
        long addressId = createAddress(userToken, "Original Road");
        addCartItem(userToken, "DISH", selectedDishId, 2);
        MvcResult remainingCart = addCartItem(userToken, "DISH", remainingDishId, 1);
        long remainingCartId = findCartItemId(responseData(remainingCart), remainingDishId);
        updateCartItem(userToken, remainingCartId, 1, false);

        updateDishPrice(
                adminToken,
                selectedDishId,
                categoryId,
                "Order Snapshot Selected",
                "12.00"
        );

        MvcResult orderResult = createOrder(userToken, addressId, "No onions", 201);
        JsonNode order = responseData(orderResult);
        long orderId = order.path("id").asLong();
        mockMvc.perform(get("/api/user/orders/{id}", orderId)
                        .header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderNumber", matchesPattern("^[0-9a-f]{32}$")))
                .andExpect(jsonPath("$.data.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.data.paymentStatus").value("UNPAID"))
                .andExpect(jsonPath("$.data.totalAmount").value(24.0))
                .andExpect(jsonPath("$.data.itemCount").value(2))
                .andExpect(jsonPath("$.data.remark").value("No onions"))
                .andExpect(jsonPath("$.data.addressDetail").value("Original Road"))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].unitPrice").value(12.0))
                .andExpect(jsonPath("$.data.items[0].lineAmount").value(24.0));

        mockMvc.perform(get("/api/user/cart")
                        .header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].itemId").value(remainingDishId))
                .andExpect(jsonPath("$.data.items[0].selected").value(false));

        updateAddress(userToken, addressId, "Changed Road");
        mockMvc.perform(get("/api/user/orders/{id}", orderId)
                        .header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.addressDetail").value("Original Road"));
    }

    @Test
    void paidOrderShouldCompleteFullAdminWorkflow() throws Exception {
        OrderFixture fixture = createOrderFixture("order_workflow");

        mockMvc.perform(post("/api/user/orders/{id}/pay", fixture.orderId())
                        .header("Authorization", bearer(fixture.userToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_ACCEPTANCE"))
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"))
                .andExpect(jsonPath("$.data.paidAt").isNotEmpty());

        mockMvc.perform(get("/api/admin/orders")
                        .header("Authorization", bearer(fixture.adminToken()))
                        .param("status", "PENDING_ACCEPTANCE")
                        .param("orderNumber", fixture.orderNumber().substring(0, 8)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].id").value(fixture.orderId()));

        adminTransition(fixture, "accept", "PREPARING");
        adminTransition(fixture, "ready", "READY_FOR_DELIVERY");
        adminTransition(fixture, "dispatch", "DELIVERING");
        adminTransition(fixture, "complete", "COMPLETED");

        mockMvc.perform(post("/api/user/orders/{id}/cancel", fixture.orderId())
                        .header("Authorization", bearer(fixture.userToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reasonJson("Too late")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("order cannot transition from COMPLETED"));
    }

    @Test
    void cancellationShouldKeepUnpaidOrRefundPaidOrder() throws Exception {
        OrderFixture unpaid = createOrderFixture("order_unpaid_cancel");
        mockMvc.perform(post("/api/user/orders/{id}/cancel", unpaid.orderId())
                        .header("Authorization", bearer(unpaid.userToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reasonJson("Changed my mind")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.paymentStatus").value("UNPAID"))
                .andExpect(jsonPath("$.data.cancelReason").value("Changed my mind"));

        OrderFixture paid = createOrderFixture("order_paid_cancel");
        pay(paid);
        mockMvc.perform(post("/api/user/orders/{id}/cancel", paid.orderId())
                        .header("Authorization", bearer(paid.userToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reasonJson("Please refund")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.paymentStatus").value("REFUNDED"));
    }

    @Test
    void administratorShouldRejectPaidOrderWithSimulatedRefund() throws Exception {
        OrderFixture fixture = createOrderFixture("order_reject");
        pay(fixture);

        mockMvc.perform(post("/api/admin/orders/{id}/reject", fixture.orderId())
                        .header("Authorization", bearer(fixture.adminToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reasonJson("Kitchen is closed")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.paymentStatus").value("REFUNDED"))
                .andExpect(jsonPath("$.data.cancelReason").value("Kitchen is closed"));
    }

    @Test
    void usersShouldNotAccessEachOthersOrders() throws Exception {
        OrderFixture fixture = createOrderFixture("order_isolation");
        String otherToken = register("order_other_user");

        mockMvc.perform(get("/api/user/orders/{id}", fixture.orderId())
                        .header("Authorization", bearer(otherToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("order not found"));
        mockMvc.perform(post("/api/user/orders/{id}/pay", fixture.orderId())
                        .header("Authorization", bearer(otherToken)))
                .andExpect(status().isNotFound());
    }

    @Test
    void checkoutShouldRejectEmptyCartForeignAddressAndUnavailableProduct() throws Exception {
        String adminToken = adminLogin();
        long categoryId = createCategory(adminToken, "Order Validation Dishes", "DISH", 1);
        long dishId = createDish(adminToken, categoryId, "Order Validation Dish", "10.00");
        String ownerToken = register("order_validation_owner");
        String otherToken = register("order_validation_other");
        long ownerAddressId = createAddress(ownerToken, "Owner Road");
        long otherAddressId = createAddress(otherToken, "Other Road");

        createOrder(ownerToken, ownerAddressId, null, 409);
        addCartItem(ownerToken, "DISH", dishId, 1);
        createOrder(ownerToken, otherAddressId, null, 404);

        changeDishStatus(adminToken, dishId, false);
        createOrder(ownerToken, ownerAddressId, null, 409);
        mockMvc.perform(get("/api/user/cart")
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1));
        mockMvc.perform(get("/api/user/orders")
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    void illegalStatusTransitionsAndInvalidPageShouldBeRejected() throws Exception {
        OrderFixture fixture = createOrderFixture("order_transition");

        mockMvc.perform(post("/api/admin/orders/{id}/accept", fixture.orderId())
                        .header("Authorization", bearer(fixture.adminToken())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("order cannot transition from PENDING_PAYMENT"));
        pay(fixture);
        mockMvc.perform(post("/api/user/orders/{id}/pay", fixture.orderId())
                        .header("Authorization", bearer(fixture.userToken())))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/user/orders")
                        .header("Authorization", bearer(fixture.userToken()))
                        .param("page", "0")
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    private OrderFixture createOrderFixture(String username) throws Exception {
        String adminToken = adminLogin();
        long categoryId = createCategory(adminToken, username + " Dishes", "DISH", 1);
        long dishId = createDish(adminToken, categoryId, username + " Dish", "10.00");
        String userToken = register(username);
        long addressId = createAddress(userToken, username + " Road");
        addCartItem(userToken, "DISH", dishId, 2);
        MvcResult result = createOrder(userToken, addressId, null, 201);
        JsonNode order = responseData(result);
        return new OrderFixture(
                adminToken,
                userToken,
                order.path("id").asLong(),
                order.path("orderNumber").asText()
        );
    }

    private void pay(OrderFixture fixture) throws Exception {
        mockMvc.perform(post("/api/user/orders/{id}/pay", fixture.orderId())
                        .header("Authorization", bearer(fixture.userToken())))
                .andExpect(status().isOk());
    }

    private void adminTransition(OrderFixture fixture, String action, String expectedStatus)
            throws Exception {
        mockMvc.perform(post("/api/admin/orders/{id}/{action}", fixture.orderId(), action)
                        .header("Authorization", bearer(fixture.adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(expectedStatus));
    }

    private MvcResult createOrder(
            String token,
            long addressId,
            String remark,
            int expectedStatus
    ) throws Exception {
        return mockMvc.perform(post("/api/user/orders")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateOrderRequest(addressId, remark)
                        )))
                .andExpect(status().is(expectedStatus))
                .andReturn();
    }

    private long createAddress(String token, String detail) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/user/addresses")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressJson(detail)))
                .andExpect(status().isCreated())
                .andReturn();
        return responseData(result).path("id").asLong();
    }

    private void updateAddress(String token, long addressId, String detail) throws Exception {
        mockMvc.perform(put("/api/user/addresses/{id}", addressId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressJson(detail)))
                .andExpect(status().isOk());
    }

    private MvcResult addCartItem(String token, String type, long itemId, int quantity)
            throws Exception {
        return mockMvc.perform(post("/api/user/cart/items")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CartItemRequest(type, itemId, quantity)
                        )))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private void updateCartItem(
            String token,
            long cartItemId,
            int quantity,
            boolean selected
    ) throws Exception {
        mockMvc.perform(put("/api/user/cart/items/{id}", cartItemId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CartUpdateRequest(quantity, selected)
                        )))
                .andExpect(status().isOk());
    }

    private long createCategory(String token, String name, String type, int sortOrder)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/categories")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest(name, type, sortOrder)
                        )))
                .andExpect(status().isCreated())
                .andReturn();
        return responseData(result).path("id").asLong();
    }

    private long createDish(String token, long categoryId, String name, String price)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/dishes")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dishJson(categoryId, name, price, true)))
                .andExpect(status().isCreated())
                .andReturn();
        return responseData(result).path("id").asLong();
    }

    private void updateDishPrice(
            String token,
            long dishId,
            long categoryId,
            String name,
            String price
    ) throws Exception {
        mockMvc.perform(put("/api/admin/dishes/{id}", dishId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dishJson(categoryId, name, price, true)))
                .andExpect(status().isOk());
    }

    private void changeDishStatus(String token, long dishId, boolean enabled) throws Exception {
        mockMvc.perform(put("/api/admin/dishes/{id}/status", dishId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":" + enabled + "}"))
                .andExpect(status().isOk());
    }

    private String register(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/user/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(
                                username,
                                "password123",
                                "Order User"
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

    private String addressJson(String detail) throws Exception {
        return objectMapper.writeValueAsString(new AddressRequest(
                "Home",
                "Order Receiver",
                "13800138000",
                "Zhejiang",
                "Hangzhou",
                "Xihu",
                detail,
                true
        ));
    }

    private String dishJson(
            long categoryId,
            String name,
            String price,
            boolean enabled
    ) throws Exception {
        return objectMapper.writeValueAsString(new DishRequest(
                categoryId,
                name,
                new BigDecimal(price),
                "/uploads/order-dish.jpg",
                "Order test dish",
                enabled
        ));
    }

    private String reasonJson(String reason) throws Exception {
        return objectMapper.writeValueAsString(new ReasonRequest(reason));
    }

    private JsonNode responseData(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private long findCartItemId(JsonNode cart, long itemId) {
        for (JsonNode item : cart.path("items")) {
            if (item.path("itemId").asLong() == itemId) {
                return item.path("id").asLong();
            }
        }
        throw new IllegalStateException("cart item not found in test response");
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record OrderFixture(
            String adminToken,
            String userToken,
            long orderId,
            String orderNumber
    ) {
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

    private record CartUpdateRequest(int quantity, boolean selected) {
    }

    private record CreateOrderRequest(long addressId, String remark) {
    }

    private record ReasonRequest(String reason) {
    }
}
