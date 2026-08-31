package com.example.takeout.server.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class UserCartControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void cartShouldRequireUserRole() throws Exception {
        mockMvc.perform(get("/api/user/cart"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40100));

        String adminToken = adminLogin();
        mockMvc.perform(get("/api/user/cart")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
    }

    @Test
    void userShouldManageCartAndCalculatedTotals() throws Exception {
        String adminToken = adminLogin();
        Products products = createProducts(adminToken, "Cart Lifecycle");
        String userToken = register("cart_lifecycle");

        addItem(userToken, "DISH", products.dishId(), 2, 201);
        addItem(userToken, "DISH", products.dishId(), 1, 201);
        MvcResult cartResult = addItem(
                userToken,
                "SET_MEAL",
                products.setMealId(),
                2,
                201
        );
        JsonNode cart = responseData(cartResult);
        long dishCartItemId = findCartItemId(cart, "DISH");

        mockMvc.perform(get("/api/user/cart")
                        .header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.totalQuantity").value(5))
                .andExpect(jsonPath("$.data.selectedQuantity").value(5))
                .andExpect(jsonPath("$.data.selectedAmount").value(80.0));

        mockMvc.perform(put("/api/user/cart/items/{id}", dishCartItemId)
                        .header("Authorization", bearer(userToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":4,\"selected\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalQuantity").value(6))
                .andExpect(jsonPath("$.data.selectedQuantity").value(2))
                .andExpect(jsonPath("$.data.selectedAmount").value(50.0));

        changeSelection(userToken, false, 0, 0.0);
        changeSelection(userToken, true, 6, 90.0);

        mockMvc.perform(delete("/api/user/cart/items/{id}", dishCartItemId)
                        .header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.selectedAmount").value(50.0));

        mockMvc.perform(delete("/api/user/cart")
                        .header("Authorization", bearer(userToken)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/user/cart")
                        .header("Authorization", bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(0))
                .andExpect(jsonPath("$.data.selectedAmount").value(0));
    }

    @Test
    void cartShouldRejectUnavailableProductsAndQuantityOverflow() throws Exception {
        String adminToken = adminLogin();
        long categoryId = createCategory(adminToken, "Cart Limits", "DISH", 1);
        long dishId = createDish(adminToken, categoryId, "Cart Limit Dish", "10.00");
        String userToken = register("cart_limits");

        addItem(userToken, "DISH", dishId, 99, 201);
        addItem(userToken, "DISH", dishId, 1, 409);

        mockMvc.perform(put("/api/admin/dishes/{id}/status", dishId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/user/cart/items")
                        .header("Authorization", bearer(userToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cartItemJson("DISH", dishId, 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("dish is unavailable"));
    }

    @Test
    void usersShouldNotAccessEachOthersCartItems() throws Exception {
        String adminToken = adminLogin();
        long categoryId = createCategory(adminToken, "Cart Isolation", "DISH", 1);
        long dishId = createDish(adminToken, categoryId, "Private Cart Dish", "12.00");
        String ownerToken = register("cart_owner");
        String otherToken = register("cart_other");
        MvcResult result = addItem(ownerToken, "DISH", dishId, 1, 201);
        long itemId = responseData(result).path("items").get(0).path("id").asLong();

        mockMvc.perform(get("/api/user/cart")
                        .header("Authorization", bearer(otherToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(0));

        mockMvc.perform(delete("/api/user/cart/items/{id}", itemId)
                        .header("Authorization", bearer(otherToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("cart item not found"));
    }

    private Products createProducts(String token, String prefix) throws Exception {
        long dishCategoryId = createCategory(token, prefix + " Dishes", "DISH", 1);
        long dishId = createDish(token, dishCategoryId, prefix + " Dish", "10.00");
        long setMealCategoryId = createCategory(token, prefix + " Sets", "SET_MEAL", 2);
        long setMealId = createSetMeal(token, setMealCategoryId, dishId, prefix + " Set");
        return new Products(dishId, setMealId);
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
        return responseId(result);
    }

    private long createDish(String token, long categoryId, String name, String price)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/dishes")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new DishRequest(
                                categoryId,
                                name,
                                new BigDecimal(price),
                                "/uploads/cart-dish.jpg",
                                "Cart test dish"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return responseId(result);
    }

    private long createSetMeal(String token, long categoryId, long dishId, String name)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/set-meals")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SetMealRequest(
                                categoryId,
                                name,
                                new BigDecimal("25.00"),
                                "/uploads/cart-set.jpg",
                                "Cart test set meal",
                                List.of(new DishItem(dishId, 1))
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return responseId(result);
    }

    private MvcResult addItem(
            String token,
            String itemType,
            long itemId,
            int quantity,
            int expectedStatus
    ) throws Exception {
        return mockMvc.perform(post("/api/user/cart/items")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cartItemJson(itemType, itemId, quantity)))
                .andExpect(status().is(expectedStatus))
                .andReturn();
    }

    private void changeSelection(
            String token,
            boolean selected,
            int selectedQuantity,
            double selectedAmount
    ) throws Exception {
        mockMvc.perform(put("/api/user/cart/selection")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"selected\":" + selected + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.selectedQuantity").value(selectedQuantity))
                .andExpect(jsonPath("$.data.selectedAmount").value(selectedAmount));
    }

    private String register(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/user/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(
                                username,
                                "password123",
                                "Cart User"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data")
                .path("accessToken")
                .asText();
    }

    private String adminLogin() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data")
                .path("accessToken")
                .asText();
    }

    private String cartItemJson(String itemType, long itemId, int quantity) throws Exception {
        return objectMapper.writeValueAsString(new CartItemRequest(itemType, itemId, quantity));
    }

    private JsonNode responseData(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private long responseId(MvcResult result) throws Exception {
        return responseData(result).path("id").asLong();
    }

    private long findCartItemId(JsonNode cart, String itemType) {
        for (JsonNode item : cart.path("items")) {
            if (itemType.equals(item.path("itemType").asText())) {
                return item.path("id").asLong();
            }
        }
        throw new IllegalStateException("cart item not found in test response");
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record Products(long dishId, long setMealId) {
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
            String description
    ) {
    }

    private record DishItem(long dishId, int quantity) {
    }

    private record SetMealRequest(
            long categoryId,
            String name,
            BigDecimal price,
            String imageUrl,
            String description,
            List<DishItem> dishes
    ) {
    }

    private record CartItemRequest(String itemType, long itemId, int quantity) {
    }
}
