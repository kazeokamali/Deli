package com.example.takeout.server.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.example.takeout.server.notification.internal.JwtStompChannelInterceptor;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.ExecutorSubscribableChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

@ExtendWith(MockitoExtension.class)
class JwtStompChannelInterceptorTest {
    @Mock
    private JwtDecoder jwtDecoder;

    private JwtStompChannelInterceptor interceptor;
    private ExecutorSubscribableChannel channel;

    @BeforeEach
    void setUp() {
        interceptor = new JwtStompChannelInterceptor(jwtDecoder);
        channel = new ExecutorSubscribableChannel();
    }

    @Test
    void connectShouldAuthenticateBearerTokenWithScopedPrincipal() {
        when(jwtDecoder.decode("user-token")).thenReturn(jwt("7", "USER"));

        Message<?> result = interceptor.preSend(
                message(StompCommand.CONNECT, null, null, "Bearer user-token"),
                channel
        );

        Authentication authentication = (Authentication) StompHeaderAccessor
                .wrap(result)
                .getUser();
        assertNotNull(authentication);
        assertEquals("USER:7", authentication.getName());
        assertEquals("ROLE_USER", authentication.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    void connectShouldRejectMissingOrInvalidBearerToken() {
        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(
                message(StompCommand.CONNECT, null, null, null),
                channel
        ));
        when(jwtDecoder.decode("bad-token")).thenThrow(
                new org.springframework.security.oauth2.jwt.JwtException("bad")
        );
        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(
                message(StompCommand.CONNECT, null, null, "Bearer bad-token"),
                channel
        ));
    }

    @Test
    void subscriptionsShouldEnforceRoleAndKnownDestinations() {
        Authentication user = authentication("user-token", "9", "USER");
        Authentication admin = authentication("admin-token", "2", "ADMIN");

        interceptor.preSend(
                message(StompCommand.SUBSCRIBE, user, "/user/queue/orders", null),
                channel
        );
        interceptor.preSend(
                message(StompCommand.SUBSCRIBE, admin, "/topic/admin/orders", null),
                channel
        );
        interceptor.preSend(
                message(StompCommand.SUBSCRIBE, user, "/topic/store/status", null),
                channel
        );

        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(
                message(StompCommand.SUBSCRIBE, user, "/topic/admin/orders", null),
                channel
        ));
        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(
                message(StompCommand.SUBSCRIBE, admin, "/user/queue/orders", null),
                channel
        ));
        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(
                message(StompCommand.SUBSCRIBE, user, "/topic/unknown", null),
                channel
        ));
    }

    @Test
    void clientsShouldNotSendApplicationMessages() {
        Authentication user = authentication("user-token", "9", "USER");

        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(
                message(StompCommand.SEND, user, "/app/orders", null),
                channel
        ));
    }

    private Authentication authentication(String token, String userId, String role) {
        when(jwtDecoder.decode(token)).thenReturn(jwt(userId, role));
        Message<?> connected = interceptor.preSend(
                message(StompCommand.CONNECT, null, null, "Bearer " + token),
                channel
        );
        return (Authentication) StompHeaderAccessor.wrap(connected).getUser();
    }

    private Message<byte[]> message(
            StompCommand command,
            Authentication authentication,
            String destination,
            String authorization
    ) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setUser(authentication);
        accessor.setDestination(destination);
        if (authorization != null) {
            accessor.setNativeHeader("Authorization", authorization);
        }
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private Jwt jwt(String userId, String role) {
        Instant now = Instant.now();
        return Jwt.withTokenValue(role.toLowerCase() + "-token")
                .header("alg", "HS256")
                .subject(role.toLowerCase())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("uid", userId)
                .claim("roles", List.of(role))
                .build();
    }
}
