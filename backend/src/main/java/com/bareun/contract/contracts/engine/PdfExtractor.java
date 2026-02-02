package com.bareun.contract.contracts.engine;

import com.bareun.contract.contracts.entity.AnalysisData;
import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.engine.model.LineBox;
import com.bareun.contract.contracts.engine.model.TableRegion;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PdfExtractor {
    private final TableExtractor tableExtractor;
    private final MaskingProcessor maskingProcessor;


    private static final Pattern PATTERN_ARTICLE = Pattern.compile("^\\s*제\\s*\\d+\\s*조(\\s*\\(.*\\))?\\s*$");
    private static final Pattern PATTERN_PARA = Pattern.compile("^\\s*([\\u2460-\\u2473])\\s*.*$");
    private static final Pattern PATTERN_PAGE_NO = Pattern.compile("^\\s*-?\\s*\\d+\\s*-\\s*$");

    public List<AnalysisData> process(File file, Contract contract) throws Exception {
        try (PDDocument doc = Loader.loadPDF(file)) {
            CoordinateStripper stripper = new CoordinateStripper();
            List<LineBox> allLines = new ArrayList<>();
            for (int i = 1; i <= doc.getNumberOfPages(); i++) {
                stripper.setStartPage(i);
                stripper.setEndPage(i);
                stripper.getText(doc);
                allLines.addAll(stripper.extractLines(i));
            }

            List<TableRegion> tables = tableExtractor.extract(doc);
            List<LineBox> finalFlow = merge(allLines, tables);

            return chunking(finalFlow, contract);
        }
    }

    private List<LineBox> merge(List<LineBox> lines, List<TableRegion> tables) {
        List<LineBox> flow = new ArrayList<>();
        Set<TableRegion> visitedTables = new HashSet<>();

        for (LineBox line : lines) {
            TableRegion hit = tables.stream()
                    .filter(t -> line.pageNo() == t.page()
                            && line.y() >= t.y()
                            && (line.y() + line.h()) <= (t.y() + t.h())
                            && line.x() >= t.x()
                            && (line.x() + line.w()) <= (t.x() + t.w()))
                    .findFirst().orElse(null);

            if (hit != null) {
                if (!visitedTables.contains(hit)) {
                    String tableText = "__TABLE__\n[TABLE]\n" + String.join("\n", hit.rows()) + "\n[/TABLE]";
                    flow.add(new LineBox(hit.page(), hit.x(), hit.y(), hit.w(), hit.h(), tableText));
                    visitedTables.add(hit);
                }
                // Skip text lines inside table region to avoid noise/duplication.
                continue;
            }

            flow.add(line);
        }
        return flow;
    }

    private List<AnalysisData> chunking(List<LineBox> flow, Contract contract) {
        List<AnalysisData> chunks = new ArrayList<>();
        String currentArt = "본문";
        List<LineBox> buffer = new ArrayList<>();
        int order = 0;

        for (LineBox lb : flow) {
            String text = lb.text().trim();
            boolean isTableLine = text.startsWith("__TABLE__");
            if (isTableLine) {
                text = text.substring("__TABLE__".length()).trim();
                lb = new LineBox(lb.pageNo(), lb.x(), lb.y(), lb.w(), lb.h(), text);
            }
            if (text.isEmpty() || isNoiseLine(text)) {
                continue;
            }

            if (PATTERN_ARTICLE.matcher(text).find()) {
                if (!buffer.isEmpty()) {
                    chunks.add(mapToEntity(currentArt, buffer, contract, order++));
                    buffer.clear();
                }
                currentArt = text;
                continue;
            }

            if (!isTableLine && PATTERN_PARA.matcher(text).find()) {
                if (!buffer.isEmpty()) {
                    chunks.add(mapToEntity(currentArt, buffer, contract, order++));
                    buffer.clear();
                }
            }

            buffer.add(lb);
        }

        if (!buffer.isEmpty()) {
            chunks.add(mapToEntity(currentArt, buffer, contract, order++));
        }

        return chunks;
    }

    private boolean isNoiseLine(String text) {
        if (PATTERN_PAGE_NO.matcher(text).matches()) {
            return true;
        }

        String compact = text.replaceAll("[\\s()]", "");
        return compact.contains("본인은본페이지의내용에대한")
                && compact.contains("완전히이해하였음");
    }

    private AnalysisData mapToEntity(String label, List<LineBox> lines, Contract contract, int order) {
        String rawContent = lines.stream()
                .map(LineBox::text)
                .filter(t -> !t.trim().isEmpty())
                .filter(t -> !isNoiseLine(t))
                .collect(Collectors.joining(" "));
        // Normalize excessive whitespace to a single space.
        rawContent = rawContent.replaceAll("\\s+", " ").trim();
        String maskedContent = maskingProcessor.mask(rawContent);

        return AnalysisData.builder()
                .chunkId(UUID.randomUUID())
                .contract(contract)
                .content(maskedContent)
                .label(label)
                .order(order)
                .pageNo(lines.isEmpty() ? 0 : lines.get(0).pageNo())
                .highlightCoords(lines.stream()
                        .map(l -> {
                            Map<String, Object> map = new HashMap<>();
                            map.put("p", l.pageNo());
                            map.put("x", l.x());
                            map.put("y", l.y());
                            map.put("w", l.w());
                            map.put("h", l.h());
                            return map;
                        })
                        .toList())
                .aiResult(null)
                .build();
    }
}

