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
class UserAddressControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void addressEndpointsShouldRequireUserAuthentication() throws Exception {
        mockMvc.perform(get("/api/user/addresses"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40100));
    }

    @Test
    void addressBookShouldMaintainExactlyOneDefaultAddress() throws Exception {
        String token = register("address_user");
        long homeId = createAddress(token, "Home", "No. 1 Home Road", false);
        long officeId = createAddress(token, "Office", "No. 2 Office Road", false);

        mockMvc.perform(get("/api/user/addresses")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value(homeId))
                .andExpect(jsonPath("$.data[0].isDefault").value(true))
                .andExpect(jsonPath("$.data[1].id").value(officeId))
                .andExpect(jsonPath("$.data[1].isDefault").value(false));

        mockMvc.perform(put("/api/user/addresses/{id}/default", officeId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isDefault").value(true));

        mockMvc.perform(put("/api/user/addresses/{id}", officeId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressJson("Office", "Updated Office Road", false)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("default address cannot be unset directly"));

        mockMvc.perform(delete("/api/user/addresses/{id}", officeId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/user/addresses/{id}", homeId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isDefault").value(true));
    }

    @Test
    void userShouldCreateReadAndUpdateOwnAddress() throws Exception {
        String token = register("address_crud_user");
        long addressId = createAddress(token, "Home", "Original Detail", true);

        mockMvc.perform(put("/api/user/addresses/{id}", addressId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressJson("Family", "Updated Detail", true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.label").value("Family"))
                .andExpect(jsonPath("$.data.detail").value("Updated Detail"))
                .andExpect(jsonPath("$.data.phone").value("13800138000"));
    }

    @Test
    void usersShouldNotAccessEachOthersAddresses() throws Exception {
        String ownerToken = register("address_owner");
        String otherToken = register("address_other");
        long addressId = createAddress(ownerToken, "Private", "Private Detail", true);

        mockMvc.perform(get("/api/user/addresses/{id}", addressId)
                        .header("Authorization", bearer(otherToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("address not found"));

        mockMvc.perform(delete("/api/user/addresses/{id}", addressId)
                        .header("Authorization", bearer(otherToken)))
                .andExpect(status().isNotFound());
    }

    @Test
    void addressShouldValidatePhoneFormat() throws Exception {
        String token = register("address_validation");

        mockMvc.perform(post("/api/user/addresses")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "label": "Home",
                                  "receiverName": "Receiver",
                                  "phone": "invalid-phone",
                                  "province": "Zhejiang",
                                  "city": "Hangzhou",
                                  "district": "Xihu",
                                  "detail": "No. 1 Road",
                                  "isDefault": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    private long createAddress(String token, String label, String detail, boolean isDefault)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/user/addresses")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressJson(label, detail, isDefault)))
                .andExpect(status().isCreated())
                .andReturn();
        return responseId(result);
    }

    private String register(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/user/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(
                                username,
                                "password123",
                                "Address User"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data")
                .path("accessToken")
                .asText();
    }

    private String addressJson(String label, String detail, boolean isDefault) throws Exception {
        return objectMapper.writeValueAsString(new AddressRequest(
                label,
                "Receiver",
                "13800138000",
                "Zhejiang",
                "Hangzhou",
                "Xihu",
                detail,
                isDefault
        ));
    }

    private long responseId(MvcResult result) throws Exception {
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return response.path("data").path("id").asLong();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record RegisterRequest(String username, String password, String displayName) {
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
}
