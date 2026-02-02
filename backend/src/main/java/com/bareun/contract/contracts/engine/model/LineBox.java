package com.bareun.contract.contracts.engine.model;

public record LineBox(
        int pageNo,
        float x,
        float y,
        float w,
        float h,
        String text
) {}
