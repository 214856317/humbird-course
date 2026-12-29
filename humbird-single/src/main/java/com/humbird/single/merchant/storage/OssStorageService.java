package com.humbird.single.merchant.storage;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 对象存储服务（1B-02）：S3 协议客户端，本地 RustFS 与云 OSS 只差 endpoint 配置。
 *
 * 教学口径（ADR-04）：
 * - 图片不进 DB、不落应用本地磁盘——容量、多实例共享、备份都是坑；
 * - 后端做"流式中转"：浏览器 → 后端校验 → 对象存储，DB 只存最终 URL；
 * - key 设计：{业务}/{日期}/{随机串}.{扩展名}——不用用户原始文件名（可注入/重名）。
 */
@Service
public class OssStorageService {

    @Value("${humbird.oss.endpoint}")
    private String endpoint;
    @Value("${humbird.oss.region}")
    private String region;
    @Value("${humbird.oss.access-key}")
    private String accessKey;
    @Value("${humbird.oss.secret-key}")
    private String secretKey;
    @Value("${humbird.oss.bucket}")
    private String bucket;
    @Value("${humbird.oss.public-url}")
    private String publicUrl;

    /** 允许的图片扩展名：白名单拒绝怪后缀，不靠 Content-Type 自报家门 */
    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "gif", "webp");
    /** 5MB 上限：课堂场景够用，防止把对象存储当网盘 */
    private static final long MAX_SIZE = 5 * 1024 * 1024;

    private S3Client s3;

    @PostConstruct
    void init() {
        s3 = S3Client.builder()
                .endpointOverride(URI.create(endpoint))   // 关键：S3 协议不变，只换 endpoint
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                .forcePathStyle(true)                     // 本地/自建存储必须 path-style：http://host/bucket/key
                .build();
    }

    /**
     * 上传一张图片，返回可直接访问的 URL。
     * 校验（扩展名白名单 + 大小上限）→ 生成业务 key → putObject → 拼 public URL。
     */
    public String uploadImage(String biz, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择要上传的图片");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new IllegalArgumentException("图片不能超过 5MB");
        }
        String ext = extOf(file.getOriginalFilename());
        if (!ALLOWED_EXT.contains(ext)) {
            throw new IllegalArgumentException("只支持图片格式：" + ALLOWED_EXT);
        }
        String key = biz + "/" + LocalDate.now() + "/" + UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            s3.putObject(PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .contentType(file.getContentType())
                            .build(),
                    RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
        } catch (IOException e) {
            throw new IllegalStateException("读取上传文件失败", e);
        }
        return publicUrl + "/" + key;
    }

    private String extOf(String name) {
        if (name == null || !name.contains(".")) {
            return "";
        }
        return name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}
