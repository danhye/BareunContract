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
import com.bareun.contract.progress.model.ProgressChannel;
import com.bareun.contract.progress.model.ProgressEvent;
import com.bareun.contract.progress.repository.ProgressStateRepository;
import com.bareun.contract.progress.service.ProgressPublisher;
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

import java.awt.Color;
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
    private final ProgressPublisher progressPublisher;
    private final ProgressStateRepository progressStateRepository;

    @Value("${file.storage.base-path}")
    private String basePath;

    @Value("${pdf.font.regular-path:classpath:fonts/NotoSansKR-Regular.ttf}")
    private String regularFontPath;

    @Value("${pdf.font.bold-path:classpath:fonts/NotoSansKR-Bold.ttf}")
    private String boldFontPath;

    public File generateReportPdf(UUID contractId) throws IOException {
        publishReportProgressStart(contractId);
        try {
        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));

        if (!"COMPLETED".equalsIgnoreCase(contract.getStatus())) {
            throw new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND);
        }

        JsonNode root = toJsonNode(contract.getAnalysisResult());
        List<UUID> cids = extractCids(root);

        // 계약서 분석 데이터(청크) 조회 (cid)
        List<AnalysisData> rows = cids.isEmpty() ? List.of()
                : analysisDataRepository.findByContractAndChunkIdIn(contract, cids);
        Map<UUID, String> contentByCid = rows.stream()
                .filter(r -> r.getChunkId() != null)
                .collect(Collectors.toMap(AnalysisData::getChunkId, AnalysisData::getContent, (a, b) -> a));

        // 분석 일자 결정 (updateAt 없으면 현재 날짜 사용)
        String analysisDate = rows.stream()
                .map(AnalysisData::getUpdatedAt).filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .map(dt -> dt.format(DateTimeFormatter.ofPattern("yyyy.MM.dd")))
                .orElse(DateTimeFormatter.ofPattern("yyyy.MM.dd").format(java.time.LocalDateTime.now()));

        ContractReportRequestDto report = buildReportDto(contract, root, analysisDate);

        Path contractDir = Path.of(basePath, contractId.toString());
        Files.createDirectories(contractDir);
        File outputFile = contractDir.resolve("report.pdf").toFile();

        try (PDDocument doc = new PDDocument()) {
            PDFont regFont = loadFont(doc, regularFontPath,
                    List.of("C:\\Windows\\Fonts\\malgun.ttf", "/usr/share/fonts/truetype/nanum/NanumGothic.ttf"));
            PDFont boldFont = loadFont(doc, boldFontPath,
                    List.of("C:\\Windows\\Fonts\\malgunbd.ttf", "/usr/share/fonts/truetype/nanum/NanumGothicBold.ttf"));

            try (PdfWriter writer = new PdfWriter(doc, regFont, boldFont)) {
                // 1. 문서 헤더 및 메인 타이틀 작성
                writer.writeHeaderLogo();
                writer.writeMainTitle("법률 검토 보고서", "Legal Review Report");

                // 2. [섹션 I] 검토 개요 (기본 정보 표) 작성
                writer.writeSectionHeader("I. 검토 개요");

                String brandName = (report.reportInfo() != null) ? safe(report.reportInfo().brandName()) : "-";
                String fileName = safe(report.fileName());

                // 표 데이터 구성 (검토 대상, 파일명, 일자, 문서번호)
                String[][] infoData = {
                        { "검토 대상", brandName.isEmpty() ? "-" : brandName },
                        { "파일 명", fileName },
                        { "검토 일자", analysisDate },
                        { "문서 번호", "REF-" + contractId.toString().substring(0, 8).toUpperCase() }
                };
                writer.writeTable(infoData);

                writer.writeSpacer(20);
                writer.writeParagraph(
                        "본 보고서는 귀하가 의뢰하신 가맹 계약서에 대하여 「가맹사업거래의 공정화에 관한 법률」 및 관련 법령, 표준계약서를 검토 기준으로 하여 인공지능(AI) 법률 엔진이 분석한 결과입니다.",
                        10f, 0, false);
                writer.writeSpacer(10);
                writer.writeParagraph("※ 본 문서는 법률적 참고 자료로 활용되어야 하며, 실제 분쟁 발생 시에는 반드시 법률 전문가의 확인을 거쳐야 합니다.", 9f, 0,
                        true);

                writer.writeSpacer(40);

                // 3. [섹션 II] 상세 검토 의견 (조항별 분석) 작성
                writer.writeSectionHeader("II. 상세 검토 의견");
                List<AnalysisResultRequestDto> results = report.results() == null ? List.of() : report.results();

                if (results.isEmpty()) {
                    writer.writeParagraph("검토된 특이 사항이 없습니다.", 10f, 0, false);
                } else {
                    int index = 1;
                    for (AnalysisResultRequestDto r : results) {
                        // 각 조항 분석 내용 출력 
                        writer.checkPageBreak(150); // 최소 공간 확보
                        writer.writeClauseHeader(index++, safe(r.tagName()), safe(r.tag()));

                        // [순서 1] 조항 원문 표시
                        String clauseText = (r.cid() == null) ? "" : safe(contentByCid.get(r.cid()));
                        if (!clauseText.isBlank()) {
                            writer.writeSubTitle("검토 대상 조항");
                            writer.writeOriginalClauseBox(clauseText);
                            writer.writeSpacer(20);
                        }

                        // [순서 2] AI 법률 검토 의견 표시
                        if (!safe(r.aiAnalysis()).isBlank()) {
                            writer.writeSubTitle("법률 검토 의견");
                            writer.writeAnalysisBox(safe(r.aiAnalysis()));
                            writer.writeSpacer(20);
                        }

                        // [순서 3] 대응 및 협상 가이드 표시
                        if (!safe(r.negotiationScript()).isBlank()) {
                            writer.writeSubTitle("대응 및 협상 가이드");
                            writer.writeGuideBox(safe(r.negotiationScript()));
                        }

                        writer.writeSpacer(40); // 항목 간 간격
                    }
                }

                // 4. [섹션 III] 최종 점검 체크리스트 작성
                writer.checkPageBreak(200);
                writer.writeSectionHeader("III. 최종 점검 체크리스트");
                writer.writeParagraph("계약 체결 전 반드시 확인해야 할 필수 항목입니다.", 10f, 0, false);
                writer.writeSpacer(15);

                List<FinalChecklistItemRequestDto> checklist = report.finalChecklist() == null ? List.of()
                        : report.finalChecklist();
                for (FinalChecklistItemRequestDto c : checklist) {
                    writer.writeChecklistItem(safe(c.title()), safe(c.content()));
                }

                // 5. 문서 맺음말 및 슬로건
                writer.writeSpacer(50);
                writer.writeDivider();
                writer.writeSpacer(30);
                writer.writeClosingSupportMessage("바른계약은 가맹점주님의 공정한 시작을 응원합니다.");

            }
            doc.save(outputFile);
        }
        markReportPartDone(contractId, "REPORT_PDF_DONE");
        return outputFile;
        } catch (IOException e) {
            publishReportProgress(contractId, "FAILED", "Report generation failed");
            throw e;
        } catch (RuntimeException e) {
            publishReportProgress(contractId, "FAILED", "Report generation failed");
            throw e;
        }
    }

    private void publishReportProgressStart(UUID contractId) {
        String last = progressStateRepository.getLastStatus(contractId, "REPORT_GENERATING");
        if ("DONE".equals(last) || "FAILED".equals(last)) {
            return;
        }
        if (!progressStateRepository.isChanged(contractId, "REPORT_GENERATING", "IN_PROGRESS")) {
            return;
        }
        progressStateRepository.setLastStatus(contractId, "REPORT_GENERATING", "IN_PROGRESS");
        ProgressEvent event = ProgressEvent.ok(contractId.toString(), "REPORT_GENERATING", "IN_PROGRESS");
        progressPublisher.publish(contractId, ProgressChannel.REPORT_GENERATION, event);
    }

    private void markReportPartDone(UUID contractId, String partKey) {
        progressStateRepository.setLastStatus(contractId, partKey, "DONE");
        String reportDone = progressStateRepository.getLastStatus(contractId, "REPORT_PDF_DONE");
        String highlightDone = progressStateRepository.getLastStatus(contractId, "HIGHLIGHT_PDF_DONE");
        if ("DONE".equals(reportDone) && "DONE".equals(highlightDone)) {
            publishReportProgress(contractId, "DONE", null);
        }
    }

    private void publishReportProgress(UUID contractId, String status, String errorMessage) {
        String last = progressStateRepository.getLastStatus(contractId, "REPORT_GENERATING");
        if ("DONE".equals(last) || "FAILED".equals(last)) {
            return;
        }
        if (!progressStateRepository.isChanged(contractId, "REPORT_GENERATING", status)) {
            return;
        }
        progressStateRepository.setLastStatus(contractId, "REPORT_GENERATING", status);
        ProgressEvent event = "FAILED".equals(status)
                ? ProgressEvent.fail(contractId.toString(), "REPORT_GENERATING", "REPORT_FAILED", errorMessage)
                : ProgressEvent.ok(contractId.toString(), "REPORT_GENERATING", status);
        progressPublisher.publish(contractId, ProgressChannel.REPORT_GENERATION, event);
    }

    public File getExistingReportPdf(UUID contractId) {
        Path contractDir = Path.of(basePath, contractId.toString());
        File f = contractDir.resolve("report.pdf").toFile();
        return f.exists() ? f : null;
    }

    // --- 데이터 바인딩 및 유틸리티 ---
    private JsonNode toJsonNode(Object raw) {
        try {
            if (raw instanceof JsonNode node)
                return node;
            if (raw instanceof String s)
                return objectMapper.readTree(s);
            return objectMapper.valueToTree(raw);
        } catch (Exception e) {
            return objectMapper.createObjectNode();
        }
    }

    private List<UUID> extractCids(JsonNode root) {
        JsonNode resultsNode = root.get("results");
        if (resultsNode == null || !resultsNode.isArray())
            return List.of();
        List<UUID> cids = new ArrayList<>();
        for (JsonNode n : resultsNode) {
            if (n.has("cid")) {
                try {
                    cids.add(UUID.fromString(n.get("cid").asText()));
                } catch (Exception ignored) {
                }
            }
        }
        return cids;
    }

    private ContractReportRequestDto buildReportDto(Contract contract, JsonNode root, String date) {
        ReportInfoRequestDto info = new ReportInfoRequestDto(null, date);
        List<AnalysisResultRequestDto> results = new ArrayList<>();
        JsonNode rNode = root.get("results");
        if (rNode != null && rNode.isArray())
            for (JsonNode n : rNode)
                results.add(new AnalysisResultRequestDto(uuidOrNull(n.get("cid")), textOrNull(n.get("tag")),
                        textOrNull(n.get("tagName")), textOrNull(n.get("aiAnalysis")),
                        textOrNull(n.get("negotiationScript")), textOrNull(n.get("checkItem"))));
        List<FinalChecklistItemRequestDto> fList = new ArrayList<>();
        JsonNode fNode = root.get("finalChecklist");
        if (fNode != null && fNode.isArray())
            for (JsonNode n : fNode)
                fList.add(new FinalChecklistItemRequestDto(textOrNull(n.get("title")), textOrNull(n.get("content"))));
        return new ContractReportRequestDto(contract.getId(), contract.getName(), info, results, fList);
    }

    private String textOrNull(JsonNode n) {
        return (n == null || n.isNull()) ? null : n.asText();
    }

    private UUID uuidOrNull(JsonNode n) {
        try {
            return (n == null || n.isNull()) ? null : UUID.fromString(n.asText());
        } catch (Exception e) {
            return null;
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private PDFont loadFont(PDDocument doc, String path, List<String> fallbacks) throws IOException {
        PDFont f = tryLoadFont(doc, path);
        if (f != null)
            return f;
        for (String fb : fallbacks) {
            f = tryLoadFont(doc, fb);
            if (f != null)
                return f;
        }
        return PDType0Font.load(doc, new File("C:\\Windows\\Fonts\\malgun.ttf"));
    }

    private PDFont tryLoadFont(PDDocument doc, String fontPath) throws IOException {
        if (fontPath == null || fontPath.isBlank())
            return null;
        if (fontPath.startsWith("classpath:")) {
            try (InputStream is = getClass().getResourceAsStream(
                    fontPath.substring(10).startsWith("/") ? fontPath.substring(10) : "/" + fontPath.substring(10))) {
                return is == null ? null : PDType0Font.load(doc, is);
            }
        }
        File f = new File(fontPath);
        return f.exists() ? PDType0Font.load(doc, f) : null;
    }

    // PDF 문서 생성
    private static class PdfWriter implements AutoCloseable {
        // 여백 설정 
        private static final float MARGIN_X = 50f;
        private static final float MARGIN_Y = 70f;
        // A4 용지 규격 상수
        private static final float PAGE_HEIGHT = 842f;
        private static final float PAGE_WIDTH = 595f;
        // 페이지 하단에서 새 페이지로 넘어갈 기준 위치 (여백 고려)
        private static final float BOTTOM_LIMIT = 80f;

        // --- Professional Color Palette (색상 상수) ---
        // 브랜드 아이덴티티를 위한 색상 팔레트 정의
        final Color COL_PRIMARY = new Color(30, 58, 138); // Deep Navy (주요 제목, 강조)
        final Color COL_SECONDARY = new Color(71, 85, 105); // Slate Gray (보조 텍스트)
        final Color COL_BORDER = new Color(203, 213, 225); // Light Border (경계선)
        final Color COL_TEXT_MAIN = new Color(15, 23, 42); // Almost Black (본문 텍스트)
        final Color COL_TEXT_MUTED = new Color(100, 116, 139);// Muted Text (푸터, 부가 정보)

        private final PDDocument doc;
        private final PDFont regFont;
        private final PDFont boldFont;

        private PDPage page;
        private PDPageContentStream cs;

        private float y;
        private int pageNum = 0;

        PdfWriter(PDDocument doc, PDFont regFont, PDFont boldFont) throws IOException {
            this.doc = doc;
            this.regFont = regFont;
            this.boldFont = boldFont;
            newPage();
        }

        // --- Header & Layout ---
        private void newPage() throws IOException {
            if (cs != null) {
                drawFooter(); 
                cs.close();
            }
            page = new PDPage();
            doc.addPage(page);
            cs = new PDPageContentStream(doc, page);
            y = PAGE_HEIGHT - MARGIN_Y;
            pageNum++;
            drawHeader();
        }

        private void drawHeader() throws IOException {
            // Top Line
            cs.setStrokingColor(COL_PRIMARY);
            cs.setLineWidth(2f);
            cs.moveTo(MARGIN_X, PAGE_HEIGHT - 35);
            cs.lineTo(PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 35);
            cs.stroke();

            // Logo Text
            cs.beginText();
            cs.setFont(boldFont, 10);
            cs.setNonStrokingColor(COL_PRIMARY);
            cs.newLineAtOffset(MARGIN_X, PAGE_HEIGHT - 28);
            cs.showText("BAREUN CONTRACT");
            cs.endText();

            // Confidential Mark
            cs.beginText();
            cs.setFont(regFont, 8);
            cs.setNonStrokingColor(COL_TEXT_MUTED);
            float width = regFont.getStringWidth("CONFIDENTIAL LEGAL REPORT") / 1000f * 8;
            cs.newLineAtOffset(PAGE_WIDTH - MARGIN_X - width, PAGE_HEIGHT - 28);
            cs.showText("CONFIDENTIAL LEGAL REPORT");
            cs.endText();

            y = PAGE_HEIGHT - MARGIN_Y - 20; 
        }

        private void drawFooter() throws IOException {
            cs.setStrokingColor(COL_BORDER);
            cs.setLineWidth(0.5f);
            cs.moveTo(MARGIN_X, 40);
            cs.lineTo(PAGE_WIDTH - MARGIN_X, 40);
            cs.stroke();

            String footerText = "Baren Contract";
            String pageText = "Page " + pageNum;

            cs.beginText();
            cs.setFont(regFont, 8);
            cs.setNonStrokingColor(COL_TEXT_MUTED);
            cs.newLineAtOffset(MARGIN_X, 25);
            cs.showText(footerText);
            cs.endText();

            cs.beginText();
            cs.setFont(boldFont, 8);
            float pWidth = boldFont.getStringWidth(pageText) / 1000f * 8;
            cs.newLineAtOffset(PAGE_WIDTH - MARGIN_X - pWidth, 25);
            cs.showText(pageText);
            cs.endText();
        }

        void checkPageBreak(float requiredSpace) throws IOException {
            if (y - requiredSpace < BOTTOM_LIMIT) {
                newPage();
            }
        }


        void writeHeaderLogo() throws IOException {
            // 헤더는 drawHeader()에서 이미 처리되었으므로 y값만 조정
            y -= 20;
        }

        
        // 문서의 메인 제목과 부제목을 중앙 정렬
        void writeMainTitle(String title, String subTitle) throws IOException {
            y -= 10;
            // Big Title
            writeTextCentered(boldFont, 24, y, title, COL_PRIMARY);
            y -= 30;
            // Subtitle
            writeTextCentered(regFont, 14, y, subTitle, COL_SECONDARY);
            y -= 40;

            // Decorative center line
            cs.setStrokingColor(COL_BORDER);
            cs.setLineWidth(0.5f);
            cs.moveTo(MARGIN_X + 50, y);
            cs.lineTo(PAGE_WIDTH - MARGIN_X - 50, y);
            cs.stroke();
            y -= 40;
        }

        /**
         * 섹션 헤더 (I. 검토 개요 등)를 출력
         */
        void writeSectionHeader(String title) throws IOException {
            checkPageBreak(50);
            y -= 10;
            writeText(boldFont, 16, MARGIN_X, y, title, COL_PRIMARY);
            y -= 5;
            // 파란색 부분 밑줄
            cs.setStrokingColor(COL_PRIMARY);
            cs.setLineWidth(1.5f);
            cs.moveTo(MARGIN_X, y);
            cs.lineTo(MARGIN_X + 300, y); 
            cs.stroke();
            y -= 25;
        }

        /**
         * 분석 결과 항목(조항)의 헤더를 출력
         * 우측에 카테고리 태그(Payment, Termination 등)를 알약 모양 박스로 표시
         */
        void writeClauseHeader(int index, String tagName, String tag) throws IOException {
            checkPageBreak(50);
            y -= 15;

            // 제목 출력: "1. 조항이름"
            String headerTitle = String.format("%d. %s", index, tagName);
            writeText(boldFont, 13, MARGIN_X, y, headerTitle, COL_TEXT_MAIN);

            // 우측 카테고리 태그 출력
            if (tag != null && !tag.isEmpty()) {
                // Convert tag to uppercase for cleaner look if English
                String displayTag = tag.toUpperCase();
                float tagTextWidth = boldFont.getStringWidth(displayTag) / 1000f * 9;
                float tagBoxWidth = tagTextWidth + 20;
                float bx = PAGE_WIDTH - MARGIN_X - tagBoxWidth;

                // 회색 배경 박스 그리기
                cs.setNonStrokingColor(new Color(241, 245, 249)); // Very light gray/blue
                cs.addRect(bx, y - 4, tagBoxWidth, 18);
                cs.fill();

                // 태그 텍스트 쓰기
                writeText(boldFont, 9, bx + 10, y, displayTag, COL_SECONDARY);
            }
            y -= 25;
        }

        /**
         * 소제목을 출력 (■)
         */
        void writeSubTitle(String title) throws IOException {
            checkPageBreak(30);
            writeText(boldFont, 11, MARGIN_X + 5, y, "■ " + title, COL_SECONDARY);
            y -= 20; // Increased spacing
        }

        /**
         * 2열 표 (정보 요약용)
         */
        void writeTable(String[][] data) throws IOException {
            float rowHeight = 25f;
            float tableWidth = PAGE_WIDTH - (MARGIN_X * 2);
            float col1Width = 100f; // 첫 번째 열 너비

            checkPageBreak(data.length * rowHeight + 20);

            float currentY = y;

            // 전체 테두리 박스 그리기
            cs.setStrokingColor(COL_BORDER);
            cs.setLineWidth(1f);
            cs.addRect(MARGIN_X, currentY - (data.length * rowHeight), tableWidth, data.length * rowHeight);
            cs.stroke();

            for (int i = 0; i < data.length; i++) {
                // 행 구분선
                if (i > 0) {
                    cs.moveTo(MARGIN_X, currentY);
                    cs.lineTo(PAGE_WIDTH - MARGIN_X, currentY);
                    cs.stroke();
                }

                // 열 구분선 (세로선)
                cs.moveTo(MARGIN_X + col1Width, currentY);
                cs.lineTo(MARGIN_X + col1Width, currentY - rowHeight);
                cs.stroke();

                // 라벨 열 배경색 (연한 회색)
                cs.setNonStrokingColor(new Color(248, 250, 252));
                cs.addRect(MARGIN_X + 0.5f, currentY - rowHeight + 0.5f, col1Width - 1, rowHeight - 1);
                cs.fill();

                // 텍스트 출력
                float textY = currentY - 17;
                writeText(boldFont, 10, MARGIN_X + 10, textY, data[i][0], COL_SECONDARY);
                writeText(regFont, 10, MARGIN_X + col1Width + 10, textY, data[i][1], COL_TEXT_MAIN);

                currentY -= rowHeight;
            }
            y = currentY - 20;
        }

        /**
         * 원본 조항 내용을 회색 박스 안에 출력
         */
        void writeOriginalClauseBox(String text) throws IOException {
            float width = PAGE_WIDTH - (MARGIN_X * 2);
            List<String> lines = wrapText(regFont, 9, text, width - 20);
            float boxHeight = (lines.size() * 14f) + 20;

            checkPageBreak(boxHeight + 10);

            // 배경색 및 테두리 설정
            cs.setNonStrokingColor(new Color(249, 250, 251)); 
            cs.addRect(MARGIN_X, y - boxHeight, width, boxHeight);
            cs.fill();
            cs.setStrokingColor(new Color(226, 232, 240));
            cs.setLineWidth(0.5f);
            cs.addRect(MARGIN_X, y - boxHeight, width, boxHeight);
            cs.stroke();

            // 박스 내부 텍스트 출력
            float ty = y - 18;
            for (String line : lines) {
                writeText(regFont, 9, MARGIN_X + 10, ty, line, COL_SECONDARY);
                ty -= 14f;
            }
            y -= (boxHeight + 15);
        }

        /**
         * AI 법률 검토 의견을 강조 박스에 출력
         */
        void writeAnalysisBox(String text) throws IOException {
            float width = PAGE_WIDTH - (MARGIN_X * 2);
            List<String> lines = wrapText(regFont, 10, text, width - 20);
            float boxHeight = (lines.size() * 16f) + 20;

            checkPageBreak(boxHeight + 10);

            // 배경색 (연한 파랑)
            cs.setNonStrokingColor(new Color(239, 246, 255)); 
            cs.addRect(MARGIN_X, y - boxHeight, width, boxHeight);
            cs.fill();

            // 왼쪽 강조선 (진한 파랑)
            cs.setNonStrokingColor(COL_PRIMARY); 
            cs.addRect(MARGIN_X, y - boxHeight, 3, boxHeight);
            cs.fill();

            float ty = y - 20;
            for (String line : lines) {
                writeText(regFont, 10, MARGIN_X + 12, ty, line, COL_TEXT_MAIN);
                ty -= 16f;
            }
            y -= (boxHeight + 15);
        }

        /**
         * 협상 가이드를 점선 테두리 박스에 출력
         */
        void writeGuideBox(String text) throws IOException {
            float width = PAGE_WIDTH - (MARGIN_X * 2);
            List<String> lines = wrapText(regFont, 10, text, width - 30);
            float boxHeight = (lines.size() * 16f) + 20;

            checkPageBreak(boxHeight + 10);

            // 점선 테두리 
            cs.setStrokingColor(COL_PRIMARY);
            cs.setLineDashPattern(new float[] { 3, 3 }, 0);
            cs.setLineWidth(1f);
            cs.addRect(MARGIN_X, y - boxHeight, width, boxHeight);
            cs.stroke();
            cs.setLineDashPattern(new float[] {}, 0); // Reset

            float ty = y - 20;
            for (String line : lines) {
                writeText(regFont, 10, MARGIN_X + 15, ty, line, COL_TEXT_MAIN);
                ty -= 16f;
            }
            y -= (boxHeight + 15);
        }

        /**
         * 체크리스트 항목 출력
         */
        void writeChecklistItem(String title, String content) throws IOException {
            float width = PAGE_WIDTH - (MARGIN_X * 2);
            List<String> lines = wrapText(regFont, 10, content, width - 30);
            float height = (lines.size() * 14f) + 25; // Compact height

            checkPageBreak(height);

            // 체크박스 그리기 
            float checkSize = 10f;
            float checkY = y - 13;

            cs.setStrokingColor(COL_PRIMARY);
            cs.setLineWidth(1.5f);
            cs.addRect(MARGIN_X, checkY, checkSize, checkSize);
            cs.stroke();

            // 체크 표시 (v 자 모양) 그리기
            cs.moveTo(MARGIN_X + 2, checkY + 5);
            cs.lineTo(MARGIN_X + 4.5f, checkY + 2.5f);
            cs.lineTo(MARGIN_X + 8, checkY + 8);
            cs.stroke();

            // 항목 제목 출력
            writeText(boldFont, 11, MARGIN_X + 25, y - 12, title, COL_TEXT_MAIN);

            // 항목 내용 출력 (제목 아래 좀 더 좁은 간격으로 시작)
            float ty = y - 28; // Tighter spacing for content
            for (String line : lines) {
                writeText(regFont, 10, MARGIN_X + 25, ty, line, COL_SECONDARY);
                ty -= 14f;
            }
            y -= (height + 5); 
        }

        /**
         * 섹션 간 구분선
         */
        void writeDivider() throws IOException {
            cs.setStrokingColor(COL_BORDER);
            cs.setLineWidth(1f);
            cs.moveTo(MARGIN_X + 100, y);
            cs.lineTo(PAGE_WIDTH - MARGIN_X - 100, y);
            cs.stroke();
            y -= 20;
        }

        /**
         * 자동 줄바꿈 처리
         */
        void writeParagraph(String text, float size, float indent, boolean isBold) throws IOException {
            PDFont font = isBold ? boldFont : regFont;
            float width = PAGE_WIDTH - MARGIN_X * 2 - indent;
            List<String> lines = wrapText(font, size, text, width);

            checkPageBreak(lines.size() * size * 1.5f);

            for (String line : lines) {
                writeText(font, size, MARGIN_X + indent, y, line, COL_TEXT_MAIN);
                y -= (size * 1.6f);
            }
        }

        /**
         * 문서 마지막에 응원 메시지를 출력
         */
        void writeClosingSupportMessage(String message) throws IOException {
            checkPageBreak(60);

            float fontSize = 14f;
            float textWidth = boldFont.getStringWidth(message) / 1000f * fontSize;
            float x = (PAGE_WIDTH - textWidth) / 2;

            y -= 20;
            writeText(boldFont, fontSize, x, y, message, COL_PRIMARY);

            String brand = "BAREUN CONTRACT";
            float brandSize = 10f;
            float brandWidth = regFont.getStringWidth(brand) / 1000f * brandSize;
            float bx = (PAGE_WIDTH - brandWidth) / 2;

            y -= 25;
            writeText(regFont, brandSize, bx, y, brand, COL_SECONDARY);
            y -= 40;
        }

        /**
         * 빈 공간
         */
        void writeSpacer(float s) {
            y -= s;
        }

        private void writeText(PDFont f, float sz, float x, float yp, String t, Color c) throws IOException {
            cs.beginText();
            cs.setFont(f, sz);
            cs.setNonStrokingColor(c);
            cs.newLineAtOffset(x, yp);
            cs.showText(sanitize(f, t));
            cs.endText();
        }

        private void writeTextCentered(PDFont f, float sz, float yp, String t, Color c) throws IOException {
            float w = f.getStringWidth(sanitize(f, t)) / 1000f * sz;
            writeText(f, sz, (PAGE_WIDTH - w) / 2, yp, t, c);
        }

        private String sanitize(PDFont f, String t) {
            if (t == null)
                return "";
            StringBuilder sb = new StringBuilder();
            for (char c : t.toCharArray()) {
                try {
                    f.encode(String.valueOf(c));
                    sb.append(c);
                } catch (Exception e) {
                    sb.append("?");
                }
            }
            return sb.toString();
        }

        private List<String> wrapText(PDFont f, float sz, String t, float maxW) throws IOException {
            List<String> lines = new ArrayList<>();
            StringBuilder cur = new StringBuilder();
            for (char c : t.toCharArray()) {
                String test = cur.toString() + c;
                if (f.getStringWidth(sanitize(f, test)) / 1000f * sz > maxW) {
                    lines.add(cur.toString());
                    cur = new StringBuilder(String.valueOf(c));
                } else {
                    cur.append(c);
                }
            }
            if (cur.length() > 0)
                lines.add(cur.toString());
            return lines;
        }

        @Override
        public void close() throws IOException {
            if (cs != null) {
                drawFooter();
                cs.close();
            }
        }
    }
}
