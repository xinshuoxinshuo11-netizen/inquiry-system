package com.example.inquiry.tools;

import org.apache.poi.xwpf.usermodel.*;

import java.io.FileInputStream;
import java.io.FileWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class DocxExtractor {
    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            System.out.println("用法: java DocxExtractor <docx绝对路径>");
            return;
        }
        String input = args[0];
        Path outDir = Paths.get("docs/requirements");
        Files.createDirectories(outDir);
        Path outFile = outDir.resolve("extracted.md");

        try (XWPFDocument doc = new XWPFDocument(new FileInputStream(input));
             FileWriter fw = new FileWriter(outFile.toFile())) {
            fw.write("# 项目需求文档抽取\n\n");
            // 段落
            List<XWPFParagraph> paragraphs = doc.getParagraphs();
            for (XWPFParagraph p : paragraphs) {
                String text = p.getText();
                if (text == null || text.trim().isEmpty()) continue;
                int level = p.getStyle() != null && p.getStyle().matches("\\d+") ? Integer.parseInt(p.getStyle()) : 0;
                if (level >= 1 && level <= 6) {
                    fw.write("\n" + "#".repeat(level) + " " + text.trim() + "\n");
                } else {
                    fw.write(text.trim() + "\n\n");
                }
            }
            // 表格
            for (XWPFTable table : doc.getTables()) {
                fw.write("\n\n");
                for (XWPFTableRow row : table.getRows()) {
                    List<XWPFTableCell> cells = row.getTableCells();
                    for (int i = 0; i < cells.size(); i++) {
                        String cellText = cells.get(i).getText().replace("\n", " ").trim();
                        fw.write("| " + (cellText.isEmpty() ? " " : cellText) + " ");
                    }
                    fw.write("|\n");
                }
                fw.write("\n");
            }
        }
        System.out.println("文档已抽取到: " + outFile.toAbsolutePath());
    }
}

