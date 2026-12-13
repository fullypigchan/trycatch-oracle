package com.app.trycatch.controller.file;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.util.FileCopyUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.io.IOException;
import java.io.UnsupportedEncodingException;

@Controller
public class FileController {
    @ResponseBody
    @GetMapping("/api/files/display")
    public ResponseEntity<byte[]> display(String filePath, String fileName) throws IOException {
        // 첨부 파일이 없는 글(빈 파라미터)이나 지워진 파일은 500 대신 404 → img onerror 대체 이미지 표시
        if (fileName == null || fileName.isBlank()) return ResponseEntity.notFound().build();
        File file = new File("/home/ubuntu/upload/" + (filePath == null ? "" : filePath), fileName);
        if (!file.isFile()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(FileCopyUtils.copyToByteArray(file));
    }

    @GetMapping("/file/download")
    public ResponseEntity<Resource> download(String fileName) throws UnsupportedEncodingException {
        Resource resource = new FileSystemResource("C:/upload/" + fileName);
        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Disposition", "attachment;filename=try_catch" + new String(fileName.substring(fileName.indexOf("_") + 1).getBytes("UTF-8"), "ISO-8859-1"));
        return new ResponseEntity<>(resource, headers, HttpStatus.OK);
    }
//    에러
}