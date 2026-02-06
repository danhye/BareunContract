package com.bareun.contract.progress.model;

// AI 서버 -> 백
public record ProgressEvent(
        String contractId,
        String step,
        String status,
        ErrorPayload error
) {
    public static ProgressEvent ok(String contractId, String step, String status) {
        return new ProgressEvent(contractId, step, status, null);
    }

    public static ProgressEvent fail(String contractId, String step, String code, String message) {
        return new ProgressEvent(contractId, step, "FAILED", new ErrorPayload(code, message));
    }

    public record ErrorPayload(String code, String message) {}
}
