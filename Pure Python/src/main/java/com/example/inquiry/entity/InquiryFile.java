package com.example.inquiry.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("inquiry_file")
public class InquiryFile {
    @TableId(type = IdType.AUTO)
    private Integer fileId;
    private String fileName;
    private LocalDateTime uploadTime;
    private String uploadUser;
    private String department;
    private String engineerName;
    private String batchNo;
    private String parseStatus; // PENDING, SUCCESS, FAILED
}
