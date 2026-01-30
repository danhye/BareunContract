package com.bareun.contract.document.controller;

import com.bareun.contract.document.dto.request.ContractHighlightPositionRequestDto;
import com.bareun.contract.document.dto.request.ContractReportRequestDto;
import com.bareun.contract.document.dto.response.AnalysisResultResponseDto;
import com.bareun.contract.document.dto.response.ContractReportResponseDto;
import com.bareun.contract.document.dto.response.FinalChecklistResponseDto;
import com.bareun.contract.document.dto.response.ReportInfoResponseDto;
import com.bareun.contract.document.mock.MockContractStorage;
import com.bareun.contract.document.service.PdfHighlightService;
import com.bareun.contract.document.service.PdfReportService;
import com.bareun.contract.global.response.CommonResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController("documentContractController")
@RequestMapping("/api/contracts")
@RequiredArgsConstructor
public class ContractController {

    // In-memory mock storage for report/position data (swagger 테스트용)
    private final MockContractStorage storage;
    // PDF 하이라이트 생성 서비스
    private final PdfHighlightService pdfService;
    // PDF 리포트 생성 서비스
    private final PdfReportService pdfReportService;

    // 계약서 분석 리포트 조회 (없으면 ANALYZING 반환)
    @GetMapping("/{contractId}/report")
    public CommonResponse<ContractReportResponseDto> getReport(
            @PathVariable java.util.UUID contractId,
            @RequestHeader("X-ACCESS-TOKEN") String token
    ) {
        ContractReportResponseDto response = storage.getReport(contractId)
                .map(report -> toResponse(report, storage.getPositions(contractId), contractId))
                .orElse(new ContractReportResponseDto(
                        contractId,
                        "ANALYZING",
                        "2026_가맹계약서_원본.pdf",
                        null,
                        List.of(),
                        List.of()
                ));
        return CommonResponse.success(response);
    }

    @GetMapping("/{contractId}/download/highlight")
    public ResponseEntity<Resource> downloadHighlighted(
            @PathVariable java.util.UUID contractId,
            @RequestHeader("X-ACCESS-TOKEN") String token
    ) throws IOException {

        File pdf = pdfService.generateHighlightedPdf(contractId);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"hightligted_contract_" + contractId + ".pdf\""
                )
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new FileSystemResource(pdf));
    }

    @GetMapping("/{contractId}/download/report")
    public ResponseEntity<Resource> downloadReport(
            @PathVariable java.util.UUID contractId,
            @RequestHeader("X-ACCESS-TOKEN") String token
    ) throws IOException {

        File pdf = pdfReportService.generateReportPdf(contractId);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"analysis_report_" + contractId + ".pdf\""
                )
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new FileSystemResource(pdf));
    }

    // 저장된 report + 좌표 정보를 응답 DTO 형태로 변환
    private ContractReportResponseDto toResponse(
            ContractReportRequestDto req,
            List<ContractHighlightPositionRequestDto> positions,
            java.util.UUID contractId
    ) {
        Map<java.util.UUID, String> textByCid = positions.stream()
                .filter(pos -> pos.linebox() != null && pos.linebox().text() != null && !pos.linebox().text().isBlank())
                .collect(Collectors.toMap(
                        ContractHighlightPositionRequestDto::cid,
                        pos -> pos.linebox().text(),
                        (first, ignored) -> first
                ));

        ReportInfoResponseDto reportInfo = req.reportInfo() == null
                ? null
                : new ReportInfoResponseDto(
                        req.reportInfo().brandName(),
                        req.reportInfo().analysisDate()
                );

        java.util.UUID resolvedContractId = req.contractId() == null
                ? contractId
                : req.contractId();

        List<AnalysisResultResponseDto> results = req.results() == null
                ? List.of()
                : req.results().stream()
                        .map(r -> new AnalysisResultResponseDto(
                                r.cid(),
                                r.tag(),
                                r.tagName(),
                                textByCid.get(r.cid()),
                                r.aiAnalysis(),
                                r.negotiationScript(),
                                r.checkItem()
                        ))
                        .toList();

        List<FinalChecklistResponseDto> finalChecklist = req.finalChecklist() == null
                ? List.of()
                : req.finalChecklist().stream()
                        .map(c -> new FinalChecklistResponseDto(
                                c.title(),
                                c.content()
                        ))
                        .toList();

        return new ContractReportResponseDto(
                resolvedContractId,
                "COMPLETED",
                req.fileName(),
                reportInfo,
                results,
                finalChecklist
        );
    }
}
