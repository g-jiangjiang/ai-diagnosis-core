package com.jiangjiang.diagnosis.common.infrastructure.storage;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Mono;
import software.amazon.awssdk.core.async.AsyncRequestBody;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.nio.ByteBuffer;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileStorageService {

    private final S3AsyncClient s3AsyncClient;

    @Value("${spring.cloud.aws.s3.bucket}")
    private String bucketName;

    @Value("${spring.cloud.aws.s3.public-endpoint}")
    private String publicEndpoint;

    public Mono<String> upload(FilePart filePart) {
        String filename = UUID.randomUUID() + "." + getExtension(filePart.filename());

        return DataBufferUtils.join(filePart.content())
                .flatMap(dataBuffer -> {
                    ByteBuffer byteBuffer = dataBuffer.asByteBuffer();
                    long contentLength = byteBuffer.remaining();

                    PutObjectRequest request = PutObjectRequest.builder()
                            .bucket(bucketName)
                            .key(filename)
                            .contentType(filePart.headers().getContentType().toString())
                            .contentLength(contentLength)
                            .build();

                    return Mono
                            .fromFuture(s3AsyncClient.putObject(request, AsyncRequestBody.fromByteBuffer(byteBuffer)))
                            .doFinally(signal -> DataBufferUtils.release(dataBuffer));
                })
                .map(response -> {
                    // 🔥 核心修复：确保 endpoint 后面没有斜杠，防止拼接出 "http://host//bucket"
                    String safeEndpoint = StringUtils.trimTrailingCharacter(publicEndpoint, '/');
                    String publicUrl = safeEndpoint + "/" + bucketName + "/" + filename;

                    log.info("File uploaded successfully: {}", publicUrl);
                    return publicUrl;
                });
    }

    private String getExtension(String filename) {
        if (filename == null || !filename.contains("."))
            return "png";
        return filename.substring(filename.lastIndexOf(".") + 1);
    }
}