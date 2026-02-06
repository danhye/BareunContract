package com.bareun.contract.progress.model;

public enum ProgressChannel {
    TEXT_EXTRACTION, // 텍스트 추출 중
    CATEGORY_SCAN, // 위험조항 스캔 중 = 카테고리 스캔
    TOXIC_ANALYSIS, // 독소조항 분석 중
    REPORT_GENERATION // 보고서 작성 중
}
