package com.example.inquiry.service.impl;
import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.inquiry.entity.InquiryFile;
import com.example.inquiry.entity.PriceRecord;
import com.example.inquiry.entity.UploadAudit;
import com.example.inquiry.entity.MaterialStandard;
import com.example.inquiry.entity.RequiredUploader;
import com.example.inquiry.mapper.InquiryFileMapper;
import com.example.inquiry.mapper.PriceRecordMapper;
import com.example.inquiry.mapper.UploadAuditMapper;
import com.example.inquiry.mapper.MaterialStandardMapper;
import com.example.inquiry.mapper.RequiredUploaderMapper;
import com.example.inquiry.service.InquiryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
//import org.springframework.ai.ollama.OllamaChatClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Slf4j
@RequiredArgsConstructor
public class InquiryServiceImpl implements InquiryService {

    private final InquiryFileMapper fileMapper;
    private final PriceRecordMapper recordMapper;
    private final UploadAuditMapper auditMapper;
    private final MaterialStandardMapper standardMapper;
    private final RequiredUploaderMapper requiredUploaderMapper;
    //private final OllamaChatClient chatClient;
    //private final OllamaChatClient chatClient;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> uploadAndParse(String filePath, Map<String, String> uploadInfo) {
        InquiryFile file = new InquiryFile();
        file.setFileName(uploadInfo.get("fileName"));
        file.setUploadUser(uploadInfo.get("uploadUser"));
        file.setDepartment(uploadInfo.get("department"));
        file.setEngineerName(uploadInfo.get("engineerName"));
        file.setBatchNo(uploadInfo.get("batchNo"));
        file.setUploadTime(LocalDateTime.now());
        file.setParseStatus("PENDING");
        fileMapper.insert(file);

        final List<PriceRecord> records = new ArrayList<>();
        final List<MaterialStandard> standards = safeLoadStandards();
        final int fileId = file.getFileId();
        final String department = file.getDepartment();
        final String engineerName = file.getEngineerName();

        try {
            EasyExcel.read(filePath, new AnalysisEventListener<Map<Integer, String>>() {
                private boolean headFound = false;
                private Map<String, Integer> headMap = new HashMap<>();
                private final DateTimeFormatter ymdDash = DateTimeFormatter.ofPattern("yyyy-MM-dd");
                private final DateTimeFormatter ymdSlash = DateTimeFormatter.ofPattern("yyyy/MM/dd");

                @Override
                public void invoke(Map<Integer, String> data, AnalysisContext context) {
                    if (!headFound) {
                        Map<String, Integer> tempMap = new HashMap<>();
                        boolean hasInstruction = false;
                        for (Map.Entry<Integer, String> entry : data.entrySet()) {
                            String value = entry.getValue();
                            if (value == null) {
                                continue;
                            }
                            String v = value.trim();
                            if (v.contains("填写说明")) {
                                hasInstruction = true;
                            }
                            if (v.contains("材料名称")) tempMap.put("material", entry.getKey());
                            if (v.contains("规格")) tempMap.put("spec", entry.getKey());
                            if (v.contains("单位")) tempMap.put("unit", entry.getKey());
                            if (v.contains("单价")) tempMap.put("price", entry.getKey());
                            if (v.contains("地区") || v.contains("城市")) tempMap.put("region", entry.getKey());
                            if (v.contains("项目名称")) tempMap.put("project", entry.getKey());
                            if (v.contains("日期")) tempMap.put("date", entry.getKey());
                        }
                        if (!hasInstruction && tempMap.containsKey("material") && tempMap.containsKey("price")) {
                            headMap = tempMap;
                            headFound = true;
                        }
                        return;
                    }

                    PriceRecord record = new PriceRecord();
                    record.setFileId(fileId);
                    Integer materialIdx = headMap.get("material");
                    if (materialIdx == null) {
                        return;
                    }
                    String materialRaw = data.get(materialIdx);
                    if (materialRaw == null) {
                        return;
                    }
                    String material = materialRaw.trim();
                    if (material.isEmpty()) {
                        return;
                    }
                    if (material.matches("\\d+")) {
                        return;
                    }
                    if (material.equals("序号") || material.contains("填写说明") || material.contains("材料名称")) {
                        return;
                    }
                    record.setMaterialNameRaw(material);

                    Integer specIdx = headMap.get("spec");
                    if (specIdx != null) {
                        String spec = data.get(specIdx);
                        record.setSpecificationRaw(spec == null ? null : spec.trim());
                    }

                    Integer unitIdx = headMap.get("unit");
                    if (unitIdx != null) {
                        String unit = data.get(unitIdx);
                        record.setUnitRaw(unit == null ? null : unit.trim());
                    }

                    Integer priceIdx = headMap.get("price");
                    String priceStr = priceIdx == null ? null : data.get(priceIdx);
                    try {
                        if (priceStr == null) {
                            record.setPrice(BigDecimal.ZERO);
                        } else {
                            String normalized = priceStr.replaceAll("[^\\d.]", "");
                            record.setPrice(normalized.isEmpty() ? BigDecimal.ZERO : new BigDecimal(normalized));
                        }
                    } catch (Exception e) {
                        record.setPrice(BigDecimal.ZERO);
                    }

                    Integer regionIdx = headMap.get("region");
                    if (regionIdx != null) {
                        String region = data.get(regionIdx);
                        record.setRegionCity(region == null ? null : region.trim());
                    }

                    Integer projectIdx = headMap.get("project");
                    if (projectIdx != null) {
                        String project = data.get(projectIdx);
                        record.setProjectName(project == null ? null : project.trim());
                    }

                    Integer dateIdx = headMap.get("date");
                    String dateStr = dateIdx == null ? null : data.get(dateIdx);
                    try {
                        if (dateStr == null || dateStr.trim().isEmpty()) {
                            record.setQuoteDate(LocalDate.now());
                        } else {
                            String dt = dateStr.trim();
                            if (dt.contains("/")) {
                                record.setQuoteDate(LocalDate.parse(dt, ymdSlash));
                            } else {
                                record.setQuoteDate(LocalDate.parse(dt, ymdDash));
                            }
                        }
                    } catch (Exception e) {
                        record.setQuoteDate(LocalDate.now());
                    }

                    record.setDepartment(department);
                    record.setEngineerName(engineerName);

                    boolean meaningfulRow = (record.getPrice() != null && record.getPrice().compareTo(BigDecimal.ZERO) != 0)
                            || (record.getSpecificationRaw() != null && !record.getSpecificationRaw().isBlank())
                            || (record.getUnitRaw() != null && !record.getUnitRaw().isBlank())
                            || (record.getRegionCity() != null && !record.getRegionCity().isBlank())
                            || (record.getProjectName() != null && !record.getProjectName().isBlank());
                    if (!meaningfulRow) {
                        return;
                    }

                    if (!standards.isEmpty()) {
                        for (MaterialStandard std : standards) {
                            String aliases = std.getAliasKeywords();
                            if (aliases == null) continue;
                            for (String alias : aliases.split(",")) {
                                String a = alias.trim();
                                if (!a.isEmpty() && material.contains(a)) {
                                    record.setMaterialNameStd(std.getStandardName());
                                    break;
                                }
                            }
                            if (record.getMaterialNameStd() != null) break;
                        }
                    }

                    records.add(record);
                }

                @Override
                public void doAfterAllAnalysed(AnalysisContext context) {
                    log.info("Excel 解析完成，共 {} 条数据", records.size());
                }
            }).sheet().doRead();

            List<PriceRecord> cleanedRecords = deduplicateRecords(records);
            int duplicateCount = records.size() - cleanedRecords.size();

            for (PriceRecord r : cleanedRecords) {
                recordMapper.insert(r);
            }

            file.setParseStatus("SUCCESS");
            fileMapper.updateById(file);

            UploadAudit audit = new UploadAudit();
            audit.setFileId(file.getFileId());
            audit.setUploadUser(file.getUploadUser());
            audit.setDepartment(file.getDepartment());
            audit.setEngineerName(file.getEngineerName());
            audit.setUploadTime(LocalDateTime.now());
            audit.setStatus("SUCCESS");
            audit.setNote("成功解析 " + records.size() + " 条数据，自动清洗 " + duplicateCount + " 条重复记录");
            auditMapper.insert(audit);

            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("count", cleanedRecords.size());
            result.put("originalCount", records.size());
            result.put("duplicateCount", duplicateCount);
            return result;
        } catch (Exception e) {
            file.setParseStatus("FAILED");
            fileMapper.updateById(file);

            UploadAudit audit = new UploadAudit();
            audit.setFileId(file.getFileId());
            audit.setUploadUser(file.getUploadUser());
            audit.setDepartment(file.getDepartment());
            audit.setEngineerName(file.getEngineerName());
            audit.setUploadTime(LocalDateTime.now());
            audit.setStatus("FAILED");
            audit.setNote(safeErrorMessage(e));
            auditMapper.insert(audit);

            Map<String, Object> result = new HashMap<>();
            result.put("code", 500);
            result.put("msg", "解析失败：" + safeErrorMessage(e));
            return result;
        }
    }

    private List<PriceRecord> deduplicateRecords(List<PriceRecord> records) {
        if (records == null || records.isEmpty()) {
            return records;
        }

        List<PriceRecord> cleanedRecords = new ArrayList<>();
        int duplicateCount = 0;

        for (PriceRecord record : records) {
            if (!isDuplicateRecord(record)) {
                cleanedRecords.add(record);
            } else {
                duplicateCount++;
                log.info("检测到重复记录，已跳过：{} / {} / {} / {} / {}",
                        record.getMaterialNameRaw(),
                        record.getSpecificationRaw(),
                        record.getRegionCity(),
                        record.getPrice(),
                        record.getQuoteDate());
            }
        }

        if (duplicateCount > 0) {
            log.info("数据清洗完成：原始记录 {} 条，清洗后 {} 条，去除重复 {} 条",
                    records.size(), cleanedRecords.size(), duplicateCount);
        }

        return cleanedRecords;
    }

    private boolean isDuplicateRecord(PriceRecord record) {
        LambdaQueryWrapper<PriceRecord> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(PriceRecord::getMaterialNameRaw, record.getMaterialNameRaw())
                .eq(PriceRecord::getSpecificationRaw, record.getSpecificationRaw())
                .eq(PriceRecord::getRegionCity, record.getRegionCity())
                .eq(PriceRecord::getPrice, record.getPrice());

        LocalDate oneYearAgo = LocalDate.now().minusYears(1);
        LocalDate today = LocalDate.now();

        if (record.getQuoteDate() != null) {
            wrapper.ge(PriceRecord::getQuoteDate, oneYearAgo)
                    .le(PriceRecord::getQuoteDate, today);
        } else {
            wrapper.ge(PriceRecord::getQuoteDate, oneYearAgo)
                    .le(PriceRecord::getQuoteDate, today);
        }

        if (record.getProjectName() != null && !record.getProjectName().isBlank()) {
            wrapper.eq(PriceRecord::getProjectName, record.getProjectName());
        }

        if (record.getUnitRaw() != null && !record.getUnitRaw().isBlank()) {
            wrapper.eq(PriceRecord::getUnitRaw, record.getUnitRaw());
        }

        if (record.getMaterialNameStd() != null && !record.getMaterialNameStd().isBlank()) {
            wrapper.eq(PriceRecord::getMaterialNameStd, record.getMaterialNameStd());
        }

        return recordMapper.selectCount(wrapper) > 0;
    }

    @Override
    public List<PriceRecord> search(String material, String city, String minPrice, String maxPrice, String spec, String startDate, String endDate, String engineer) {
        LambdaQueryWrapper<PriceRecord> query = new LambdaQueryWrapper<>();
        query.isNotNull(PriceRecord::getMaterialNameRaw)
                .ne(PriceRecord::getMaterialNameRaw, "序号")
                .notLike(PriceRecord::getMaterialNameRaw, "填写说明")
                .apply("material_name_raw not regexp '^[0-9]+$'");

        if (material != null && !material.trim().isEmpty()) {
            query.and(wrapper -> wrapper.like(PriceRecord::getMaterialNameRaw, material.trim())
                    .or()
                    .like(PriceRecord::getMaterialNameStd, material.trim()));
        }

        if (city != null && !city.trim().isEmpty()) {
            query.like(PriceRecord::getRegionCity, city.trim());
        }

        if (minPrice != null && !minPrice.trim().isEmpty()) {
            try {
                query.ge(PriceRecord::getPrice, new BigDecimal(minPrice.trim()));
            } catch (NumberFormatException e) {
                log.warn("无效的最小价格: {}", minPrice);
            }
        }

        if (maxPrice != null && !maxPrice.trim().isEmpty()) {
            try {
                query.le(PriceRecord::getPrice, new BigDecimal(maxPrice.trim()));
            } catch (NumberFormatException e) {
                log.warn("无效的最大价格: {}", maxPrice);
            }
        }

        if (spec != null && !spec.trim().isEmpty()) {
            query.like(PriceRecord::getSpecificationRaw, spec.trim());
        }

        if (engineer != null && !engineer.trim().isEmpty()) {
            query.like(PriceRecord::getEngineerName, engineer.trim());
        }

        LocalDate sd = parseDate(startDate);
        LocalDate ed = parseDate(endDate);

        if (sd == null && ed == null) {
            sd = LocalDate.now().minusYears(1);
            ed = LocalDate.now();
        } else if (sd == null) {
            sd = ed.minusYears(1);
        } else if (ed == null) {
            ed = sd.plusYears(1);
        }

        if (sd != null) query.ge(PriceRecord::getQuoteDate, sd);
        if (ed != null) query.le(PriceRecord::getQuoteDate, ed);
        query.orderByDesc(PriceRecord::getQuoteDate);
        return recordMapper.selectList(query);
    }

    @Override
    public List<String> getOptions(String type) {
        if (type == null) return List.of();
        String t = type.trim().toLowerCase();
        switch (t) {
            case "material":
                return getMaterialOptions();
            case "region":
                return getDistinctStringOptions("region_city", 500);
            case "engineer":
                return getDistinctStringOptions("engineer_name", 500);
            case "spec":
                return getDistinctStringOptions("specification_raw", 500);
            default:
                return List.of();
        }
    }

    @Override
    public Map<String, Object> getStats() {
        Map<String, Object> data = new HashMap<>();
        data.put("deptStats", groupCountBy("department", "department"));
        data.put("engStats", groupCountBy("engineer_name", "engineer_name"));
        data.put("userStats", groupCountBy("upload_user", "upload_user"));
        return data;
    }

    private LocalDate parseDate(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        try {
            if (t.contains("/")) return LocalDate.parse(t, DateTimeFormatter.ofPattern("yyyy/MM/dd"));
            return LocalDate.parse(t, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private List<Map<String, Object>> groupCountBy(String groupColumn, String alias) {
        if (groupColumn == null || groupColumn.isBlank()) return new ArrayList<>();
        String a = (alias == null || alias.isBlank()) ? groupColumn : alias;
        return fileMapper.selectMaps(new QueryWrapper<InquiryFile>()
                .select(groupColumn + " as " + a, "count(1) as count")
                .groupBy(groupColumn)
                .orderByDesc("count"));
    }

    @Override
    public Map<String, Object> aiChat(String message) {
        Map<String, Object> result = new HashMap<>();
        result.put("code", 200);
        result.put("message", "AI对话功能暂未实现");
        return result;
    }

    @Override
    public Map<String, Object> getMissingUploaders() {
        Map<String, Object> result = new HashMap<>();

        try {
            List<RequiredUploader> requiredUploaders = requiredUploaderMapper.selectList(
                    new LambdaQueryWrapper<RequiredUploader>()
                            .orderByDesc(RequiredUploader::getCreateTime)
            );

            List<Map<String, Object>> missingUploaders = new ArrayList<>();
            int totalRequired = requiredUploaders.size();
            int totalMissing = 0;

            for (RequiredUploader required : requiredUploaders) {
                LambdaQueryWrapper<PriceRecord> wrapper = new LambdaQueryWrapper<>();
                wrapper.eq(PriceRecord::getDepartment, required.getDepartment())
                        .eq(PriceRecord::getEngineerName, required.getEngineerName())
                        .ge(PriceRecord::getQuoteDate, LocalDate.now().minusDays(30));

                Long count = recordMapper.selectCount(wrapper);

                if (count == 0) {
                    Map<String, Object> missing = new HashMap<>();
                    missing.put("id", required.getId());
                    missing.put("department", required.getDepartment());
                    missing.put("engineerName", required.getEngineerName());
                    missing.put("remark", required.getRemark());
                    missing.put("createTime", required.getCreateTime());
                    missingUploaders.add(missing);
                    totalMissing++;
                }
            }

            result.put("code", 200);
            result.put("missingUploaders", missingUploaders);
            result.put("totalMissing", totalMissing);
            result.put("totalRequired", totalRequired);
            result.put("message", "获取未上传名单成功");

        } catch (Exception e) {
            log.error("获取未上传名单失败: {}", e.getMessage(), e);
            result.put("code", 500);
            result.put("message", "获取未上传名单失败: " + e.getMessage());
        }

        return result;
    }

    @Override
    public Map<String, Object> addRequiredUploader(String department, String engineerName, String remark) {
        Map<String, Object> result = new HashMap<>();

        try {
            RequiredUploader requiredUploader = new RequiredUploader();
            requiredUploader.setDepartment(department);
            requiredUploader.setEngineerName(engineerName);
            requiredUploader.setRemark(remark);
            requiredUploader.setCreateTime(LocalDateTime.now());

            requiredUploaderMapper.insert(requiredUploader);

            result.put("code", 200);
            result.put("message", "添加应上传名单成功");
            result.put("id", requiredUploader.getId());

        } catch (Exception e) {
            log.error("添加应上传名单失败: {}", e.getMessage(), e);
            result.put("code", 500);
            result.put("message", "添加应上传名单失败: " + e.getMessage());
        }

        return result;
    }

    @Override
    public Map<String, Object> removeRequiredUploader(Integer id) {
        Map<String, Object> result = new HashMap<>();

        try {
            int deleted = requiredUploaderMapper.deleteById(id);

            if (deleted > 0) {
                result.put("code", 200);
                result.put("message", "删除应上传名单成功");
            } else {
                result.put("code", 404);
                result.put("message", "未找到指定的应上传名单");
            }

        } catch (Exception e) {
            log.error("删除应上传名单失败: {}", e.getMessage(), e);
            result.put("code", 500);
            result.put("message", "删除应上传名单失败: " + e.getMessage());
        }

        return result;
    }

    @Override
    public Map<String, Object> getRequiredUploaders() {
        Map<String, Object> result = new HashMap<>();

        try {
            List<RequiredUploader> requiredUploaders = requiredUploaderMapper.selectList(
                    new LambdaQueryWrapper<RequiredUploader>()
                            .orderByDesc(RequiredUploader::getCreateTime)
            );

            result.put("code", 200);
            result.put("requiredUploaders", requiredUploaders);
            result.put("total", requiredUploaders.size());
            result.put("message", "获取应上传名单成功");

        } catch (Exception e) {
            log.error("获取应上传名单失败: {}", e.getMessage(), e);
            result.put("code", 500);
            result.put("message", "获取应上传名单失败: " + e.getMessage());
        }

        return result;
    }

    private List<MaterialStandard> safeLoadStandards() {
        try {
            return standardMapper.selectList(null);
        } catch (Exception e) {
            log.warn("加载材料标准化数据失败: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    private String safeErrorMessage(Exception e) {
        if (e == null) return "未知错误";
        String msg = e.getMessage();
        if (msg == null) return e.getClass().getSimpleName();
        if (msg.length() > 500) return msg.substring(0, 500) + "...";
        return msg;
    }

    private List<String> getMaterialOptions() {
        Set<String> materials = new LinkedHashSet<>();
        List<PriceRecord> records = recordMapper.selectList(
                new LambdaQueryWrapper<PriceRecord>()
                        .isNotNull(PriceRecord::getMaterialNameRaw)
                        .ne(PriceRecord::getMaterialNameRaw, "序号")
                        .notLike(PriceRecord::getMaterialNameRaw, "填写说明")
                        .apply("material_name_raw not regexp '^[0-9]+$'")
                        .select(PriceRecord::getMaterialNameRaw)
                        .last("LIMIT 500")
        );
        for (PriceRecord r : records) {
            if (r.getMaterialNameRaw() != null) {
                materials.add(r.getMaterialNameRaw().trim());
            }
        }
        return new ArrayList<>(materials);
    }

    private List<String> getDistinctStringOptions(String column, int limit) {
        Set<String> options = new LinkedHashSet<>();
        List<Map<String, Object>> maps = recordMapper.selectMaps(
                new QueryWrapper<PriceRecord>()
                        .select("DISTINCT " + column)
                        .isNotNull(column)
                        .ne(column, "")
                        .last("LIMIT " + limit)
        );
        for (Map<String, Object> map : maps) {
            Object value = map.get(column);
            if (value != null) {
                options.add(value.toString().trim());
            }
        }
        return new ArrayList<>(options);
    }
}