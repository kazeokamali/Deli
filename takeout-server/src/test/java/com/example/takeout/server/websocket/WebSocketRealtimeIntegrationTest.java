package com.example.takeout.server.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.takeout.model.store.StoreStatus;
import com.example.takeout.model.store.StoreStatusResponse;
import com.example.takeout.server.TakeoutApplication;
import com.example.takeout.server.notification.internal.RealtimeNotificationListener;
import com.example.takeout.server.store.StoreStatusService;
import com.fasterxml.jackson.databind.JsonNode;
import java.lang.reflect.Type;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

@SpringBootTest(
        classes = TakeoutApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("test")
class WebSocketRealtimeIntegrationTest {
    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private StoreStatusService storeStatusService;

    private WebSocketStompClient stompClient;
    private StompSession session;
    private ThreadPoolTaskScheduler taskScheduler;

    @BeforeEach
    void setUp() {
        storeStatusService.update(StoreStatus.OPEN);
        taskScheduler = new ThreadPoolTaskScheduler();
        taskScheduler.setThreadNamePrefix("stomp-test-");
        taskScheduler.initialize();
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new MappingJackson2MessageConverter());
        stompClient.setDefaultHeartbeat(new long[]{0, 0});
        stompClient.setTaskScheduler(taskScheduler);
    }

    @AfterEach
    void tearDown() {
        storeStatusService.update(StoreStatus.OPEN);
        if (session != null && session.isConnected()) {
            session.disconnect();
        }
        stompClient.stop();
        taskScheduler.shutdown();
    }

    @Test
    void authenticatedClientShouldReceiveStoreStatusBroadcast() throws Exception {
        String token = adminLogin();
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        session = stompClient.connectAsync(
                        "ws://localhost:" + port + "/ws",
                        new WebSocketHttpHeaders(),
                        connectHeaders,
                        new StompSessionHandlerAdapter() {
                        }
                )
                .get(5, TimeUnit.SECONDS);
        ArrayBlockingQueue<StoreStatusResponse> messages = new ArrayBlockingQueue<>(1);
        session.subscribe(
                RealtimeNotificationListener.STORE_STATUS_TOPIC,
                new StompFrameHandler() {
                    @Override
                    public Type getPayloadType(StompHeaders headers) {
                        return StoreStatusResponse.class;
                    }

                    @Override
                    public void handleFrame(StompHeaders headers, Object payload) {
                        messages.offer((StoreStatusResponse) payload);
                    }
                }
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<JsonNode> response = restTemplate.exchange(
                "/api/admin/store/status",
                HttpMethod.PUT,
                new HttpEntity<>(Map.of("status", "CLOSED"), headers),
                JsonNode.class
        );
        assertTrue(response.getStatusCode().is2xxSuccessful());

        StoreStatusResponse notification = messages.poll(5, TimeUnit.SECONDS);
        assertNotNull(notification);
        assertEquals(StoreStatus.CLOSED, notification.status());
    }

    private String adminLogin() {
        ResponseEntity<JsonNode> response = restTemplate.postForEntity(
                "/api/admin/auth/login",
                Map.of("username", "admin", "password", "123456"),
                JsonNode.class
        );
        assertTrue(response.getStatusCode().is2xxSuccessful());
        assertNotNull(response.getBody());
        return response.getBody().path("data").path("accessToken").asText();
    }
}
