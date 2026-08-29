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
class SetMealControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void adminEndpointsShouldRequireAuthenticationWhileCatalogIsPublic() throws Exception {
        mockMvc.perform(get("/api/admin/set-meals"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40100));

        mockMvc.perform(get("/api/catalog/set-meals").param("categoryId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    void administratorShouldManageSetMealLifecycleAndDishItems() throws Exception {
        String token = login("admin", "123456");
        long dishCategoryId = createCategory(token, "Set Meal Dishes", "DISH", 1);
        long riceId = createDish(token, dishCategoryId, "Set Rice", "12.00");
        long drinkId = createDish(token, dishCategoryId, "Set Drink", "6.00");
        long setMealCategoryId = createCategory(token, "Lunch Sets", "SET_MEAL", 2);
        long setMealId = createSetMeal(
                token,
                setMealCategoryId,
                "Lunch for One",
                "22.00",
                List.of(new DishItem(riceId, 1), new DishItem(drinkId, 1))
        );

        mockMvc.perform(get("/api/admin/set-meals")
                        .header("Authorization", bearer(token))
                        .param("page", "1")
                        .param("size", "10")
                        .param("categoryId", Long.toString(setMealCategoryId))
                        .param("name", "Lunch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].id").value(setMealId))
                .andExpect(jsonPath("$.data.records[0].categoryName").value("Lunch Sets"))
                .andExpect(jsonPath("$.data.records[0].dishes.length()").value(2));

        mockMvc.perform(get("/api/catalog/set-meals")
                        .param("categoryId", Long.toString(setMealCategoryId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(setMealId))
                .andExpect(jsonPath("$.data[0].enabled").doesNotExist())
                .andExpect(jsonPath("$.data[0].dishes[0].dishName").value("Set Rice"));

        mockMvc.perform(put("/api/admin/set-meals/{id}", setMealId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(setMealUpdateJson(
                                setMealCategoryId,
                                "Lunch Drink Set",
                                "15.00",
                                false,
                                List.of(new DishItem(drinkId, 2))
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false))
                .andExpect(jsonPath("$.data.dishes.length()").value(1))
                .andExpect(jsonPath("$.data.dishes[0].dishId").value(drinkId))
                .andExpect(jsonPath("$.data.dishes[0].quantity").value(2));

        mockMvc.perform(get("/api/catalog/set-meals")
                        .param("categoryId", Long.toString(setMealCategoryId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        changeSetMealStatus(token, setMealId, true, 200);
        mockMvc.perform(delete("/api/admin/set-meals/{id}", setMealId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/set-meals/{id}", setMealId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void setMealShouldValidateCategoryDishStateAndDuplicateItems() throws Exception {
        String token = login("admin", "123456");
        long dishCategoryId = createCategory(token, "Validation Dishes", "DISH", 1);
        long dishId = createDish(token, dishCategoryId, "Validation Dish", "9.00");
        long setMealCategoryId = createCategory(token, "Validation Sets", "SET_MEAL", 2);

        mockMvc.perform(post("/api/admin/set-meals")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(setMealCreateJson(
                                dishCategoryId,
                                "Wrong Category Set",
                                "12.00",
                                List.of(new DishItem(dishId, 1))
                        )))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("category type must be SET_MEAL"));

        mockMvc.perform(post("/api/admin/set-meals")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(setMealCreateJson(
                                setMealCategoryId,
                                "Duplicate Dish Set",
                                "12.00",
                                List.of(new DishItem(dishId, 1), new DishItem(dishId, 2))
                        )))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("set meal cannot contain duplicate dishes"));

        changeDishStatus(token, dishId, false, 200);
        mockMvc.perform(post("/api/admin/set-meals")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(setMealCreateJson(
                                setMealCategoryId,
                                "Disabled Dish Set",
                                "12.00",
                                List.of(new DishItem(dishId, 1))
                        )))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("enabled set meal can only contain enabled dishes"));
    }

    @Test
    void referencedCategoriesAndDishesShouldRespectSetMealState() throws Exception {
        String token = login("admin", "123456");
        long dishCategoryId = createCategory(token, "Reference Dishes", "DISH", 1);
        long dishId = createDish(token, dishCategoryId, "Reference Dish", "10.00");
        long setMealCategoryId = createCategory(token, "Reference Sets", "SET_MEAL", 2);
        long setMealId = createSetMeal(
                token,
                setMealCategoryId,
                "Reference Set",
                "16.00",
                List.of(new DishItem(dishId, 1))
        );

        changeDishStatus(token, dishId, false, 409);
        changeCategoryStatus(token, setMealCategoryId, false, 409);

        mockMvc.perform(delete("/api/admin/dishes/{id}", dishId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("dish cannot be deleted while it is used by set meals"));
        mockMvc.perform(delete("/api/admin/categories/{id}", setMealCategoryId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("category cannot be deleted while it contains set meals"));

        changeSetMealStatus(token, setMealId, false, 200);
        changeDishStatus(token, dishId, false, 200);
        changeCategoryStatus(token, setMealCategoryId, false, 200);
    }

    @Test
    void duplicateNameAndInvalidPageShouldReturnClientErrors() throws Exception {
        String token = login("admin", "123456");
        long dishCategoryId = createCategory(token, "Duplicate Dishes", "DISH", 1);
        long dishId = createDish(token, dishCategoryId, "Duplicate Dish", "10.00");
        long setMealCategoryId = createCategory(token, "Duplicate Sets", "SET_MEAL", 2);
        List<DishItem> dishes = List.of(new DishItem(dishId, 1));
        createSetMeal(token, setMealCategoryId, "Unique Set", "15.00", dishes);

        mockMvc.perform(post("/api/admin/set-meals")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(setMealCreateJson(
                                setMealCategoryId,
                                "Unique Set",
                                "18.00",
                                dishes
                        )))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("set meal name already exists"));

        mockMvc.perform(get("/api/admin/set-meals")
                        .header("Authorization", bearer(token))
                        .param("page", "0")
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    @Test
    void staffShouldNotManageSetMeals() throws Exception {
        String adminToken = login("admin", "123456");
        createEmployee(adminToken, "setmeal_staff");
        String staffToken = login("setmeal_staff", "password123");

        mockMvc.perform(get("/api/admin/set-meals")
                        .header("Authorization", bearer(staffToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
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
                                "/uploads/test.jpg",
                                "Set meal test dish"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return responseId(result);
    }

    private long createSetMeal(
            String token,
            long categoryId,
            String name,
            String price,
            List<DishItem> dishes
    ) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/set-meals")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(setMealCreateJson(categoryId, name, price, dishes)))
                .andExpect(status().isCreated())
                .andReturn();
        return responseId(result);
    }

    private void createEmployee(String token, String username) throws Exception {
        mockMvc.perform(post("/api/admin/employees")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EmployeeRequest(
                                username,
                                "password123",
                                "Set Meal Staff",
                                "STAFF"
                        ))))
                .andExpect(status().isCreated());
    }

    private void changeSetMealStatus(String token, long id, boolean enabled, int statusCode)
            throws Exception {
        mockMvc.perform(put("/api/admin/set-meals/{id}/status", id)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":" + enabled + "}"))
                .andExpect(status().is(statusCode));
    }

    private void changeDishStatus(String token, long id, boolean enabled, int statusCode)
            throws Exception {
        mockMvc.perform(put("/api/admin/dishes/{id}/status", id)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":" + enabled + "}"))
                .andExpect(status().is(statusCode));
    }

    private void changeCategoryStatus(String token, long id, boolean enabled, int statusCode)
            throws Exception {
        mockMvc.perform(put("/api/admin/categories/{id}/status", id)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":" + enabled + "}"))
                .andExpect(status().is(statusCode));
    }

    private String setMealCreateJson(
            long categoryId,
            String name,
            String price,
            List<DishItem> dishes
    ) throws Exception {
        return objectMapper.writeValueAsString(new SetMealCreate(
                categoryId,
                name,
                new BigDecimal(price),
                "/uploads/set-meal.jpg",
                "Set meal test",
                dishes
        ));
    }

    private String setMealUpdateJson(
            long categoryId,
            String name,
            String price,
            boolean enabled,
            List<DishItem> dishes
    ) throws Exception {
        return objectMapper.writeValueAsString(new SetMealUpdate(
                categoryId,
                name,
                new BigDecimal(price),
                "/uploads/set-meal-updated.jpg",
                "Updated set meal",
                enabled,
                dishes
        ));
    }

    private long responseId(MvcResult result) throws Exception {
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return response.path("data").path("id").asLong();
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest(username, password)
                        )))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return response.path("data").path("accessToken").asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record LoginRequest(String username, String password) {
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

    private record SetMealCreate(
            long categoryId,
            String name,
            BigDecimal price,
            String imageUrl,
            String description,
            List<DishItem> dishes
    ) {
    }

    private record SetMealUpdate(
            long categoryId,
            String name,
            BigDecimal price,
            String imageUrl,
            String description,
            boolean enabled,
            List<DishItem> dishes
    ) {
    }

    private record EmployeeRequest(
            String username,
            String password,
            String displayName,
            String role
    ) {
    }
}
