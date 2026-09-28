package com.example.takeout.server.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.example.takeout.server.shared.StorageProperties;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

class StoragePropertiesTest {
    @Test
    void publicUploadPathShouldAcceptDedicatedUrlNamespace() {
        assertThatCode(() -> properties("/uploads"))
                .doesNotThrowAnyException();
        assertThatCode(() -> properties("/assets/menu-images"))
                .doesNotThrowAnyException();
    }

    @Test
    void publicUploadPathShouldRejectReservedOrMalformedNamespace() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties("/api/admin"));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties("/actuator"));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties("/uploads/**"));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties("/uploads/../admin"));
    }

    private StorageProperties properties(String publicUrlPrefix) {
        return new StorageProperties(
                "./data/uploads",
                publicUrlPrefix,
                DataSize.ofMegabytes(5)
        );
    }
}
