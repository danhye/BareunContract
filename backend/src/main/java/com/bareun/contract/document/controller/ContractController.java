package com.bareun.contract.document.controller;

import com.bareun.contract.contracts.entity.AnalysisData;
import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.repository.AnalysisDataRepository;
import com.bareun.contract.contracts.repository.ContractRepository;
import com.bareun.contract.document.dto.response.AnalysisResultResponseDto;
import com.bareun.contract.document.dto.response.ContractReportResponseDto;
import com.bareun.contract.document.dto.response.FinalChecklistResponseDto;
import com.bareun.contract.document.dto.response.ReportInfoResponseDto;
import com.bareun.contract.document.service.PdfHighlightService;
import com.bareun.contract.document.service.PdfReportService;
import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.CommonResponse;
import com.bareun.contract.global.response.ResultCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@RestController("documentContractController")
@RequestMapping("/api/contracts")
@RequiredArgsConstructor
public class ContractController {

    // PDF 하이라이트 생성 
    private final PdfHighlightService pdfService;
    // PDF 리포트 생성 
    private final PdfReportService pdfReportService;

    // DB에서 데이터 가져오기
    private final ContractRepository contractRepository;
    private final AnalysisDataRepository analysisDataRepository;

    private final ObjectMapper objectMapper;

    /**
     * 계약서 분석 리포트 조회
     * @param contractId
     * @param token
     * @return CommonResponse<ContractReportResponseDto>
     * @throws IOException 
     */
    @GetMapping("/{contractId}/report")
    public CommonResponse<ContractReportResponseDto> getReport(
            @PathVariable UUID contractId,
            @RequestHeader("X-ACCESS-TOKEN") String token
    ) throws IOException {
        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));

        if (!"COMPLETED".equalsIgnoreCase(contract.getStatus())) {
            ContractReportResponseDto response = new ContractReportResponseDto(
                    contractId,
                    contract.getStatus(),
                    contract.getName(),
                    null,
                    List.of(),
                    List.of()
            );
            return CommonResponse.success(response);
        }

        Object rawAnalysisData = contract.getAnalysisResult();

        // null 방지
        if (rawAnalysisData == null) {
            ContractReportResponseDto response = new ContractReportResponseDto(
                    contractId,
                    contract.getStatus(),
                    contract.getName(),
                    new ReportInfoResponseDto(null, null),
                    List.of(),
                    List.of()
            );
            return CommonResponse.success(response);
        }

        JsonNode root = toJsonNode(rawAnalysisData);

        // results에서 cid 추출
        List<UUID> cids = extractCids(root);

        // cid로 AnalysisData.content 조회 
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
        Map<UUID, Integer> pageByCid = rows.stream()
                .filter(r -> r.getChunkId() != null)
                .collect(Collectors.toMap(
                        AnalysisData::getChunkId,
                        AnalysisData::getPageNo,
                        (a, b) -> a
                ));

        String analysisDate = rows.stream()
                .map(AnalysisData::getUpdatedAt)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .map(dt -> dt.format(DateTimeFormatter.ISO_LOCAL_DATE))
                .orElse(null);

        // JSON + content 매핑 
        ParsedAiResult parsed = parseAiResult(root, contentByCid, pageByCid);

        // Prepare report + highlight PDFs when report is requested
        if (pdfReportService.getExistingReportPdf(contractId) == null) {
            pdfReportService.generateReportPdf(contractId);
        }
        if (pdfService.getExistingHighlightPdf(contractId) == null) {
            pdfService.generateHighlightedPdf(contractId, cids);
        }

        ContractReportResponseDto response = new ContractReportResponseDto(
                contractId,
                contract.getStatus(),
                contract.getName(),
                new ReportInfoResponseDto(null, analysisDate), // brandName은 임시 null
                parsed.results(),
                parsed.finalChecklist()
        );

        return CommonResponse.success(response);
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

    // analysisData.results[]에서 cid 목록을 추출
    private List<UUID> extractCids(JsonNode root) {
        JsonNode resultsNode = root.get("results");
        if (resultsNode == null || !resultsNode.isArray() || resultsNode.isEmpty()) {
            return List.of();
        }

        List<UUID> cids = new ArrayList<>();
        for (JsonNode n : resultsNode) {
            UUID cid = uuidOrNull(n.get("cid"));
            if (cid != null) cids.add(cid);
        }
        return cids;
    }

    // 응답 DTO 생성
    private ParsedAiResult parseAiResult(JsonNode root, Map<UUID, String> contentByCid, Map<UUID, Integer> pageByCid) {

        // results
        List<AnalysisResultResponseDto> results = new ArrayList<>();
        JsonNode resultsNode = root.get("results");

        if (resultsNode != null && resultsNode.isArray()) {
            for (JsonNode n : resultsNode) {
                UUID cid = uuidOrNull(n.get("cid"));
                String text = (cid == null) ? null : contentByCid.get(cid); 

                Integer pageNumber = (cid == null) ? null : pageByCid.get(cid);
                results.add(new AnalysisResultResponseDto(
                        cid,
                        pageNumber,
                        textOrNull(n.get("tag")),
                        textOrNull(n.get("tagName")),
                        text,
                        textOrNull(n.get("aiAnalysis")),
                        textOrNull(n.get("negotiationScript")),
                        textOrNull(n.get("checkItem"))
                ));
            }
        }

        // finalChecklist 
        List<FinalChecklistResponseDto> finalChecklist = new ArrayList<>();
        JsonNode fcNode = root.get("finalChecklist");

        if (fcNode != null) {
            if (fcNode.isArray()) {
                for (JsonNode n : fcNode) {
                    finalChecklist.add(new FinalChecklistResponseDto(
                            textOrNull(n.get("title")),
                            textOrNull(n.get("content"))
                    ));
                }
            } else if (fcNode.isObject()) {
                finalChecklist.add(new FinalChecklistResponseDto(
                        textOrNull(fcNode.get("title")),
                        textOrNull(fcNode.get("content"))
                ));
            }
        }

        return new ParsedAiResult(
                Collections.unmodifiableList(results),
                Collections.unmodifiableList(finalChecklist)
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

    private record ParsedAiResult(
            List<AnalysisResultResponseDto> results,
            List<FinalChecklistResponseDto> finalChecklist
    ) {}

    /**
     * 하이라이트 PDF 다운로드
     * @param contractId
     * @param token
     * @return ResponseEntity<Resource> (application/pdf)
     * @throws IOException
     */
    @GetMapping("/{contractId}/download/highlight")
    public ResponseEntity<Resource> downloadHighlighted(
            @PathVariable UUID contractId,
            @RequestHeader("X-ACCESS-TOKEN") String token
    ) throws IOException {

        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND));

        File pdf;
        Object rawAnalysisData = contract.getAnalysisResult();
        if (!"COMPLETED".equalsIgnoreCase(contract.getStatus()) || rawAnalysisData == null) {
            pdf = resolveOriginalPdf(contract);
        } else {
            pdf = pdfService.getExistingHighlightPdf(contractId);
            if (pdf == null) {
                throw new GlobalException(ResultCode.DOCUMENT_HIGHLIGHT_FAILED);
            }
        }

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"hightligted_contract_" + contractId + ".pdf\""
                )
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new FileSystemResource(pdf));
    }

    // 하이라이트 없는 경우 원본 PDF 반환
    private File resolveOriginalPdf(Contract contract) {
        String originPath = contract.getOriginPath();
        if (originPath == null || originPath.isBlank()) {
            throw new GlobalException(ResultCode.DOCUMENT_ORIGINAL_NOT_FOUND);
        }
        File file = new File(originPath);
        if (!file.exists()) {
            throw new GlobalException(ResultCode.DOCUMENT_ORIGINAL_NOT_FOUND);
        }
        return file;
    }

    
    /**
     * AI 분석 리포트 PDF 다운로드
     * @param contractId
     * @param token
     * @return ResponseEntity<Resource> (application/pdf)
     * @throws IOException
     */
    @GetMapping("/{contractId}/download/report")
    public ResponseEntity<Resource> downloadReport(
            @PathVariable UUID contractId,
            @RequestHeader("X-ACCESS-TOKEN") String token
    ) throws IOException {

        File pdf = pdfReportService.getExistingReportPdf(contractId);
        if (pdf == null) {
            throw new GlobalException(ResultCode.DOCUMENT_REPORT_NOT_FOUND);
        }

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"analysis_report_" + contractId + ".pdf\""
                )
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new FileSystemResource(pdf));
    }
}
