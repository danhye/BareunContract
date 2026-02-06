package com.bareun.contract.contracts.security;

import java.io.IOException;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import com.bareun.contract.global.response.CommonResponse;
import com.bareun.contract.global.response.ResultCode;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final RedisContractTokenRepository tokenRepository;
    private final com.bareun.contract.progress.repository.SseTokenRepository sseTokenRepository;
    private final com.bareun.contract.progress.repository.AiCallbackTokenRepository aiCallbackTokenRepository;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper,
                                                   @org.springframework.beans.factory.annotation.Value("${app.sse.cookie.name:SSE-TOKEN}") String sseCookieName) throws Exception {

        // 토큰에 담긴 contractId와 요청 경로의 contractId가 같은지 확인
        var contractIdGuard = new ContractIdAuthorizationManager();

        // URL 패턴 정의
        var builder = PathPatternRequestMatcher.withDefaults();
        RequestMatcher reportMatcher = builder.matcher(HttpMethod.GET, "/api/contracts/{contractId}/report");
        RequestMatcher downloadReportMatcher = builder.matcher(HttpMethod.GET, "/api/contracts/{contractId}/download/report");
        RequestMatcher downloadHighlightMatcher = builder.matcher(HttpMethod.GET, "/api/contracts/{contractId}/download/highlight");
        RequestMatcher deleteContractMatcher = builder.matcher(HttpMethod.DELETE, "/api/contracts/{contractId}");
        RequestMatcher progressMatcher = builder.matcher(HttpMethod.GET, "/api/contracts/{contractId}/progress/**");
        RequestMatcher progressTokenMatcher = builder.matcher(HttpMethod.POST, "/api/contracts/{contractId}/progress/token");
        RequestMatcher categoryScanMatcher = builder.matcher(HttpMethod.POST, "/api/contracts/{contractId}/category-scan");
        RequestMatcher toxicAnalysisMatcher = builder.matcher(HttpMethod.POST, "/api/contracts/{contractId}/toxic-analysis");
        RequestMatcher aiProgressMatcher = new OrRequestMatcher(categoryScanMatcher, toxicAnalysisMatcher);


        // 보호 대상 3개를 하나로 묶어서 필터에서 사용
        RequestMatcher protectedMatcher = new OrRequestMatcher(
            reportMatcher,
            downloadReportMatcher,
            downloadHighlightMatcher,
            deleteContractMatcher,
            progressMatcher,
            progressTokenMatcher,
            categoryScanMatcher,
            toxicAnalysisMatcher
        );

        // 토큰 헤더 검사 + Redis 유효성 확인
        var accessTokenFilter = new AccessTokenAuthenticationFilter(
                tokenRepository,
                protectedMatcher,
                progressMatcher,
                aiProgressMatcher,
                sseTokenRepository,
                aiCallbackTokenRepository,
                sseCookieName
        );

        http
            .csrf(csrf -> csrf.disable())
            .formLogin(form -> form.disable())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(basic -> basic.disable())
            // 실패 응답을 Global ResultCode으로 통일
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(authenticationEntryPoint(objectMapper))
                .accessDeniedHandler(accessDeniedHandler(objectMapper))
            )
            // 접근 토큰 필터 등록 
            .addFilterBefore(accessTokenFilter, AuthorizationFilter.class)
            .authorizeHttpRequests(auth -> auth
                // 토큰으로 보호할 엔드포인트 
                .requestMatchers(protectedMatcher).access(contractIdGuard)
                .anyRequest().permitAll()
            );

        return http.build();
    }

    // 인증 실패(401) 
    private AuthenticationEntryPoint authenticationEntryPoint(ObjectMapper objectMapper) {
        return (request, response, authException) ->
            writeError(response, objectMapper, ResultCode.UNAUTHORIZED_ACCESS);
    }

    // 인가 실패(403) 
    private AccessDeniedHandler accessDeniedHandler(ObjectMapper objectMapper) {
        return (request, response, accessDeniedException) ->
            writeError(response, objectMapper, ResultCode.UNAUTHORIZED_ACCESS);
    }

    // 공통 응답 작성
    private void writeError(HttpServletResponse response, ObjectMapper objectMapper, ResultCode resultCode) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(resultCode.getStatus().value());
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), new CommonResponse<>(resultCode));
    }
    
}
