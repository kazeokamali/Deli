package com.example.takeout.server.catalog.internal;

import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.model.file.FileUploadResponse;
import com.example.takeout.server.shared.StorageProperties;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class LocalFileStorageService implements FileStorageService, InitializingBean {
    private static final DateTimeFormatter DATE_PATH = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final Map<String, String> IMAGE_EXTENSIONS = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp"
    );

    private final StorageProperties properties;

    public LocalFileStorageService(StorageProperties properties) {
        this.properties = properties;
    }

    @Override
    public void afterPropertiesSet() {
        try {
            Files.createDirectories(properties.rootPath());
        } catch (IOException exception) {
            throw new IllegalStateException("failed to initialize local storage", exception);
        }
    }

    @Override
    public FileUploadResponse storeImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "image file must not be empty");
        }
        if (file.getSize() > properties.maxImageSize().toBytes()) {
            throw new BusinessException(ErrorCode.PAYLOAD_TOO_LARGE, "image file is too large");
        }

        String contentType = file.getContentType();
        String extension = contentType == null ? null : IMAGE_EXTENSIONS.get(contentType);
        if (extension == null || !hasValidSignature(file, contentType)) {
            throw new BusinessException(
                    ErrorCode.BAD_REQUEST,
                    "only valid JPEG, PNG, or WebP images are supported"
            );
        }

        String datePath = LocalDate.now().format(DATE_PATH);
        String objectName = datePath + "/" + UUID.randomUUID() + extension;
        Path target = properties.rootPath().resolve(objectName).normalize();
        if (!target.startsWith(properties.rootPath())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "invalid storage path");
        }

        try {
            Files.createDirectories(target.getParent());
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "failed to store image");
        }

        return new FileUploadResponse(
                objectName,
                properties.publicUrlPrefix() + "/" + objectName,
                file.getSize(),
                contentType
        );
    }

    private boolean hasValidSignature(MultipartFile file, String contentType) {
        byte[] header = new byte[12];
        try (InputStream inputStream = file.getInputStream()) {
            int length = inputStream.read(header);
            return switch (contentType) {
                case "image/jpeg" -> length >= 3
                        && unsigned(header[0]) == 0xFF
                        && unsigned(header[1]) == 0xD8
                        && unsigned(header[2]) == 0xFF;
                case "image/png" -> length >= 8
                        && unsigned(header[0]) == 0x89
                        && header[1] == 0x50
                        && header[2] == 0x4E
                        && header[3] == 0x47
                        && header[4] == 0x0D
                        && header[5] == 0x0A
                        && header[6] == 0x1A
                        && header[7] == 0x0A;
                case "image/webp" -> length >= 12
                        && header[0] == 'R'
                        && header[1] == 'I'
                        && header[2] == 'F'
                        && header[3] == 'F'
                        && header[8] == 'W'
                        && header[9] == 'E'
                        && header[10] == 'B'
                        && header[11] == 'P';
                default -> false;
            };
        } catch (IOException exception) {
            return false;
        }
    }

    private int unsigned(byte value) {
        return value & 0xFF;
    }
}
