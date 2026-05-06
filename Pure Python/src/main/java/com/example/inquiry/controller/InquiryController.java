package com.example.inquiry.controller;

import com.example.inquiry.entity.PriceRecord;
import com.example.inquiry.service.InquiryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class InquiryController {

    private final InquiryService inquiryService;

    @PostMapping("/upload")
    public Map<String, Object> upload(@RequestParam("file") MultipartFile file,
                                      @RequestParam("upload_user") String user,
                                      @RequestParam(value = "department", required = false) String dept,
                                      @RequestParam(value = "engineer_name", required = false) String eng,
                                      @RequestParam(value = "batch_no", required = false) String batch) throws IOException {

        // 改进：增加 UUID 防止同名文件并发冲突
        String fileName = System.currentTimeMillis() + "_" + file.getOriginalFilename();
        File tempFile = new File(System.getProperty("java.io.tmpdir"), fileName);
        file.transferTo(tempFile);

        Map<String, String> info = new HashMap<>();
        info.put("fileName", file.getOriginalFilename());
        info.put("uploadUser", user);
        info.put("department", dept != null ? dept.trim() : "默认部门");
        info.put("engineerName", eng != null ? eng.trim() : "未知");
        info.put("batchNo", batch);

        return inquiryService.uploadAndParse(tempFile.getAbsolutePath(), info);
    }

    @GetMapping("/search")
    public Map<String, Object> search(
            @RequestParam(value = "material", required = false) String material,
            @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "minPrice", required = false) String minPrice,
            @RequestParam(value = "maxPrice", required = false) String maxPrice,
            @RequestParam(value = "spec", required = false) String spec,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "engineer", required = false) String engineer) {
        List<PriceRecord> results = inquiryService.search(material, city, minPrice, maxPrice, spec, startDate, endDate, engineer);
        return Map.of(
            "code", 200,
            "data", results,
            "count", results.size(),
            "message", "查询成功"
        );
    }

    @GetMapping("/options")
    public Map<String, Object> getOptions(@RequestParam("type") String type) {
        List<String> options = inquiryService.getOptions(type);
        return Map.of(
            "code", 200,
            "data", options,
            "count", options.size(),
            "message", "获取选项成功"
        );
    }

    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        Map<String, Object> stats = inquiryService.getStats();
        return Map.of(
            "code", 200,
            "data", stats,
            "message", "获取统计成功"
        );
    }

    /**
     * 获取未上传名单
     */
    @GetMapping("/missing-uploaders")
    public Map<String, Object> getMissingUploaders() {
        return inquiryService.getMissingUploaders();
    }

    /**
     * 添加应上传名单
     */
    @PostMapping("/required-uploader")
    public Map<String, Object> addRequiredUploader(
            @RequestParam("department") String department,
            @RequestParam("engineerName") String engineerName,
            @RequestParam(value = "remark", required = false) String remark) {
        return inquiryService.addRequiredUploader(department, engineerName, remark);
    }

    /**
     * 删除应上传名单
     */
    @DeleteMapping("/required-uploader/{id}")
    public Map<String, Object> removeRequiredUploader(@PathVariable("id") Integer id) {
        return inquiryService.removeRequiredUploader(id);
    }

    /**
     * 获取应上传名单列表
     */
    @GetMapping("/required-uploaders")
    public Map<String, Object> getRequiredUploaders() {
        return inquiryService.getRequiredUploaders();
    }


    @PostMapping("/chat")
    public Map<String, Object> chat(@RequestBody Map<String, String> body) {
        String msg = body.get("message");
        if (msg == null || msg.isBlank()) return Map.of("code", 400, "reply", "内容不能为空");
        return inquiryService.aiChat(msg);
    }
}