package com.bareun.contract.document.service;

import com.bareun.contract.document.dto.request.AnalysisResultRequestDto;
import com.bareun.contract.document.dto.request.ContractReportRequestDto;
import com.bareun.contract.document.dto.request.FinalChecklistItemRequestDto;
import com.bareun.contract.document.mock.MockContractStorage;
import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PdfReportService {

    private final MockContractStorage storage;

    @Value("${file.storage.base-path}")
    private String basePath;

    // 폰트 경로 설정 
    @Value("${pdf.font.regular-path:classpath:fonts/NotoSansKR-Regular.ttf}")
    private String regularFontPath;

    @Value("${pdf.font.bold-path:classpath:fonts/NotoSansKR-Bold.ttf}")
    private String boldFontPath;

    
    public File generateReportPdf(java.util.UUID contractId) throws IOException {
        // 데이터 조회 및 출력 경로 설정
        ContractReportRequestDto report = storage.getReport(contractId)
                .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));

        Path contractDir = Path.of(basePath, contractId.toString());
        Files.createDirectories(contractDir);
        File outputFile = contractDir.resolve("report.pdf").toFile();

        try (PDDocument doc = new PDDocument()) {
            // 폰트 
            PDFont regularFont = loadFont(doc, regularFontPath, List.of("C:\\Windows\\Fonts\\malgun.ttf"));
            PDFont boldFont = loadFont(doc, boldFontPath, List.of("C:\\Windows\\Fonts\\malgunbd.ttf"));

            // PdfWriter를 통한 문서 작성 시작
            try (PdfWriter writer = new PdfWriter(doc, regularFont, boldFont)) {
                
                
                writer.writeHeading("📄 계약서 분석 결과 리포트", 22);
                writer.writeSpacer(20);
                
                String brandName = report.reportInfo() != null ? safe(report.reportInfo().brandName()) : "정보 없음";
                String analysisDate = report.reportInfo() != null ? safe(report.reportInfo().analysisDate()) : "-";
                
                writer.writeLabelValue("• ", "분석 대상 : ", brandName, 11);
                writer.writeLabelValue("• ", "파일명 : ", safe(report.fileName()), 11);
                writer.writeLabelValue("• ", "분석 일시 : ", analysisDate, 11);
                writer.writeSpacer(25);

               
                writer.writeHeading("⚠️ 유의 사항", 14);
                writer.writeSpacer(8);
                writer.writeParagraph(regularFont, 10, 0, 
                    "본 리포트는 AI 기술을 활용하여 추출한 결과이며, 법률적 자문이 아닙니다. " +
                    "실제 계약 시에는 반드시 전문 변호사나 가맹거래사의 도움을 받으시기 바랍니다.", false);
                writer.writeSpacer(15);
                writer.drawHr(); // 구분선

                // 상세 분석 결과
                writer.writeSpacer(20);
                writer.writeHeading("🔍 주요 조항 검토 결과", 16);
                writer.writeSpacer(15);

                List<AnalysisResultRequestDto> results = report.results() == null ? List.of() : report.results();
                for (AnalysisResultRequestDto r : results) {
                    writer.writeSpacer(10);
                    // 지표 헤더
                    String header = String.format("[%s] %s", safe(r.tagName()), safe(r.tag()));
                    writer.writeHeading(header, 12);
                    writer.writeSpacer(8);

                    // 본문
                    if (!safe(r.checkItem()).isBlank()) {
                        writer.writeTextWithColor("📄 해당 조항 본문", 10, boldFont);
                        writer.writeBlockQuote(safe(r.checkItem()), 9);
                        writer.writeSpacer(6);
                    }

                    // AI 분석
                    writer.writeTextWithColor("💡 AI 분석 의견", 10, boldFont);
                    writer.writeParagraph(regularFont, 10, 15, safe(r.aiAnalysis()), false);
                    writer.writeSpacer(6);

                    // 협상 스크립트
                    writer.writeTextWithColor("🗣️ 협상 가이드", 10, boldFont);
                    writer.writeBlockQuote(safe(r.negotiationScript()), 10);

                    writer.writeSpacer(15);
                    writer.drawHr(); 
                }

                // 체크리스트 
                writer.writeSpacer(20);
                writer.writeHeading("✅ 미팅 전 최종 체크리스트", 15);
                writer.writeSpacer(10);
                List<FinalChecklistItemRequestDto> checklist = report.finalChecklist() == null ? List.of() : report.finalChecklist();
                for (FinalChecklistItemRequestDto c : checklist) {
                    writer.writeCheckItem("□ ", safe(c.title()), safe(c.content()), 10);
                }

                writer.writeSpacer(35);
                writer.writeParagraph(boldFont, 11, 0, "바른계약은 점주님의 공정한 비즈니스를 응원합니다.", false);
            }
            doc.save(outputFile);
        }
        return outputFile;
    }

    // 폰트 및 기타

    private PDFont loadFont(PDDocument doc, String fontPath, List<String> fallbacks) throws IOException {
        PDFont font = tryLoadFont(doc, fontPath);
        if (font != null) return font;
        for (String fallback : fallbacks) {
            font = tryLoadFont(doc, fallback);
            if (font != null) return font;
        }
        throw new IOException("폰트를 찾을 수 없습니다: " + fontPath);
    }

    private PDFont tryLoadFont(PDDocument doc, String fontPath) throws IOException {
        if (fontPath == null || fontPath.isBlank()) return null;
        if (fontPath.startsWith("classpath:")) {
            String resPath = fontPath.substring(10).startsWith("/") ? fontPath.substring(10) : "/" + fontPath.substring(10);
            try (InputStream is = PdfReportService.class.getResourceAsStream(resPath)) {
                return (is == null) ? null : PDType0Font.load(doc, is, true);
            }
        }
        File file = new File(fontPath);
        return file.exists() ? PDType0Font.load(doc, file) : null;
    }

    private static String safe(String value) { return value == null ? "" : value; }

    /**
     * PDF 렌더링
     */
    private static class PdfWriter implements AutoCloseable {
        private static final float MARGIN_X = 55f;       // 좌우 여백 
        private static final float TOP_Y = 750f;         // 시작 높이
        private static final float BOTTOM_MARGIN = 65f;  // 하단 여백
        private static final float LINE_SPACING = 1.6f;  // 행간 

        private final PDDocument doc;
        private final PDFont regularFont;
        private final PDFont boldFont;
        private PDPage page;
        private PDPageContentStream cs;
        private float y;

        PdfWriter(PDDocument doc, PDFont regularFont, PDFont boldFont) throws IOException {
            this.doc = doc;
            this.regularFont = regularFont;
            this.boldFont = boldFont;
            newPage();
        }

        // 굵은 제목 
        void writeHeading(String text, float size) throws IOException {
            writeLine(boldFont, size, 0, text);
        }

        // 일반 문단 
        void writeParagraph(PDFont font, float size, float indent, String text, boolean isPointed) throws IOException {
            if (text == null || text.isBlank()) return;
            String sanitized = sanitizeText(font, isPointed ? "• " + text : text);
            List<String> lines = wrapText(font, size, sanitized, maxWidth(indent));
            for (String line : lines) {
                writeLine(font, size, indent, line);
            }
        }

        void writeLabelValue(String prefix, String label, String value, float size) throws IOException {
            ensureSpace(size * LINE_SPACING);
            cs.beginText();
            cs.newLineAtOffset(MARGIN_X, y);
            cs.setFont(regularFont, size);
            cs.showText(prefix);
            cs.setFont(boldFont, size);
            cs.showText(label);
            cs.setFont(regularFont, size);
            cs.showText(" " + value);
            cs.endText();
            y -= (size * LINE_SPACING);
        }

        void writeBlockQuote(String text, float size) throws IOException {
            float indent = 20f;
            List<String> lines = wrapText(regularFont, size, sanitizeText(regularFont, text), maxWidth(indent));
            for (String line : lines) {
                writeLine(regularFont, size, indent, line);
            }
        }

        void writeTextWithColor(String text, float size, PDFont font) throws IOException {
            writeLine(font, size, 10, text); // 10만큼 들여쓰기
        }

        // 체크리스트 항목
        void writeCheckItem(String prefix, String title, String content, float size) throws IOException {
            String fullText = title + (content.isBlank() ? "" : ": " + content);
            writeParagraph(regularFont, size, 15, prefix + fullText, false);
        }

        // 구분선
        void drawHr() throws IOException {
            ensureSpace(15);
            y -= 5;
            cs.setLineWidth(0.5f);
            cs.setStrokingColor(210/255f, 210/255f, 210/255f); // 연한 회색
            cs.moveTo(MARGIN_X, y);
            cs.lineTo(page.getMediaBox().getWidth() - MARGIN_X, y);
            cs.stroke();
            y -= 12;
        }

        void writeSpacer(float space) { y -= space; }

        private void writeLine(PDFont font, float size, float indent, String text) throws IOException {
            ensureSpace(size * LINE_SPACING);
            cs.beginText();
            cs.setFont(font, size);
            cs.newLineAtOffset(MARGIN_X + indent, y);
            cs.showText(sanitizeText(font, text));
            cs.endText();
            y -= (size * LINE_SPACING);
        }

        private void ensureSpace(float needed) throws IOException {
            if (y - needed < BOTTOM_MARGIN) newPage();
        }

        private void newPage() throws IOException {
            if (cs != null) cs.close();
            page = new PDPage();
            doc.addPage(page);
            cs = new PDPageContentStream(doc, page);
            y = TOP_Y;
        }

        private float maxWidth(float indent) {
            return page.getMediaBox().getWidth() - (MARGIN_X * 2) - indent;
        }

        @Override
        public void close() throws IOException { if (cs != null) cs.close(); }
    }

    // 텍스트 래핑 및 가공 로직

    private static String sanitizeText(PDFont font, String text) throws IOException {
        if (text == null) return "";
        // TODO : 이모지 인식 안되는 부분 확인
        String replaced = text.replace("⚠️", "[주의]").replace("💡", "[Tip]").replace("🗣️", "[협상]").replace("📄", "[본문]");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < replaced.length(); i++) {
            char c = replaced.charAt(i);
            try { font.encode(String.valueOf(c)); sb.append(c); } catch (Exception e) { sb.append(" "); }
        }
        return sb.toString();
    }

    private static List<String> wrapText(PDFont font, float size, String text, float maxWidth) throws IOException {
        List<String> lines = new ArrayList<>();
        String[] words = text.split(" ");
        StringBuilder currentLine = new StringBuilder();
        
        for (String word : words) {
            String testLine = currentLine.length() == 0 ? word : currentLine + " " + word;
            float width = font.getStringWidth(testLine) / 1000f * size;
            if (width <= maxWidth) {
                currentLine.append(currentLine.length() == 0 ? "" : " ").append(word);
            } else {
                lines.add(currentLine.toString());
                currentLine = new StringBuilder(word);
            }
        }
        if (currentLine.length() > 0) lines.add(currentLine.toString());
        return lines;
    }
}
