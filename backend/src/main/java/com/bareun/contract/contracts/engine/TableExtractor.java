package com.bareun.contract.contracts.engine;

import com.bareun.contract.contracts.engine.model.TableRegion;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Component;
import technology.tabula.*;
import technology.tabula.extractors.SpreadsheetExtractionAlgorithm;

import java.util.*;
import java.util.stream.Collectors;

@Component
public class TableExtractor {

    public List<TableRegion> extract(PDDocument doc) throws Exception {
        List<TableRegion> results = new ArrayList<>();
        SpreadsheetExtractionAlgorithm sea = new SpreadsheetExtractionAlgorithm();

        try (ObjectExtractor oe = new ObjectExtractor(doc)) {
            PageIterator it = oe.extract();
            while (it.hasNext()) {
                Page page = it.next();
                List<Table> tables = sea.extract(page);
                for (Table t : tables) {
                    List<String> markdownRows = new ArrayList<>();
                    for (List<RectangularTextContainer> row : t.getRows()) {
                        String rowStr = row.stream()
                                .map(c -> c.getText().replaceAll("\\s+", " ").trim())
                                .collect(Collectors.joining(" | ", "| ", " |"));

                        if (rowStr.replaceAll("[|\\s]", "").length() > 0) {
                            markdownRows.add(rowStr);
                        }
                    }
                    if (!markdownRows.isEmpty()) {
                        results.add(new TableRegion(
                                page.getPageNumber(),
                                (float)t.getLeft(),
                                (float)t.getTop(),
                                (float)t.getWidth(),
                                (float)t.getHeight(),
                                markdownRows
                        ));
                    }
                }
            }
        }

        return results;
    }
}