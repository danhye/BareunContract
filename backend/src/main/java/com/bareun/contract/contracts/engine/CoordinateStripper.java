package com.bareun.contract.contracts.engine;

import com.bareun.contract.contracts.engine.model.LineBox;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import java.io.IOException;
import java.util.*;

public class CoordinateStripper extends PDFTextStripper {
    private final List<LineBox> outLines = new ArrayList<>();
    private final List<TextPosition> characters = new ArrayList<>();

    public CoordinateStripper() throws IOException {
        super();
        setSortByPosition(true);
    }

    @Override
    protected void writeString(String string, List<TextPosition> textPositions) {
        characters.addAll(textPositions);
    }

    public List<LineBox> extractLines(int pageNo) {
        if (characters.isEmpty()) return Collections.emptyList();
        outLines.clear(); // reset per page to avoid duplicates across pages

        characters.sort(Comparator.comparingDouble(TextPosition::getYDirAdj));

        List<TextPosition> lineBuffer = new ArrayList<>();
        float lastY = characters.get(0).getYDirAdj();

        for (TextPosition tp : characters) {
            if (Math.abs(tp.getYDirAdj() - lastY) > 3.0f) {
                flushLine(lineBuffer, pageNo);
                lineBuffer.clear();
            }
            lineBuffer.add(tp);
            lastY = tp.getYDirAdj();
        }
        flushLine(lineBuffer, pageNo);
        characters.clear();
        return new ArrayList<>(outLines);
    }

    private void flushLine(List<TextPosition> line, int pageNo) {
        if (line.isEmpty()) return;
        line.sort(Comparator.comparingDouble(TextPosition::getXDirAdj));

        float minX = line.get(0).getXDirAdj();
        float minY = line.get(0).getYDirAdj();
        float maxX = line.get(line.size() - 1).getXDirAdj() + line.get(line.size() - 1).getWidthDirAdj();
        float maxY = line.get(0).getYDirAdj() + line.get(0).getHeightDir();

        StringBuilder sb = new StringBuilder();
        TextPosition prev = null;
        for (TextPosition tp : line) {
            if (prev != null) {
                float gap = tp.getXDirAdj() - (prev.getXDirAdj() + prev.getWidthDirAdj());
                float threshold = Math.max(1.0f, prev.getWidthDirAdj() * 0.5f);
                if (gap > threshold) {
                    sb.append(' ');
                }
            }
            sb.append(tp.getUnicode());
            prev = tp;
        }

        outLines.add(new LineBox(pageNo, minX, minY, maxX - minX, maxY - minY, sb.toString()));
    }
}
