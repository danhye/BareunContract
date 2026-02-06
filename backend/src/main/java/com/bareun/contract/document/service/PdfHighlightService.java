package com.bareun.contract.document.service;

import com.bareun.contract.contracts.entity.AnalysisData;
import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.repository.AnalysisDataRepository;
import com.bareun.contract.contracts.repository.ContractRepository;
import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
import com.bareun.contract.progress.model.ProgressChannel;
import com.bareun.contract.progress.model.ProgressEvent;
import com.bareun.contract.progress.repository.ProgressStateRepository;
import com.bareun.contract.progress.service.ProgressPublisher;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.color.PDColor;
import org.apache.pdfbox.pdmodel.graphics.color.PDDeviceRGB;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationTextMarkup;
import org.springframework.stereotype.Service;
import org.apache.pdfbox.Loader;
import org.springframework.beans.factory.annotation.Value;


import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PdfHighlightService {

    private final AnalysisDataRepository analysisDataRepository;
    private final ContractRepository contractRepository;
    private final ProgressPublisher progressPublisher;
    private final ProgressStateRepository progressStateRepository;

    // 업로드 저장 루트 경로
    @Value("${file.storage.base-path}")
    private String basePath;

    // 독소조항 좌표에 하이라이트를 추가한 PDF 생성
    public File generateHighlightedPdf(java.util.UUID contractId) throws IOException {

        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));

        List<AnalysisData> analysisData = analysisDataRepository.findByContractOrderByOrderAsc(contract);
        if (analysisData.isEmpty()) {
            throw new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND);
        }

        return generateHighlightedPdf(contractId, contract, analysisData);
    }

    // 전달된 cid만 하이라이트 적용
    public File generateHighlightedPdf(java.util.UUID contractId, List<java.util.UUID> cids) throws IOException {
        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));

        List<AnalysisData> analysisData = (cids == null || cids.isEmpty())
                ? List.of()
                : analysisDataRepository.findByContractAndChunkIdInOrderByOrderAsc(contract, cids);

        return generateHighlightedPdf(contractId, contract, analysisData);
    }

    private File generateHighlightedPdf(
            java.util.UUID contractId,
            Contract contract,
            List<AnalysisData> analysisData
    ) throws IOException {
        publishReportProgressStart(contractId);
        try {
        Path contractDir = Path.of(basePath, contractId.toString());
        Files.createDirectories(contractDir);
        Path originalPath = (contract.getOriginPath() != null && !contract.getOriginPath().isBlank())
                ? Path.of(contract.getOriginPath())
                : contractDir.resolve("original.pdf");

        if (!Files.exists(originalPath)) {
            throw new GlobalException(ResultCode.DOCUMENT_ORIGINAL_NOT_FOUND);
        }

        PDDocument doc = Loader.loadPDF(originalPath.toFile());

        for (AnalysisData chunk : analysisData) {
            List<Map<String, Object>> coords = chunk.getHighlightCoords();
            if (coords == null || coords.isEmpty()) {
                continue;
            }

            for (Map<String, Object> coord : coords) {
                int pageNo = toInt(coord.get("p"));
                float x = toFloat(coord.get("x")); // 좌하단 기준 X 좌표
                float y = toFloat(coord.get("y")); // 좌하단 기준 Y 좌표
                float w = toFloat(coord.get("w")); // 박스 너비
                float h = toFloat(coord.get("h")); // 박스 높이

                if (pageNo <= 0 || w <= 0 || h <= 0) {
                    continue;
                }
                if (pageNo > doc.getNumberOfPages()) {
                    continue;
                }

                PDPage page = doc.getPage(pageNo - 1);

                // 좌표계 보정(상단 기준 -> PDF 하단 기준) + 임시 미세 보정
                float pageHeight = page.getMediaBox().getHeight();
                float yFixed = pageHeight - y - h;

                // 임시 사각형 테두리 보정값
                float padX = 0f;
                float padY = 4.5f; // 위로 올리기
                float padW = 4.0f; // 가로 확장
                float padH = 5.0f; // 세로 확장

                PDRectangle rect = new PDRectangle(
                        x - padX,
                        yFixed + padY,
                        w + padW,
                        h + padH
                );
                // 노란색 하이라이트
                PDAnnotationTextMarkup highlight =
                        new PublicTextMarkup("Highlight");
                highlight.setQuadPoints(new float[]{
                        x - padX, yFixed + padY + h + padH,     // 좌상단
                        x - padX + w + padW, yFixed + padY + h + padH, // 우상단
                        x - padX, yFixed + padY,         // 좌하단
                        x - padX + w + padW, yFixed + padY      // 우하단
                });
                highlight.setRectangle(rect);
                highlight.setColor(
                        new PDColor(new float[]{1f, 0.95f, 0.6f}, PDDeviceRGB.INSTANCE)
                );

                page.getAnnotations().add(highlight);
            }
        }

        Path outputPath = contractDir.resolve("highlight.pdf");
        File output = outputPath.toFile();

        try {
            doc.save(output);
        } catch (IOException e) {
            throw new GlobalException(ResultCode.DOCUMENT_HIGHLIGHT_FAILED);
        } finally {
            doc.close();
        }

        markReportPartDone(contractId, "HIGHLIGHT_PDF_DONE");
        return output;
        } catch (IOException e) {
            publishReportProgress(contractId, "FAILED", "Report generation failed");
            throw e;
        } catch (RuntimeException e) {
            publishReportProgress(contractId, "FAILED", "Report generation failed");
            throw e;
        }
    }

    private void publishReportProgressStart(java.util.UUID contractId) {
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

    private void markReportPartDone(java.util.UUID contractId, String partKey) {
        progressStateRepository.setLastStatus(contractId, partKey, "DONE");
        String reportDone = progressStateRepository.getLastStatus(contractId, "REPORT_PDF_DONE");
        String highlightDone = progressStateRepository.getLastStatus(contractId, "HIGHLIGHT_PDF_DONE");
        if ("DONE".equals(reportDone) && "DONE".equals(highlightDone)) {
            publishReportProgress(contractId, "DONE", null);
        }
    }

    private void publishReportProgress(java.util.UUID contractId, String status, String errorMessage) {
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

    public File getExistingHighlightPdf(java.util.UUID contractId) {
        Path contractDir = Path.of(basePath, contractId.toString());
        File f = contractDir.resolve("highlight.pdf").toFile();
        return f.exists() ? f : null;
    }

    private static int toInt(Object value) {
        if (value == null) {
            return 0;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            return Integer.parseInt(text);
        }
        return 0;
    }

    private static float toFloat(Object value) {
        if (value == null) {
            return 0f;
        }
        if (value instanceof Number number) {
            return number.floatValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            return Float.parseFloat(text);
        }
        return 0f;
    }

    // PDFBox 3.x에서 PDAnnotationTextMarkup 생성자가 protected라서 ㅠ
    private static final class PublicTextMarkup extends PDAnnotationTextMarkup {
        private PublicTextMarkup(String subtype) {
            super(subtype);
        }
    }
}
