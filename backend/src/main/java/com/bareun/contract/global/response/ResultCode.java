package com.bareun.contract.global.response;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ResultCode {
    // 글로벌 1000번대
    SUCCESS(HttpStatus.OK, 0, "정상 처리 되었습니다."),
    INVALID_INPUT(HttpStatus.BAD_REQUEST, 1000, "잘못된 입력값입니다."),

    FILE_SAVE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, 2000, "파일 저장에 실패했습니다."),
    INVALID_FILE_TYPE(HttpStatus.BAD_REQUEST, 2001, "PDF 파일만 업로드 가능합니다."),

    PDF_ANALYSIS_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, 3000, "PDF 분석 중 오류가 발생했습니다."),
    PDF_EMPTY_CONTENT(HttpStatus.BAD_REQUEST, 3001, "PDF에서 추출된 텍스트가 없습니다."),
    PDF_PASSWORD_PROTECTED(HttpStatus.BAD_REQUEST, 3002, "비밀번호가 걸린 PDF는 분석할 수 없습니다."),

    DOCUMENT_REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, 4000, "AI 분석 결과가 없습니다."),
    DOCUMENT_ORIGINAL_NOT_FOUND(HttpStatus.NOT_FOUND, 4001, "원본 PDF 파일을 찾을 수 없습니다."),
    DOCUMENT_HIGHLIGHT_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, 4002, "하이라이트 PDF 생성에 실패했습니다."),

    TOKEN_MISSING(HttpStatus.UNAUTHORIZED, 5000, "접근 토큰이 없습니다."),
    TOKEN_INVALID(HttpStatus.UNAUTHORIZED, 5001, "유효하지 않은 접근 토큰입니다."),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, 5002, "접근 토큰이 만료되었습니다."),
    UNAUTHORIZED_ACCESS(HttpStatus.UNAUTHORIZED, 5003, "인증되지 않은 접근입니다.");

    private final HttpStatus status;
    private final int code;
    private final String message;
}
