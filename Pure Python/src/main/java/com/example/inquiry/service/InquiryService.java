package com.example.inquiry.service;

import com.example.inquiry.entity.PriceRecord;
import java.util.List;
import java.util.Map;

public interface InquiryService {
    /**
     * 解析并保存 Excel 数据
     */
    Map<String, Object> uploadAndParse(String filePath, Map<String, String> uploadInfo);

    /**
     * 多维检索
     */
    List<PriceRecord> search(String material, String city, String minPrice, String maxPrice, String spec, String startDate, String endDate, String engineer);

    /**
     * AI 对话与意图识别
     */
    Map<String, Object> aiChat(String message);

    /**
     * 下拉选项
     */
    List<String> getOptions(String type);

    /**
     * 统计台账
     */
    Map<String, Object> getStats();

    /**
     * 获取未上传名单
     */
    Map<String, Object> getMissingUploaders();

    /**
     * 添加应上传名单
     */
    Map<String, Object> addRequiredUploader(String department, String engineerName, String remark);

    /**
     * 删除应上传名单
     */
    Map<String, Object> removeRequiredUploader(Integer id);

    /**
     * 获取应上传名单列表
     */
    Map<String, Object> getRequiredUploaders();
}