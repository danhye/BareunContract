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
    INVALID_FILE_TYPE(HttpStatus.BAD_REQUEST, 2001, "PDF 파일만 업로드 가능합니다.");


    private final HttpStatus status;
    private final int code;
    private final String message;
}
