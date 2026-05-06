package com.example.inquiry.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 应上传名单实体类
 * 用于责任台账功能，记录应该上传的部门和工程师
 */
@Data
@TableName("required_uploader")
public class RequiredUploader {
    @TableId(type = IdType.AUTO)
    private Integer id;
    
    /**
     * 部门名称
     */
    private String department;
    
    /**
     * 工程师姓名
     */
    private String engineerName;
    
    /**
     * 是否启用
     */
    private Boolean enabled;
    
    /**
     * 备注
     */
    private String remark;
    
    /**
     * 创建时间
     */
    private LocalDateTime createTime;
    
    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}