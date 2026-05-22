package com.example.controller;
import com.example.common.UserContext;

import com.example.common.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * 文件上传控制器，负责把前端图片保存到本地静态目录。
 */
@RestController
@RequestMapping("/api/upload")
public class UploadController {

    @Value("${upload.dir:uploads}")
    private String uploadDir;

    /** 单文件上传。 */
    @PostMapping
    public Result<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return Result.fail("文件为空");
        }

        try {
            // 生成唯一文件名，避免同名文件互相覆盖。
            String originalName = file.getOriginalFilename();
            String ext = "";
            if (originalName != null && originalName.contains(".")) {
                ext = originalName.substring(originalName.lastIndexOf("."));
            }
            String newName = UUID.randomUUID().toString().replace("-", "") + ext;

            // 按日期分目录，便于静态资源按天归档。
            String dateDir = java.time.LocalDate.now().toString();
            Path projectRoot = Paths.get(System.getProperty("user.dir"));
            Path targetDir = projectRoot.resolve(uploadDir).resolve(dateDir);
            Files.createDirectories(targetDir);

            // 保存文件到项目根目录下的上传目录。
            File dest = targetDir.resolve(newName).toFile();
            file.transferTo(dest);

            String url = "/uploads/" + dateDir + "/" + newName;

            Map<String, Object> result = new HashMap<>();
            result.put("url", url);
            result.put("name", originalName);
            return Result.ok(result);
        } catch (IOException e) {
            return Result.fail("上传失败: " + e.getMessage());
        }
    }

    /** 多文件上传。 */
    @PostMapping("/batch")
    public Result<List<Map<String, Object>>> uploadBatch(@RequestParam("files") MultipartFile[] files) {
        List<Map<String, Object>> results = new ArrayList<>();
        for (MultipartFile file : files) {
            Result<Map<String, Object>> r = upload(file);
            if (r.getCode() == 200) {
                results.add(r.getData());
            }
        }
        return Result.ok(results);
    }
}
