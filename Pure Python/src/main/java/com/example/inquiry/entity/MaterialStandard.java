package com.example.inquiry.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("material_standard")
public class MaterialStandard {
    @TableId(type = IdType.AUTO)
    private Integer id;
    private String standardName;
    private String category;
    private String aliasKeywords; // 逗号分隔
    private LocalDateTime updateTime;
}

