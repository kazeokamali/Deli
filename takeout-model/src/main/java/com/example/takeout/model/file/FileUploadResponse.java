package com.example.takeout.model.file;

public record FileUploadResponse(
        String objectName,
        String url,
        long size,
        String contentType
) {
}
