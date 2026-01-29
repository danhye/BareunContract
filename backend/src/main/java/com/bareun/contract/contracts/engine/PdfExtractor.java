package com.bareun.contract.contracts.engine;

import com.bareun.contract.contracts.entity.AnalysisData;
import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.engine.model.*;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Service;
import java.io.File;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PdfExtractor {
    private final TableExtractor tableExtractor;
    private final MaskingProcessor maskingProcessor;

    private static final Pattern PATTERN_ARTICLE = Pattern.compile("^\\s*제\\s*\\d+\\s*조");
    private static final Pattern PATTERN_PARA = Pattern.compile("^\\s*([①-⑮❶-❿])");

    public List<AnalysisData> process(File file, Contract contract) throws Exception {
        try (PDDocument doc = Loader.loadPDF(file)) {
            CoordinateStripper stripper = new CoordinateStripper();
            List<LineBox> allLines = new ArrayList<>();
            for (int i = 1; i <= doc.getNumberOfPages(); i++) {
                stripper.setStartPage(i); stripper.setEndPage(i);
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
                    .filter(t -> line.pageNo() == t.page() && line.y() >= t.y() && (line.y() + line.h()) <= (t.y() + t.h()))
                    .findFirst().orElse(null);

            if (hit != null) {
                if (!visitedTables.contains(hit)) {
                    hit.rows().forEach(r -> flow.add(new LineBox(hit.page(), hit.x(), hit.y(), hit.w(), 0, r)));
                    visitedTables.add(hit);
                }
            } else {
                flow.add(line);
            }
        }
        return flow;
    }

    private List<AnalysisData> chunking(List<LineBox> flow, Contract contract) {
        List<AnalysisData> chunks = new ArrayList<>();
        String currentArt = "서두";
        List<LineBox> buffer = new ArrayList<>();
        int order = 0;

        for (LineBox lb : flow) {
            if (PATTERN_ARTICLE.matcher(lb.text()).find()) {
                currentArt = lb.text();
                continue;
            }
            if (PATTERN_PARA.matcher(lb.text()).find()) {
                if (!buffer.isEmpty()) chunks.add(mapToEntity(currentArt, buffer, contract, order++));
                buffer.clear();
            }
            buffer.add(lb);
        }
        if (!buffer.isEmpty()) chunks.add(mapToEntity(currentArt, buffer, contract, order++));
        return chunks;
    }

    private AnalysisData mapToEntity(String label, List<LineBox> lines, Contract contract, int order) {
        String rawContent = lines.stream()
                .map(LineBox::text)
                .collect(Collectors.joining("\n"));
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
                .build();
    }
}
