package com.example.inquiry.tools;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.inquiry.entity.PriceRecord;
import com.example.inquiry.mapper.PriceRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 数据清洗工具 - 用于清理数据库中的重复数据
 * 使用方式：在启动参数中添加 --cleanup=true 来执行数据清洗
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class DataCleanupTool implements CommandLineRunner {

    private final PriceRecordMapper priceRecordMapper;

    @Override
    public void run(String... args) throws Exception {
        // 检查是否启用数据清洗
        boolean enableCleanup = Arrays.stream(args)
                .anyMatch(arg -> arg.equals("--cleanup=true"));
        
        if (!enableCleanup) {
            log.info("数据清洗未启用，如需清洗请添加启动参数: --cleanup=true");
            return;
        }

        log.info("开始执行数据清洗...");
        
        try {
            int cleanedCount = cleanupDuplicateRecords();
            log.info("数据清洗完成，共清理 {} 条重复记录", cleanedCount);
        } catch (Exception e) {
            log.error("数据清洗失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 清理重复记录的核心方法
     * 重复判断标准：材料名称+规格+地区+价格+报价日期 完全相同
     */
    public int cleanupDuplicateRecords() {
        log.info("开始查找重复记录...");
        
        // 1. 获取所有记录
        List<PriceRecord> allRecords = priceRecordMapper.selectList(null);
        log.info("数据库中共有 {} 条记录", allRecords.size());
        
        if (allRecords.isEmpty()) {
            return 0;
        }

        // 2. 按关键字段分组，找出重复记录
        Map<String, List<PriceRecord>> groupedRecords = allRecords.stream()
                .collect(Collectors.groupingBy(this::getRecordKey));

        // 3. 找出有重复的分组
        List<List<PriceRecord>> duplicateGroups = groupedRecords.values().stream()
                .filter(group -> group.size() > 1)
                .collect(Collectors.toList());

        log.info("发现 {} 组重复记录", duplicateGroups.size());

        // 4. 清理重复记录（保留最早的一条）
        int totalCleaned = 0;
        
        for (List<PriceRecord> group : duplicateGroups) {
            // 按记录ID排序，保留ID最小的记录（通常是最早创建的）
            group.sort(Comparator.comparing(PriceRecord::getRecordId));
            
            // 保留第一条，删除其余记录
            PriceRecord keepRecord = group.get(0);
            List<PriceRecord> deleteRecords = group.subList(1, group.size());
            
            // 删除重复记录
            for (PriceRecord deleteRecord : deleteRecords) {
                priceRecordMapper.deleteById(deleteRecord.getRecordId());
                totalCleaned++;
                
                log.debug("删除重复记录: ID={}, 材料={}, 规格={}, 地区={}, 价格={}, 日期={}",
                        deleteRecord.getRecordId(),
                        deleteRecord.getMaterialNameRaw(),
                        deleteRecord.getSpecificationRaw(),
                        deleteRecord.getRegionCity(),
                        deleteRecord.getPrice(),
                        deleteRecord.getQuoteDate());
            }
            
            log.info("分组清理完成: 保留记录ID={}, 删除 {} 条重复记录", 
                    keepRecord.getRecordId(), deleteRecords.size());
        }

        return totalCleaned;
    }


    /**
     * 获取重复记录统计信息
     */
    public Map<String, Object> getDuplicateStats() {
        Map<String, Object> stats = new HashMap<>();
        
        try {
            // 获取所有记录
            List<PriceRecord> allRecords = priceRecordMapper.selectList(null);
            int totalRecords = allRecords.size();
            
            // 按关键字段分组，统计重复记录
            Map<String, List<PriceRecord>> groupedRecords = allRecords.stream()
                    .collect(Collectors.groupingBy(this::getRecordKey));
            
            // 统计重复记录信息
            List<Map<String, Object>> duplicateGroups = groupedRecords.values().stream()
                    .filter(group -> group.size() > 1)
                    .map(group -> {
                        Map<String, Object> groupInfo = new HashMap<>();
                        group.sort(Comparator.comparing(PriceRecord::getRecordId));
                        PriceRecord firstRecord = group.get(0);
                        
                        groupInfo.put("duplicateCount", group.size());
                        groupInfo.put("keepRecordId", firstRecord.getRecordId());
                        groupInfo.put("materialName", firstRecord.getMaterialNameRaw());
                        groupInfo.put("specification", firstRecord.getSpecificationRaw());
                        groupInfo.put("region", firstRecord.getRegionCity());
                        groupInfo.put("price", firstRecord.getPrice());
                        groupInfo.put("quoteDate", firstRecord.getQuoteDate());
                        groupInfo.put("allRecordIds", group.stream()
                                .map(PriceRecord::getRecordId)
                                .collect(Collectors.toList()));
                        
                        return groupInfo;
                    })
                    .collect(Collectors.toList());
            
            int totalDuplicateGroups = duplicateGroups.size();
            int totalDuplicateRecords = duplicateGroups.stream()
                    .mapToInt(group -> (int) group.get("duplicateCount"))
                    .sum();
            
            stats.put("totalRecords", totalRecords);
            stats.put("totalDuplicateGroups", totalDuplicateGroups);
            stats.put("totalDuplicateRecords", totalDuplicateRecords);
            stats.put("duplicateGroups", duplicateGroups);
            
            log.info("重复记录统计完成: 总记录数={}, 重复组数={}, 重复记录数={}", 
                    totalRecords, totalDuplicateGroups, totalDuplicateRecords);
                    
        } catch (Exception e) {
            log.error("获取重复记录统计失败: {}", e.getMessage(), e);
            stats.put("error", e.getMessage());
        }
        
        return stats;
    }




    /**
     * 生成记录的唯一键
     * 用于判断两条记录是否重复
     */
    private String getRecordKey(PriceRecord record) {
        return String.format("%s|%s|%s|%s|%s|%s|%s",
                normalizeString(record.getMaterialNameRaw()),
                normalizeString(record.getSpecificationRaw()),
                normalizeString(record.getRegionCity()),
                normalizePrice(record.getPrice()),
                normalizeDate(record.getQuoteDate()),
                normalizeString(record.getProjectName()),
                normalizeString(record.getUnitRaw()));
    }

    /**
     * 字符串标准化处理
     */
    private String normalizeString(String str) {
        if (str == null || str.trim().isEmpty()) {
            return "";
        }
        // 去除空格，统一小写
        return str.trim().toLowerCase().replaceAll("\\s+", "");
    }

    /**
     * 价格标准化处理
     */
    private String normalizePrice(BigDecimal price) {
        if (price == null) {
            return "0";
        }
        // 保留2位小数
        return price.setScale(2, BigDecimal.ROUND_HALF_UP).toString();
    }

    /**
     * 日期标准化处理
     */
    private String normalizeDate(LocalDate date) {
        if (date == null) {
            return "";
        }
        return date.toString();
    }

    /**
     * 手动执行数据清洗（可用于定时任务或管理界面）
     */
    public Map<String, Object> manualCleanup() {
        Map<String, Object> result = new HashMap<>();
        
        try {
            log.info("开始手动执行数据清洗...");
            int cleanedCount = cleanupDuplicateRecords();
            log.info("手动数据清洗完成，共清理 {} 条重复记录", cleanedCount);
            
            result.put("code", 200);
            result.put("cleanedCount", cleanedCount);
            result.put("message", "数据清洗完成，共清理 " + cleanedCount + " 条重复记录");
        } catch (Exception e) {
            log.error("手动数据清洗失败: {}", e.getMessage(), e);
            result.put("code", 500);
            result.put("message", "数据清洗失败: " + e.getMessage());
        }
        
        return result;
    }


}