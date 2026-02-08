package com.jiangjiang.diagnosis.domain.ticket.controller;

import com.jiangjiang.diagnosis.common.infrastructure.storage.FileStorageService;
import com.jiangjiang.diagnosis.common.model.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/files")
@RequiredArgsConstructor
public class FileController {

    private final FileStorageService fileStorageService;

    /**
     * Upload image or log file
     * Returns the public URL stored in MinIO
     */
    @PostMapping("/upload")
    public Mono<Result<Map<String, String>>> upload(@RequestPart("file") Mono<FilePart> filePartMono) {
        return filePartMono
                .flatMap(fileStorageService::upload)
                .map(url -> Result.success(Map.of("url", url)));
    }
}