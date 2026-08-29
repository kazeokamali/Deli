package com.example.takeout.server.config;

import java.nio.file.Path;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        String root,
        String publicUrlPrefix,
        DataSize maxImageSize
) {
    private static final List<String> RESERVED_URL_PREFIXES = List.of(
            "/api",
            "/actuator",
            "/swagger-ui",
            "/v3/api-docs"
    );

    public StorageProperties {
        if (root == null || root.isBlank()) {
            throw new IllegalArgumentException("app.storage.root must not be blank");
        }
        if (publicUrlPrefix == null
                || !publicUrlPrefix.startsWith("/")
                || publicUrlPrefix.endsWith("/")
                || publicUrlPrefix.contains("//")
                || publicUrlPrefix.contains("..")
                || !publicUrlPrefix.matches("/[A-Za-z0-9/_-]+")) {
            throw new IllegalArgumentException(
                    "app.storage.public-url-prefix must be a valid absolute URL path"
            );
        }
        if (RESERVED_URL_PREFIXES.stream().anyMatch(
                reserved -> publicUrlPrefix.equals(reserved)
                        || publicUrlPrefix.startsWith(reserved + "/")
        )) {
            throw new IllegalArgumentException(
                    "app.storage.public-url-prefix must not use a reserved application path"
            );
        }
        if (maxImageSize == null || maxImageSize.toBytes() <= 0) {
            throw new IllegalArgumentException("app.storage.max-image-size must be positive");
        }
    }

    public Path rootPath() {
        return Path.of(root).toAbsolutePath().normalize();
    }
}
