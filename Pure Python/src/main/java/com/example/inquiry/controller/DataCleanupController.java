package com.example.inquiry.controller;

import com.example.inquiry.tools.DataCleanupTool;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 数据清洗管理控制器
 * 提供Web界面进行数据清洗操作
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class DataCleanupController {

    private final DataCleanupTool dataCleanupTool;

    /**
     * 执行数据清洗
     */
    @PostMapping("/cleanup")
    public Map<String, Object> executeCleanup() {
        return dataCleanupTool.manualCleanup();
    }

    /**
     * 获取重复记录统计信息
     */
    @GetMapping("/duplicate-stats")
    public Map<String, Object> getDuplicateStats() {
        try {
            Map<String, Object> stats = dataCleanupTool.getDuplicateStats();
            return Map.of(
                "code", 200,
                "data", stats,
                "message", "重复记录统计获取成功"
            );
        } catch (Exception e) {
            return Map.of(
                "code", 500,
                "message", "重复记录统计获取失败: " + e.getMessage()
            );
        }
    }
}