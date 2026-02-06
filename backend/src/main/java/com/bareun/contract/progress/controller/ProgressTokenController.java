package com.bareun.contract.progress.controller;

import com.bareun.contract.global.response.CommonResponse;
import com.bareun.contract.global.response.ResultCode;
import com.bareun.contract.progress.service.SseTokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/contracts/{contractId}/progress")
public class ProgressTokenController {

    private final SseTokenService sseTokenService;

    @Value("${app.sse.cookie.name:SSE-TOKEN}")
    private String cookieName;

    @Value("${app.sse.cookie.secure:false}")
    private boolean cookieSecure;

    @Value("${app.sse.cookie.same-site:Lax}")
    private String cookieSameSite;

    @Operation(
            summary = "SSE 토큰 교환",
            description = "X-ACCESS-TOKEN으로 인증 후 SSE-TOKEN 쿠키를 발급합니다."
    )
    @PostMapping("/token")
    public ResponseEntity<CommonResponse<Void>> issueToken(
            @Parameter(required = true)
            @PathVariable UUID contractId,
            @Parameter(in = ParameterIn.HEADER, required = true)
            @RequestHeader("X-ACCESS-TOKEN") String accessToken
    ) {
        String token = sseTokenService.issue(contractId);

        ResponseCookie cookie = ResponseCookie.from(cookieName, token)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite(cookieSameSite)
                .path("/api/contracts/" + contractId + "/progress")
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(new CommonResponse<>(ResultCode.SUCCESS));
    }
}
