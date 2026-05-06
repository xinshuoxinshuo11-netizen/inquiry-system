package com.example.inquiry.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@TableName("price_record")
public class PriceRecord {
    @TableId(type = IdType.AUTO)
    private Integer recordId;
    private Integer fileId;
    private String projectName;
    private String materialNameRaw;
    private String materialNameStd;
    private String specificationRaw;
    private String unitRaw;
    private BigDecimal price;
    private String regionCity;
    private LocalDate quoteDate;
    private String department;
    private String engineerName;
}
