package com.fangu.middle.file;

import com.fangu.middle.common.BizException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

/**
 * 凭证文件存储。
 * 一期使用本地磁盘占位（app.upload.dir），后续接入 MinIO 时仅替换本类实现。
 */
@Service
public class FileStorageService {

    private static final long MAX_SIZE = 10L * 1024 * 1024;
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "application/pdf");

    private final Path dir;

    public FileStorageService(@Value("${app.upload.dir:./uploads}") String dir) {
        this.dir = Paths.get(dir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.dir);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建凭证存储目录：" + this.dir, e);
        }
    }

    public UploadResult store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(40001, "请选择要上传的文件");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BizException(40001, "单个文件不能超过 10MB");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new BizException(40001, "发票仅支持 jpg / png / webp / pdf 格式");
        }
        String fileName = UUID.randomUUID().toString().replace("-", "") + extension(contentType, file.getOriginalFilename());
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, dir.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BizException(500, "文件保存失败，请重试");
        }
        return new UploadResult("/api/v1/public/files/" + fileName, file.getOriginalFilename());
    }

    private String extension(String contentType, String originalName) {
        if (originalName != null) {
            int dot = originalName.lastIndexOf('.');
            if (dot >= 0 && dot < originalName.length() - 1) {
                String ext = originalName.substring(dot).toLowerCase();
                if (ext.matches("\\.(jpe?g|png|webp|pdf)")) {
                    return ext;
                }
            }
        }
        return switch (contentType) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            case "application/pdf" -> ".pdf";
            default -> ".jpg";
        };
    }

    public record UploadResult(String url, String name) {
    }
}
