package com.example.inquiry.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ViewController {

    @GetMapping("/")
    public String index() {
        return "forward:/index.html";
    }

    @GetMapping("/search_page")
    public String searchPage() {
        return "forward:/search.html";
    }

    @GetMapping("/upload_page")
    public String uploadPage() {
        return "forward:/upload.html";
    }

    @GetMapping("/stats_page")
    public String statsPage() {
        return "forward:/stats.html";
    }

    @GetMapping("/admin")
    public String adminPage() {
        return "forward:/admin.html";
    }

    @GetMapping("/responsibility")
    public String responsibilityPage() {
        return "forward:/responsibility.html";
    }
}