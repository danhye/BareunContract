package com.bareun.contract.document.service;

import com.bareun.contract.contracts.entity.AnalysisData;
import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.repository.AnalysisDataRepository;
import com.bareun.contract.contracts.repository.ContractRepository;
import com.bareun.contract.document.dto.request.AnalysisResultRequestDto;
import com.bareun.contract.document.dto.request.ContractReportRequestDto;
import com.bareun.contract.document.dto.request.FinalChecklistItemRequestDto;
import com.bareun.contract.document.dto.request.ReportInfoRequestDto;
import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PdfReportService {

    private final ContractRepository contractRepository;
    private final AnalysisDataRepository analysisDataRepository;
    private final ObjectMapper objectMapper;

    @Value("${file.storage.base-path}")
    private String basePath;

    // 폰트 경로 설정
    @Value("${pdf.font.regular-path:classpath:fonts/NotoSansKR-Regular.ttf}")
    private String regularFontPath;

    @Value("${pdf.font.bold-path:classpath:fonts/NotoSansKR-Bold.ttf}")
    private String boldFontPath;

    public File generateReportPdf(UUID contractId) throws IOException {

        // Contract 조회
        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));

        // status 기준: COMPLETED만 리포트 생성
        if (!"COMPLETED".equalsIgnoreCase(contract.getStatus())) {
            throw new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND);
        }

        // Contract.analysis_result(jsonb) 가져오기 (타입: String/Map/JsonNode 등)
        Object rawAnalysis = contract.getAnalysisResult();
        if (rawAnalysis == null) {
            throw new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND);
        }

        JsonNode root = toJsonNode(rawAnalysis);

        // results에서 cid(UUID)들 추출
        List<UUID> cids = extractCids(root);

        // cid들로 AnalysisData.content + updatedAt 조회 (한 번에 IN 조회)
        List<AnalysisData> rows = cids.isEmpty()
                ? List.of()
                : analysisDataRepository.findByContractAndChunkIdIn(contract, cids);

        Map<UUID, String> contentByCid = rows.stream()
                .filter(r -> r.getChunkId() != null)
                .collect(Collectors.toMap(
                        AnalysisData::getChunkId,
                        AnalysisData::getContent,
                        (a, b) -> a
                ));

        // reportInfo.analysisDate = AnalysisData.updatedAt
        String analysisDate = rows.stream()
                .map(AnalysisData::getUpdatedAt)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .map(dt -> dt.format(DateTimeFormatter.ISO_LOCAL_DATE))
                .orElse(null);

        // PDF 생성에 사용할 report DTO 구성 
        ContractReportRequestDto report = buildReportDto(contract, root, analysisDate);

        // 출력 경로
        Path contractDir = Path.of(basePath, contractId.toString());
        Files.createDirectories(contractDir);
        File outputFile = contractDir.resolve("report.pdf").toFile();

        try (PDDocument doc = new PDDocument()) {

            PDFont regularFont = loadFont(doc, regularFontPath, List.of("C:\\Windows\\Fonts\\malgun.ttf"));
            PDFont boldFont = loadFont(doc, boldFontPath, List.of("C:\\Windows\\Fonts\\malgunbd.ttf"));

            try (PdfWriter writer = new PdfWriter(doc, regularFont, boldFont)) {

                writer.writeHeading("📄 계약서 분석 결과 리포트", 22);
                writer.writeSpacer(20);

                String brandName = (report.reportInfo() != null) ? safe(report.reportInfo().brandName()) : "";
                String analysisDateStr = (report.reportInfo() != null) ? safe(report.reportInfo().analysisDate()) : "-";

                writer.writeLabelValue("• ", "분석 대상 : ", brandName.isBlank() ? "정보 없음" : brandName, 11);
                writer.writeLabelValue("• ", "파일명 : ", safe(report.fileName()), 11);
                writer.writeLabelValue("• ", "분석 일시 : ", analysisDateStr.isBlank() ? "-" : analysisDateStr, 11);
                writer.writeSpacer(25);

                writer.writeHeading("⚠️ 유의 사항", 14);
                writer.writeSpacer(8);
                writer.writeParagraph(
                        regularFont, 10, 0,
                        "본 리포트는 AI 기술을 활용하여 추출한 결과이며, 법률적 자문이 아닙니다. " +
                                "실제 계약 시에는 반드시 전문 변호사나 가맹거래사의 도움을 받으시기 바랍니다.",
                        false
                );
                writer.writeSpacer(15);
                writer.drawHr();

                writer.writeSpacer(20);
                writer.writeHeading("🔍 주요 조항 검토 결과", 16);
                writer.writeSpacer(15);

                // ✅ Request DTO에는 text가 없음. (aiAnalysis/negotiationScript/checkItem만 존재)
                // ✅ 원문(content)은 cid로 AnalysisData에서 찾아서 PDF에 출력한다.
                List<AnalysisResultRequestDto> results = report.results() == null ? List.of() : report.results();
                for (AnalysisResultRequestDto r : results) {
                    writer.writeSpacer(10);

                    String header = String.format("[%s] %s", safe(r.tagName()), safe(r.tag()));
                    writer.writeHeading(header, 12);
                    writer.writeSpacer(8);

                    // ✅ 원문 본문(content)
                    String clauseText = (r.cid() == null) ? "" : safe(contentByCid.get(r.cid()));
                    if (!clauseText.isBlank()) {
                        writer.writeTextWithColor("📄 해당 조항 본문", 10, boldFont);
                        writer.writeBlockQuote(clauseText, 9);
                        writer.writeSpacer(6);
                    }

                    // AI 분석
                    if (!safe(r.aiAnalysis()).isBlank()) {
                        writer.writeTextWithColor("💡 AI 분석 의견", 10, boldFont);
                        writer.writeParagraph(regularFont, 10, 15, safe(r.aiAnalysis()), false);
                        writer.writeSpacer(6);
                    }

                    // 협상 스크립트
                    if (!safe(r.negotiationScript()).isBlank()) {
                        writer.writeTextWithColor("🗣️ 협상 가이드", 10, boldFont);
                        writer.writeBlockQuote(safe(r.negotiationScript()), 10);
                        writer.writeSpacer(6);
                    }

                    // 체크 포인트
                    if (!safe(r.checkItem()).isBlank()) {
                        writer.writeTextWithColor("✅ 확인 포인트", 10, boldFont);
                        writer.writeBlockQuote(safe(r.checkItem()), 10);
                    }

                    writer.writeSpacer(15);
                    writer.drawHr();
                }

                writer.writeSpacer(20);
                writer.writeHeading("✅ 미팅 전 최종 체크리스트", 15);
                writer.writeSpacer(10);

                List<FinalChecklistItemRequestDto> checklist =
                        report.finalChecklist() == null ? List.of() : report.finalChecklist();

                for (FinalChecklistItemRequestDto c : checklist) {
                    writer.writeCheckItem("□ ", safe(c.title()), safe(c.content()), 10);
                }

                writer.writeSpacer(35);
                writer.writeParagraph(boldFont, 11, 0,
                        "바른계약은 점주님의 공정한 비즈니스를 응원합니다.", false);
            }

            doc.save(outputFile);
        }

        return outputFile;
    }

    private JsonNode toJsonNode(Object raw) {
        try {
            if (raw instanceof JsonNode node) return node;
            if (raw instanceof String s) return objectMapper.readTree(s);
            return objectMapper.valueToTree(raw);
        } catch (JsonProcessingException e) {
            return objectMapper.createObjectNode();
        }
    }

    private List<UUID> extractCids(JsonNode root) {
        JsonNode resultsNode = root.get("results");
        if (resultsNode == null || !resultsNode.isArray() || resultsNode.isEmpty()) return List.of();

        List<UUID> cids = new ArrayList<>();
        for (JsonNode n : resultsNode) {
            UUID cid = uuidOrNull(n.get("cid"));
            if (cid != null) cids.add(cid);
        }
        return cids;
    }

    private ContractReportRequestDto buildReportDto(
            Contract contract,
            JsonNode root,
            String analysisDate
    ) {
        ReportInfoRequestDto info = new ReportInfoRequestDto(null, analysisDate);

        // results
        List<AnalysisResultRequestDto> results = new ArrayList<>();
        JsonNode resultsNode = root.get("results");
        if (resultsNode != null && resultsNode.isArray()) {
            for (JsonNode n : resultsNode) {
                results.add(new AnalysisResultRequestDto(
                        uuidOrNull(n.get("cid")),
                        textOrNull(n.get("tag")),
                        textOrNull(n.get("tagName")),
                        textOrNull(n.get("aiAnalysis")),
                        textOrNull(n.get("negotiationScript")),
                        textOrNull(n.get("checkItem"))
                ));
            }
        }

        // finalChecklist
        List<FinalChecklistItemRequestDto> finalChecklist = new ArrayList<>();
        JsonNode fcNode = root.get("finalChecklist");
        if (fcNode != null) {
            if (fcNode.isArray()) {
                for (JsonNode n : fcNode) {
                    finalChecklist.add(new FinalChecklistItemRequestDto(
                            textOrNull(n.get("title")),
                            textOrNull(n.get("content"))
                    ));
                }
            } else if (fcNode.isObject()) {
                finalChecklist.add(new FinalChecklistItemRequestDto(
                        textOrNull(fcNode.get("title")),
                        textOrNull(fcNode.get("content"))
                ));
            }
        }

        return new ContractReportRequestDto(
                contract.getId(),
                contract.getName(),
                info,
                results,
                finalChecklist
        );
    }

    private String textOrNull(JsonNode n) {
        return (n == null || n.isNull()) ? null : n.asText();
    }

    private UUID uuidOrNull(JsonNode n) {
        if (n == null || n.isNull()) return null;
        try {
            return UUID.fromString(n.asText());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ---------------- 폰트 및 기타 ----------------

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

    // PDF 렌더링
    private static class PdfWriter implements AutoCloseable {
        private static final float MARGIN_X = 55f;
        private static final float TOP_Y = 750f;
        private static final float BOTTOM_MARGIN = 65f;
        private static final float LINE_SPACING = 1.6f;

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

        void writeHeading(String text, float size) throws IOException {
            writeLine(boldFont, size, 0, text);
        }

        void writeParagraph(PDFont font, float size, float indent, String text, boolean isPointed) throws IOException {
            if (text == null || text.isBlank()) return;
            String sanitized = sanitizeText(font, isPointed ? "• " + text : text);
            List<String> lines = wrapText(font, size, sanitized, maxWidth(indent));
            for (String line : lines) writeLine(font, size, indent, line);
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
            for (String line : lines) writeLine(regularFont, size, indent, line);
        }

        void writeTextWithColor(String text, float size, PDFont font) throws IOException {
            writeLine(font, size, 10, text);
        }

        void writeCheckItem(String prefix, String title, String content, float size) throws IOException {
            String fullText = title + (content.isBlank() ? "" : ": " + content);
            writeParagraph(regularFont, size, 15, prefix + fullText, false);
        }

        void drawHr() throws IOException {
            ensureSpace(15);
            y -= 5;
            cs.setLineWidth(0.5f);
            cs.setStrokingColor(210/255f, 210/255f, 210/255f);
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
        String replaced = text
                .replace("⚠️", "[주의]")
                .replace("💡", "[Tip]")
                .replace("🗣️", "[협상]")
                .replace("📄", "[본문]");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < replaced.length(); i++) {
            char c = replaced.charAt(i);
            try { font.encode(String.valueOf(c)); sb.append(c); }
            catch (Exception e) { sb.append(" "); }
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
