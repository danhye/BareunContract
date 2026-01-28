package com.bareun.contract.contracts.engine.model;

import java.util.List;

public record TableRegion(
        int page,
        float x,
        float y,
        float w,
        float h,
        List<String> rows,
        boolean used
) {
    public TableRegion(int page, float x, float y, float w, float h, List<String> rows) {
        this(page, x, y, w, h, rows, false);
    }
}
