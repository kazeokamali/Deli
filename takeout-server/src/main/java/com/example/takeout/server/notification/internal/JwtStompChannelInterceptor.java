package com.example.takeout.server.notification.internal;

import java.util.Collection;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class JwtStompChannelInterceptor implements ChannelInterceptor {
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ADMIN_ORDER_TOPIC = "/topic/admin/orders";
    private static final String STORE_STATUS_TOPIC = "/topic/store/status";
    private static final String USER_ORDER_QUEUE = "/user/queue/orders";

    private final JwtDecoder jwtDecoder;

    public JwtStompChannelInterceptor(JwtDecoder jwtDecoder) {
        this.jwtDecoder = jwtDecoder;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(
                message,
                StompHeaderAccessor.class
        );
        if (accessor == null) {
            return message;
        }
        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT) {
            accessor.setUser(authenticate(accessor));
        } else if (command == StompCommand.SUBSCRIBE) {
            authorizeSubscription(accessor);
        } else if (command == StompCommand.SEND) {
            throw new AccessDeniedException("client messages are not supported");
        }
        return message;
    }

    private Authentication authenticate(StompHeaderAccessor accessor) {
        String authorization = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(authorization) || !authorization.startsWith(BEARER_PREFIX)) {
            throw new AccessDeniedException("missing WebSocket bearer token");
        }

        try {
            Jwt jwt = jwtDecoder.decode(authorization.substring(BEARER_PREFIX.length()));
            List<String> roles = jwt.getClaimAsStringList("roles");
            String userId = jwt.getClaimAsString("uid");
            if (roles == null || roles.isEmpty() || !StringUtils.hasText(userId)) {
                throw new AccessDeniedException("invalid WebSocket identity");
            }
            List<SimpleGrantedAuthority> authorities = roles.stream()
                    .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .toList();
            String principalPrefix = roles.contains("USER") ? "USER:" : "ADMIN:";
            return new UsernamePasswordAuthenticationToken(
                    principalPrefix + userId,
                    jwt,
                    authorities
            );
        } catch (JwtException exception) {
            throw new AccessDeniedException("invalid WebSocket bearer token", exception);
        }
    }

    private void authorizeSubscription(StompHeaderAccessor accessor) {
        if (!(accessor.getUser() instanceof Authentication authentication)
                || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("WebSocket authentication is required");
        }

        String destination = accessor.getDestination();
        if (ADMIN_ORDER_TOPIC.equals(destination)) {
            requireRole(authentication.getAuthorities(), "ROLE_ADMIN");
            return;
        }
        if (USER_ORDER_QUEUE.equals(destination)) {
            requireRole(authentication.getAuthorities(), "ROLE_USER");
            return;
        }
        if (STORE_STATUS_TOPIC.equals(destination)) {
            return;
        }
        throw new AccessDeniedException("subscription destination is not allowed");
    }

    private void requireRole(
            Collection<? extends GrantedAuthority> authorities,
            String requiredRole
    ) {
        boolean allowed = authorities.stream()
                .anyMatch(authority -> requiredRole.equals(authority.getAuthority()));
        if (!allowed) {
            throw new AccessDeniedException("subscription is forbidden");
        }
    }
}
