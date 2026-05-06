-- 创建应上传名单表
-- 用于责任台账功能

CREATE TABLE IF NOT EXISTS `required_uploader` (
  `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `department` VARCHAR(100) NOT NULL COMMENT '部门名称',
  `engineer_name` VARCHAR(100) NOT NULL COMMENT '工程师姓名',
  `enabled` TINYINT(1) DEFAULT 1 COMMENT '是否启用：1-启用，0-禁用',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dept_engineer` (`department`, `engineer_name`),
  KEY `idx_enabled` (`enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='应上传名单表';

-- 插入示例数据
INSERT INTO `required_uploader` (`department`, `engineer_name`, `remark`) VALUES
('设计部', '张三', '负责项目A的设计询价'),
('设计部', '李四', '负责项目B的设计询价'),
('采购部', '王五', '负责项目C的采购询价'),
('工程部', '赵六', '负责项目D的工程询价');

-- 查询应上传名单
SELECT * FROM `required_uploader` WHERE `enabled` = 1 ORDER BY `create_time` DESC;