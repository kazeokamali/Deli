package com.example.takeout.server.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.takeout.server.TakeoutApplication;
import com.example.takeout.server.config.StorageProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(classes = TakeoutApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FileUploadControllerTest {
    private static final byte[] PNG_BYTES = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x00
    };

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StorageProperties storageProperties;

    @Test
    void uploadShouldRequireAdministratorAuthentication() throws Exception {
        MockMultipartFile file = imageFile("unauthorized.png", "image/png", PNG_BYTES);

        mockMvc.perform(multipart("/api/admin/files/images").file(file))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40100));
    }

    @Test
    void administratorShouldUploadAndPubliclyReadImage() throws Exception {
        String token = login();
        MockMultipartFile file = imageFile("menu.png", "image/png", PNG_BYTES);
        MvcResult uploadResult = mockMvc.perform(multipart("/api/admin/files/images")
                        .file(file)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.objectName").isNotEmpty())
                .andExpect(jsonPath("$.data.url").value(
                        org.hamcrest.Matchers.startsWith("/uploads/")
                ))
                .andExpect(jsonPath("$.data.size").value(PNG_BYTES.length))
                .andExpect(jsonPath("$.data.contentType").value("image/png"))
                .andReturn();

        JsonNode response = objectMapper.readTree(uploadResult.getResponse().getContentAsString());
        String objectName = response.path("data").path("objectName").asText();
        String url = response.path("data").path("url").asText();
        Path storedFile = storageProperties.rootPath().resolve(objectName);
        try {
            mockMvc.perform(get(url))
                    .andExpect(status().isOk())
                    .andExpect(content().bytes(PNG_BYTES));
        } finally {
            Files.deleteIfExists(storedFile);
        }
    }

    @Test
    void invalidOrMissingImageTypeShouldReturnBadRequest() throws Exception {
        String token = login();
        MockMultipartFile fakeImage = imageFile(
                "fake.png",
                "image/png",
                "not an image".getBytes()
        );
        MockMultipartFile missingType = imageFile("unknown", null, PNG_BYTES);

        mockMvc.perform(multipart("/api/admin/files/images")
                        .file(fakeImage)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("only valid JPEG, PNG, or WebP images are supported"));

        mockMvc.perform(multipart("/api/admin/files/images")
                        .file(missingType)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    @Test
    void imageLargerThanBusinessLimitShouldReturnPayloadTooLarge() throws Exception {
        String token = login();
        byte[] oversized = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(PNG_BYTES, 0, oversized, 0, PNG_BYTES.length);
        MockMultipartFile file = imageFile("large.png", "image/png", oversized);

        mockMvc.perform(multipart("/api/admin/files/images")
                        .file(file)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value(41300))
                .andExpect(jsonPath("$.message").value("image file is too large"));
    }

    private MockMultipartFile imageFile(String filename, String contentType, byte[] content) {
        return new MockMultipartFile("file", filename, contentType, content);
    }

    private String login() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return response.path("data").path("accessToken").asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
