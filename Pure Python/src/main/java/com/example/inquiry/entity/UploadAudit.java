package com.example.inquiry.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("upload_audit")
public class UploadAudit {
    @TableId(type = IdType.AUTO)
    private Integer auditId;
    private Integer fileId;
    private LocalDateTime uploadTime;
    private String uploadUser;
    private String department;
    private String engineerName;
    private String status;
    private String note;
}
