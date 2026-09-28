package com.example.takeout.server.shared;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.websocket")
public record WebSocketProperties(
        @NotEmpty List<String> allowedOriginPatterns
) {
}
