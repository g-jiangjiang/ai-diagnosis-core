package com.jiangjiang.diagnosis.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;

@Configuration
public class S3Config {

    @Value("${spring.cloud.aws.s3.endpoint}")
    private String endpoint;

    @Value("${spring.cloud.aws.s3.access-key}")
    private String accessKey;

    @Value("${spring.cloud.aws.s3.secret-key}")
    private String secretKey;

    @Value("${spring.cloud.aws.s3.region}")
    private String region;

    @Value("${spring.cloud.aws.s3.bucket}")
    private String bucketName;

    @Bean
    public S3AsyncClient s3AsyncClient() {

        System.out.println(">>> [S3 Config Debug] Endpoint: [" + endpoint + "]");
        System.out.println(">>> [S3 Config Debug] AccessKey: [" + accessKey + "]");
        System.out.println(">>> [S3 Config Debug] SecretKey: [" + secretKey + "]");
        System.out.println(">>> [S3 Config Debug] Region: [" + region + "]");

        return S3AsyncClient.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true) // MinIO 必须开启这个，否则会报错 DNS 解析失败
                        .checksumValidationEnabled(false)
                        .build())
                .build();
    }
}