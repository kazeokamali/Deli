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
class CatalogManagementControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void adminEndpointsShouldRequireAuthenticationWhileCatalogIsPublic() throws Exception {
        mockMvc.perform(get("/api/admin/categories"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40100));

        mockMvc.perform(get("/api/catalog/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    void administratorShouldManageAndFilterCategories() throws Exception {
        String token = login("admin", "123456");
        long drinksId = createCategory(token, "Drinks", "DISH", 20);
        createCategory(token, "Popular", "DISH", 10);

        mockMvc.perform(get("/api/admin/categories")
                        .header("Authorization", bearer(token))
                        .param("type", "DISH")
                        .param("name", "Drink"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(drinksId));

        mockMvc.perform(put("/api/admin/categories/{id}", drinksId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Cold Drinks",
                                  "type": "DISH",
                                  "sortOrder": 5,
                                  "enabled": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Cold Drinks"))
                .andExpect(jsonPath("$.data.sortOrder").value(5));

        mockMvc.perform(get("/api/catalog/categories").param("type", "DISH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("Cold Drinks"))
                .andExpect(jsonPath("$.data[0].enabled").doesNotExist())
                .andExpect(jsonPath("$.data[1].name").value("Popular"));
    }

    @Test
    void duplicateAndInvalidCategoryShouldReturnClientErrors() throws Exception {
        String token = login("admin", "123456");
        createCategory(token, "Rice", "DISH", 1);

        mockMvc.perform(post("/api/admin/categories")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoryJson("Rice", "DISH", 2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("category name already exists"));

        mockMvc.perform(post("/api/admin/categories")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoryJson("Invalid", "DISH", -1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    @Test
    void administratorShouldCreatePageUpdateAndDeleteDishes() throws Exception {
        String token = login("admin", "123456");
        long categoryId = createCategory(token, "Main Course", "DISH", 1);
        long riceId = createDish(token, categoryId, "Egg Fried Rice", "18.50");
        createDish(token, categoryId, "Beef Rice", "26.00");

        mockMvc.perform(get("/api/admin/dishes")
                        .header("Authorization", bearer(token))
                        .param("page", "1")
                        .param("size", "1")
                        .param("categoryId", Long.toString(categoryId))
                        .param("name", "Rice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(1))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.records.length()").value(1))
                .andExpect(jsonPath("$.data.records[0].categoryName").value("Main Course"));

        mockMvc.perform(put("/api/admin/dishes/{id}", riceId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dishUpdateJson(
                                categoryId,
                                "Premium Egg Fried Rice",
                                "22.00",
                                true
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Premium Egg Fried Rice"))
                .andExpect(jsonPath("$.data.price").value(22.0));

        mockMvc.perform(delete("/api/admin/dishes/{id}", riceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/dishes/{id}", riceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void dishNameMustBeUniqueAndPageArgumentsMustBeValid() throws Exception {
        String token = login("admin", "123456");
        long categoryId = createCategory(token, "Snacks", "DISH", 1);
        createDish(token, categoryId, "French Fries", "12.00");

        mockMvc.perform(post("/api/admin/dishes")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dishCreateJson(categoryId, "French Fries", "13.00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("dish name already exists"));

        mockMvc.perform(get("/api/admin/dishes")
                        .header("Authorization", bearer(token))
                        .param("page", "0")
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    @Test
    void dishesMustBelongToDishCategories() throws Exception {
        String token = login("admin", "123456");
        long setMealCategoryId = createCategory(token, "Lunch Sets", "SET_MEAL", 1);

        mockMvc.perform(post("/api/admin/dishes")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dishCreateJson(setMealCategoryId, "Invalid Dish", "10.00")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("category type must be DISH"));
    }

    @Test
    void categoryStatusAndDeletionShouldRespectDishReferences() throws Exception {
        String token = login("admin", "123456");
        long categoryId = createCategory(token, "Desserts", "DISH", 1);
        long dishId = createDish(token, categoryId, "Cheesecake", "25.00");

        changeCategoryStatus(token, categoryId, false, 409);
        changeDishStatus(token, dishId, false, 200);
        changeCategoryStatus(token, categoryId, false, 200);

        mockMvc.perform(get("/api/catalog/categories").param("type", "DISH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        changeDishStatus(token, dishId, true, 409);

        mockMvc.perform(delete("/api/admin/categories/{id}", categoryId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("category cannot be deleted while it contains dishes"));

        mockMvc.perform(delete("/api/admin/dishes/{id}", dishId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/admin/categories/{id}", categoryId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    @Test
    void publicCatalogShouldOnlyExposeEnabledCategoriesAndDishes() throws Exception {
        String token = login("admin", "123456");
        long categoryId = createCategory(token, "Noodles", "DISH", 1);
        long enabledDishId = createDish(token, categoryId, "Beef Noodles", "30.00");
        long disabledDishId = createDish(token, categoryId, "Cold Noodles", "16.00");
        changeDishStatus(token, disabledDishId, false, 200);

        mockMvc.perform(get("/api/catalog/dishes").param("categoryId", Long.toString(categoryId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(enabledDishId))
                .andExpect(jsonPath("$.data[0].name").value("Beef Noodles"))
                .andExpect(jsonPath("$.data[0].updatedAt").doesNotExist());

        mockMvc.perform(get("/api/catalog/dishes").param("categoryId", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    @Test
    void staffShouldNotManageCatalog() throws Exception {
        String adminToken = login("admin", "123456");
        createEmployee(adminToken, "catalog_staff");
        String staffToken = login("catalog_staff", "password123");

        mockMvc.perform(get("/api/admin/categories")
                        .header("Authorization", bearer(staffToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
    }

    private long createCategory(String token, String name, String type, int sortOrder)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/categories")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoryJson(name, type, sortOrder)))
                .andExpect(status().isCreated())
                .andReturn();
        return responseId(result);
    }

    private long createDish(String token, long categoryId, String name, String price)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/dishes")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dishCreateJson(categoryId, name, price)))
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
                                "Catalog Staff",
                                "STAFF"
                        ))))
                .andExpect(status().isCreated());
    }

    private void changeCategoryStatus(String token, long id, boolean enabled, int expectedStatus)
            throws Exception {
        mockMvc.perform(put("/api/admin/categories/{id}/status", id)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":" + enabled + "}"))
                .andExpect(status().is(expectedStatus));
    }

    private void changeDishStatus(String token, long id, boolean enabled, int expectedStatus)
            throws Exception {
        mockMvc.perform(put("/api/admin/dishes/{id}/status", id)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":" + enabled + "}"))
                .andExpect(status().is(expectedStatus));
    }

    private String categoryJson(String name, String type, int sortOrder) throws Exception {
        return objectMapper.writeValueAsString(new CategoryRequest(name, type, sortOrder));
    }

    private String dishCreateJson(long categoryId, String name, String price) throws Exception {
        return objectMapper.writeValueAsString(new DishRequest(
                categoryId,
                name,
                new BigDecimal(price),
                "https://example.com/dish.jpg",
                "Test dish"
        ));
    }

    private String dishUpdateJson(long categoryId, String name, String price, boolean enabled)
            throws Exception {
        return objectMapper.writeValueAsString(new DishUpdate(
                categoryId,
                name,
                new BigDecimal(price),
                "https://example.com/updated.jpg",
                "Updated dish",
                enabled
        ));
    }

    private long responseId(MvcResult result) throws Exception {
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return response.path("data").path("id").asLong();
    }

    private String login(String username, String password) throws Exception {
        String body = objectMapper.writeValueAsString(new LoginRequest(username, password));
        MvcResult result = mockMvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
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

    private record DishUpdate(
            long categoryId,
            String name,
            BigDecimal price,
            String imageUrl,
            String description,
            boolean enabled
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
