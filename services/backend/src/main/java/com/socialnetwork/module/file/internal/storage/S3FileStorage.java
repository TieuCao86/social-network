package com.socialnetwork.module.file.internal.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;

/** Lưu file lên dịch vụ tương thích S3 (Supabase Storage, R2, MinIO...). */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.file.storage", havingValue = "s3")
public class S3FileStorage implements FileStorage, DisposableBean {

    private static final String SCHEME = "s3://";
    private static final Duration LINK_TTL = Duration.ofHours(1);

    private final S3Client s3;
    private final S3Presigner presigner;
    private final String bucket;

    public S3FileStorage(
            @Value("${app.file.s3.endpoint}") String endpoint,
            @Value("${app.file.s3.region}") String region,
            @Value("${app.file.s3.bucket}") String bucket,
            @Value("${app.file.s3.access-key}") String accessKey,
            @Value("${app.file.s3.secret-key}") String secretKey
    ) {
        var credentials = StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey));
        var config = S3Configuration.builder().pathStyleAccessEnabled(true).build();
        URI uri = URI.create(endpoint);

        this.s3 = S3Client.builder()
                .endpointOverride(uri)
                .region(Region.of(region))
                .credentialsProvider(credentials)
                .serviceConfiguration(config)
                .build();
        this.presigner = S3Presigner.builder()
                .endpointOverride(uri)
                .region(Region.of(region))
                .credentialsProvider(credentials)
                .serviceConfiguration(config)
                .build();
        this.bucket = bucket;
    }

    @Override
    public String save(String storedName, MultipartFile file, String contentType) throws IOException {
        String key = "uploads/" + storedName;
        try (InputStream in = file.getInputStream()) {
            s3.putObject(
                    PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType).build(),
                    RequestBody.fromInputStream(in, file.getSize()));
        }
        return SCHEME + bucket + "/" + key;
    }

    @Override
    public Resource load(String location) {
        throw new UnsupportedOperationException("File nằm trên S3, dùng presignedUrl");
    }

    @Override
    public Optional<URI> presignedUrl(String location) {
        var get = GetObjectRequest.builder().bucket(bucket).key(keyOf(location)).build();
        var request = GetObjectPresignRequest.builder().signatureDuration(LINK_TTL).getObjectRequest(get).build();
        try {
            return Optional.of(presigner.presignGetObject(request).url().toURI());
        } catch (Exception e) {
            throw new IllegalStateException("Không tạo được link tải file", e);
        }
    }

    @Override
    public void delete(String location) {
        try {
            s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(keyOf(location)).build());
        } catch (Exception e) {
            log.error("Không xoá được file {}", location, e);
        }
    }

    private String keyOf(String location) {
        String prefix = SCHEME + bucket + "/";
        if (location == null || !location.startsWith(prefix)) {
            throw new IllegalStateException("File không thuộc bucket " + bucket + ": " + location);
        }
        return location.substring(prefix.length());
    }

    @Override
    public void destroy() {
        s3.close();
        presigner.close();
    }
}