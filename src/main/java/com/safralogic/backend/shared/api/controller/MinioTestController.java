package com.safralogic.backend.shared.api.controller;

import com.safralogic.backend.shared.infrastructure.storage.MinioStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/test/minio")
@RequiredArgsConstructor
public class MinioTestController {

    private final MinioStorageService minioStorageService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadTest(@RequestParam("file") MultipartFile file) {
        String fileName = minioStorageService.upload(file);
        return ResponseEntity.ok(Map.of(
            "message", "Upload bem sucedido!",
            "fileName", fileName,
            "status", "success"
        ));
    }
}
