package com.example.inquiry;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.example.inquiry.mapper")
public class InquirySystemApplication {
    public static void main(String[] args) {
        SpringApplication.run(InquirySystemApplication.class, args);
    }
}
