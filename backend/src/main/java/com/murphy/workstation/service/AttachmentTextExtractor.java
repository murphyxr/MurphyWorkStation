package com.murphy.workstation.service;

import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * 补充材料文本解析（FR-LIFE-017 / NFR-SEC-003）。
 *
 * <p>支持 PDF / DOC / DOCX / TXT / MD，全部在内存中解析：不落盘、不落库、不写日志；
 * 文件名与原文只在本次请求内使用，合并后截断为 ≤4000 字的「补充材料节选」。</p>
 *
 * <p><b>PDF</b>：整份 PDF（包括有文本层的）先交给 Qwen PDF 理解模型解析（{@link QwenPdfExtractor}，
 * 支持扫描件）；只有 Qwen 不可用 / 全部模型失败 / 提取为空时，才回退本地 PDFBox 文本层提取。
 * 回退后仍为空（例如扫描件无文本层）则按 ATTACHMENT_INVALID 处理。
 * 其他格式维持本地解析。</p>
 */
@Service
public class AttachmentTextExtractor {

    private static final Logger log = LoggerFactory.getLogger(AttachmentTextExtractor.class);

    public static final int MAX_FILES = 3;
    public static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    public static final int MAX_EVIDENCE_CHARS = 4000;

    private static final String TRUNCATE_MARK = "…（内容已截断）";
    private static final Charset GB18030 = Charset.forName("GB18030");

    private final QwenPdfExtractor qwenPdfExtractor;
    /** 单次请求内所有 PDF 走 Qwen 模型解析的总预算（毫秒） */
    private final long pdfModelBudgetMillis;

    public AttachmentTextExtractor(
            QwenPdfExtractor qwenPdfExtractor,
            @Value("${app.attachment.pdf.total-budget-seconds:120}") long pdfModelBudgetSeconds) {
        this.qwenPdfExtractor = qwenPdfExtractor;
        this.pdfModelBudgetMillis = Math.max(30L, pdfModelBudgetSeconds) * 1000L;
    }

    /**
     * 解析本次请求上传的全部补充材料。
     *
     * @param files 上传文件（可为 null / 空）
     * @return 合并后的文本节选（≤4000 字）；没有文件时返回 null
     * @throws BizException 400 ATTACHMENT_INVALID：格式不支持、超限、无法解析
     */
    public String extractCombined(MultipartFile[] files) {
        if (files == null || files.length == 0) {
            return null;
        }
        if (files.length > MAX_FILES) {
            throw attachmentError("最多上传 3 个文件");
        }
        StringBuilder combined = new StringBuilder();
        // PDF 模型解析总预算：从本次请求开始计时，所有 PDF 的模型尝试共享，超时后回退 PDFBox
        long pdfModelDeadline = System.currentTimeMillis() + pdfModelBudgetMillis;
        for (MultipartFile file : files) {
            if (file == null) {
                continue;
            }
            if (file.isEmpty() || file.getSize() == 0) {
                throw attachmentError("无法解析该文件");
            }
            if (file.getSize() > MAX_FILE_BYTES) {
                throw attachmentError("单个文件不能超过 5MB");
            }
            String extension = extensionOf(file.getOriginalFilename());
            if (!isAllowed(extension)) {
                throw attachmentError("仅支持 PDF、DOC、DOCX、TXT、MD 文件");
            }
            byte[] bytes;
            try {
                bytes = file.getBytes();
            } catch (IOException e) {
                throw attachmentError("无法解析该文件");
            }
            String text;
            try {
                text = extractText(extension, bytes, file.getOriginalFilename(), pdfModelDeadline);
            } catch (Exception e) {
                // 不记录文件名与内容，只记录异常类型
                log.warn("补充材料解析失败: type={}", e.getClass().getSimpleName());
                throw attachmentError("无法解析该文件");
            }
            text = normalize(text);
            if (text.isEmpty()) {
                // 扫描版 PDF 无文本层等
                throw attachmentError("无法解析该文件");
            }
            if (combined.length() > 0) {
                combined.append("\n\n");
            }
            combined.append(text);
        }
        if (combined.length() == 0) {
            return null;
        }
        return truncate(combined.toString(), MAX_EVIDENCE_CHARS);
    }

    private static boolean isAllowed(String extension) {
        return "pdf".equals(extension) || "doc".equals(extension) || "docx".equals(extension)
                || "txt".equals(extension) || "md".equals(extension);
    }

    private static String extensionOf(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).trim().toLowerCase(Locale.ROOT);
    }

    private String extractText(String extension, byte[] bytes, String fileName,
                               long pdfModelDeadline) throws IOException {
        if ("txt".equals(extension) || "md".equals(extension)) {
            return decodeText(bytes);
        }
        if ("pdf".equals(extension)) {
            return extractPdfWithModelFallback(bytes, fileName, pdfModelDeadline);
        }
        if ("docx".equals(extension)) {
            return extractDocx(bytes);
        }
        return extractDoc(bytes);
    }

    /**
     * PDF：所有 PDF（含带文本层）都先整份交给 Qwen PDF 理解模型；仅当 Qwen 不可用 /
     * 全部模型失败 / 提取结果为空时，才回退本地 PDFBox 文本层（扫描件无文本层时结果为空，
     * 由上层转为 ATTACHMENT_INVALID）。
     */
    private String extractPdfWithModelFallback(byte[] bytes, String fileName, long pdfModelDeadline)
            throws IOException {
        String modelText = null;
        try {
            modelText = qwenPdfExtractor == null ? null
                    : qwenPdfExtractor.extract(bytes, fileName, pdfModelDeadline);
        } catch (Exception e) {
            // Qwen 解析异常 → 回退本地文本提取；只记录异常类型，不记录文件名/内容/Key
            log.warn("Qwen PDF 解析异常，回退本地文本提取: type={}", e.getClass().getSimpleName());
        }
        if (modelText != null && !modelText.trim().isEmpty()) {
            return modelText;
        }
        // 回退：PDFBox 文本层；无文本层的扫描件会得到空字符串（上层抛 ATTACHMENT_INVALID）
        log.debug("PDF 模型解析不可用或无结果，回退 PDFBox 文本层提取");
        return extractPdf(bytes);
    }

    private static String extractPdf(byte[] bytes) throws IOException {
        try (PDDocument document = PDDocument.load(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(document);
        }
    }

    private static String extractDocx(byte[] bytes) throws IOException {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            XWPFWordExtractor extractor = new XWPFWordExtractor(document);
            return extractor.getText();
        }
    }

    private static String extractDoc(byte[] bytes) throws IOException {
        try (HWPFDocument document = new HWPFDocument(new ByteArrayInputStream(bytes))) {
            WordExtractor extractor = new WordExtractor(document);
            return extractor.getText();
        }
    }

    private static String decodeText(byte[] bytes) {
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB
                && (bytes[2] & 0xFF) == 0xBF) {
            return new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        }
        if (bytes.length >= 2 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xFE) {
            return new String(bytes, 2, bytes.length - 2, StandardCharsets.UTF_16LE);
        }
        if (bytes.length >= 2 && (bytes[0] & 0xFF) == 0xFE && (bytes[1] & 0xFF) == 0xFF) {
            return new String(bytes, 2, bytes.length - 2, StandardCharsets.UTF_16BE);
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            // 老式 Windows 文本一般是 GBK/GB18030
            return new String(bytes, GB18030);
        }
    }

    private static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.replace("\r\n", "\n").replace('\r', '\n').replace('\t', ' ');
        StringBuilder sb = new StringBuilder(text.length());
        int newlines = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n') {
                newlines++;
                if (newlines <= 2) {
                    sb.append('\n');
                }
                continue;
            }
            newlines = 0;
            if (c < 0x20 && c != '\n') {
                continue;
            }
            sb.append(c);
        }
        String[] lines = sb.toString().split("\n", -1);
        StringBuilder out = new StringBuilder();
        for (String line : lines) {
            String trimmed = line.replaceAll("[ \\u3000]+$", "");
            if (trimmed.trim().isEmpty()) {
                if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
                    out.append('\n');
                }
                continue;
            }
            out.append(trimmed).append('\n');
        }
        return out.toString().trim();
    }

    /** 截断到 ≤max 字并标注；不会超过 max。 */
    public static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        if (text.length() <= max) {
            return text;
        }
        int keep = max - TRUNCATE_MARK.length();
        if (keep <= 0) {
            return text.substring(0, max);
        }
        return text.substring(0, keep) + TRUNCATE_MARK;
    }

    private static BizException attachmentError(String message) {
        return new BizException(400, message, ErrorCode.ATTACHMENT_INVALID);
    }
}
