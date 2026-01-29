package com.bareun.contract.document.service;

import com.bareun.contract.document.dto.request.AnalysisResultRequestDto;
import com.bareun.contract.document.dto.request.ContractHighlightPositionRequestDto;
import com.bareun.contract.document.dto.request.ContractReportRequestDto;
import com.bareun.contract.document.mock.MockContractStorage;
import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;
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
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PdfHighlightService {

    // Swagger 테스트용 임시 스토리지
    private final MockContractStorage storage;

    // 업로드 저장 루트 경로
    @Value("${file.storage.base-path}")
    private String basePath;

    // 독소조항 좌표에 하이라이트를 추가한 PDF 생성
    public File generateHighlightedPdf(java.util.UUID contractId) throws IOException {

        ContractReportRequestDto report = storage.getReport(contractId)
                .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));

        List<ContractHighlightPositionRequestDto> positions =
                storage.getPositions(contractId);

        // 독소조항 cid 집합
        Set<java.util.UUID> toxicCids = report.results() == null
                ? Set.of()
                : report.results().stream()
                        .map(AnalysisResultRequestDto::cid)
                        .collect(Collectors.toSet());

        // 좌표 중 독소조항만 필터
        List<ContractHighlightPositionRequestDto> targets = positions.stream()
                .filter(p -> toxicCids.contains(p.cid()))
                .toList();

        Path contractDir = Path.of(basePath, contractId.toString());
        Files.createDirectories(contractDir);
        Path originalPath = contractDir.resolve("original.pdf");

        if (!Files.exists(originalPath)) {
            throw new GlobalException(ResultCode.DOCUMENT_ORIGINAL_NOT_FOUND);
        }

        PDDocument doc = Loader.loadPDF(originalPath.toFile());

        for (ContractHighlightPositionRequestDto pos : targets) {
            PDPage page = doc.getPage(pos.linebox().pageNo() - 1);

            PDAnnotationTextMarkup highlight =
                    new PublicTextMarkup("Highlight");

            float x = pos.linebox().x(); // 좌하단 기준 X 좌표
            float y = pos.linebox().y(); // 좌하단 기준 Y 좌표
            float w = pos.linebox().w(); // 박스 너비
            float h = pos.linebox().h(); // 박스 높이

            PDRectangle rect = new PDRectangle(x, y, w, h);
            highlight.setQuadPoints(new float[]{
                    x, y + h,     // 좌상단
                    x + w, y + h, // 우상단
                    x, y,         // 좌하단
                    x + w, y      // 우하단
            });

            highlight.setRectangle(rect);
            highlight.setColor(
                    new PDColor(new float[]{1, 1, 0}, PDDeviceRGB.INSTANCE)
            );

            page.getAnnotations().add(highlight);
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

        return output;
    }

    // PDFBox 3.x에서 PDAnnotationTextMarkup 생성자가 protected라서 ㅠ
    private static final class PublicTextMarkup extends PDAnnotationTextMarkup {
        private PublicTextMarkup(String subtype) {
            super(subtype);
        }
    }
}
