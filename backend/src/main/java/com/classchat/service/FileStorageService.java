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

/**
 * 聊天图片本地持久化存储服务。
 * 负责校验图片格式与大小，按日期分目录并使用 UUID 重命名后保存。
 */
@Service
public class FileStorageService {

    /** 允许上传的图片后缀白名单 */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "webp");

    /** 单张图片大小上限：5MB */
    private static final long MAX_SIZE_BYTES = 5L * 1024 * 1024;

    /** 按天归档的日期目录格式 */
    private static final DateTimeFormatter DATE_DIR_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final Path uploadRoot;

    public FileStorageService(@Value("${app.upload-dir}") String uploadDir) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    /**
     * 校验并保存上传的图片文件。
     *
     * @param file 前端表单上传的文件对象
     * @return 保存后的访问 URL、文件名和字节大小
     */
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

        // 按当天日期创建子目录，避免单目录文件过多
        String dateFolder = LocalDate.now().format(DATE_DIR_FMT);
        Path targetDir = uploadRoot.resolve(dateFolder);
        Files.createDirectories(targetDir);

        String savedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path targetFile = targetDir.resolve(savedName);
        file.transferTo(targetFile);

        return new UploadResponse("/uploads/" + dateFolder + "/" + savedName, savedName, file.getSize());
    }

    /**
     * 优先从原始文件名提取扩展名，缺失时（如粘贴截图）根据 Content-Type 推断。
     */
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
