package com.classchat.service;

import com.classchat.dto.ChatDtos.UploadResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "webp");
    private static final long MAX_SIZE_BYTES = 5L * 1024 * 1024;
    private static final DateTimeFormatter DATE_DIR_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final Path uploadRoot;

    public FileStorageService(@Value("${app.upload-dir}") String uploadDir) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public UploadResponse storeImage(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择要上传的图片");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new IllegalArgumentException("单张图片大小不能超过 5MB");
        }

        String originalName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = extractExtension(originalName, file.getContentType());
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("仅支持 JPG、PNG、GIF、WebP 格式图片");
        }

        String dateFolder = LocalDate.now().format(DATE_DIR_FMT);
        Path targetDir = uploadRoot.resolve(dateFolder);
        Files.createDirectories(targetDir);

        String savedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path targetFile = targetDir.resolve(savedName);
        file.transferTo(targetFile);

        return new UploadResponse("/uploads/" + dateFolder + "/" + savedName, savedName, file.getSize());
    }

    private String extractExtension(String filename, String contentType) {
        int dot = filename.lastIndexOf('.');
        if (dot >= 0 && dot < filename.length() - 1) {
            return filename.substring(dot + 1).toLowerCase();
        }
        if (contentType != null) {
            return switch (contentType.toLowerCase()) {
                case "image/png" -> "png";
                case "image/gif" -> "gif";
                case "image/webp" -> "webp";
                case "image/jpeg", "image/jpg" -> "jpg";
                default -> "";
            };
        }
        return "";
    }
}
