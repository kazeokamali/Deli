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
class AdminUserControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void employeeEndpointsShouldRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/admin/employees"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40100));
    }

    @Test
    void administratorShouldCreateAndListEmployee() throws Exception {
        String token = login("admin", "123456");

        mockMvc.perform(post("/api/admin/employees")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEmployeeJson("operator", "Operator", "STAFF")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.username").value("operator"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.role").value("STAFF"))
                .andExpect(jsonPath("$.data.enabled").value(true));

        mockMvc.perform(get("/api/admin/employees")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].username").value("admin"))
                .andExpect(jsonPath("$.data[1].username").value("operator"));
    }

    @Test
    void duplicateUsernameShouldReturnConflict() throws Exception {
        String token = login("admin", "123456");
        createEmployee(token, "duplicate", "First User", "STAFF");

        mockMvc.perform(post("/api/admin/employees")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEmployeeJson("duplicate", "Second User", "STAFF")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40900))
                .andExpect(jsonPath("$.message").value("username already exists"));
    }

    @Test
    void administratorShouldUpdateEmployeeAndResetPassword() throws Exception {
        String adminToken = login("admin", "123456");
        long employeeId = createEmployee(adminToken, "cashier", "Cashier", "STAFF");

        mockMvc.perform(put("/api/admin/employees/{id}", employeeId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "displayName": "Senior Cashier",
                                  "role": "STAFF",
                                  "enabled": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayName").value("Senior Cashier"));

        mockMvc.perform(put("/api/admin/employees/{id}/password", employeeId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"newPassword": "new-password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        login("cashier", "new-password");
    }

    @Test
    void staffShouldNotManageEmployees() throws Exception {
        String adminToken = login("admin", "123456");
        createEmployee(adminToken, "staff_user", "Staff User", "STAFF");
        String staffToken = login("staff_user", "password123");

        mockMvc.perform(get("/api/admin/employees")
                        .header("Authorization", bearer(staffToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
    }

    @Test
    void administratorShouldDeleteEmployee() throws Exception {
        String token = login("admin", "123456");
        long employeeId = createEmployee(token, "temporary", "Temporary User", "STAFF");

        mockMvc.perform(delete("/api/admin/employees/{id}", employeeId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/api/admin/employees/{id}", employeeId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));
    }

    @Test
    void administratorShouldNotDeleteCurrentAccount() throws Exception {
        LoginResult login = loginResult("admin", "123456");

        mockMvc.perform(delete("/api/admin/employees/{id}", login.userId())
                        .header("Authorization", bearer(login.accessToken())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("cannot delete current user"));
    }

    @Test
    void systemShouldKeepAtLeastOneEnabledAdministrator() throws Exception {
        LoginResult login = loginResult("admin", "123456");

        mockMvc.perform(put("/api/admin/employees/{id}", login.userId())
                        .header("Authorization", bearer(login.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "displayName": "Test Administrator",
                                  "role": "ADMIN",
                                  "enabled": false
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("at least one enabled administrator is required"));
    }

    private long createEmployee(
            String token,
            String username,
            String displayName,
            String role
    ) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/employees")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createEmployeeJson(username, displayName, role)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return response.path("data").path("id").asLong();
    }

    private String createEmployeeJson(String username, String displayName, String role)
            throws Exception {
        return objectMapper.writeValueAsString(new CreateEmployeeRequest(
                username,
                "password123",
                displayName,
                role
        ));
    }

    private String login(String username, String password) throws Exception {
        return loginResult(username, password).accessToken();
    }

    private LoginResult loginResult(String username, String password) throws Exception {
        String request = objectMapper.writeValueAsString(new LoginRequest(username, password));
        MvcResult result = mockMvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        String token = response.path("data").path("accessToken").asText();
        JsonNode payload = objectMapper.readTree(java.util.Base64.getUrlDecoder()
                .decode(token.split("\\.")[1]));
        return new LoginResult(token, Long.parseLong(payload.path("uid").asText()));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record LoginRequest(String username, String password) {
    }

    private record CreateEmployeeRequest(
            String username,
            String password,
            String displayName,
            String role
    ) {
    }

    private record LoginResult(String accessToken, long userId) {
    }
}
