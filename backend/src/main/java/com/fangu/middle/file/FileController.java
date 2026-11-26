package com.fangu.middle.file;

import com.fangu.middle.common.R;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 凭证上传：需登录；文件访问走 /public/files/**（无需登录） */
@RestController
@RequestMapping("/files")
@RequiredArgsConstructor
public class FileController {

    private final FileStorageService fileStorageService;

    @PostMapping("/upload")
    public R<FileStorageService.UploadResult> upload(@RequestParam("file") MultipartFile file) {
        return R.ok(fileStorageService.store(file));
    }
}
