package com.example.takeout.server.catalog.internal;

import com.example.takeout.model.file.FileUploadResponse;
import org.springframework.web.multipart.MultipartFile;

public interface FileStorageService {
    FileUploadResponse storeImage(MultipartFile file);
}
