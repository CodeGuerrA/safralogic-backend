package com.safralogic.backend.modules.storage.domain.port;

import org.springframework.web.multipart.MultipartFile;

public interface StorageUploadPort {

    String upload(MultipartFile file);
}
