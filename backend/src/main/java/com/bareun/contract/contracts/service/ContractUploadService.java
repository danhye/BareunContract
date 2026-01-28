package com.bareun.contract.contracts.service;

import com.bareun.contract.contracts.dto.ContractUploadResponse;
import com.bareun.contract.contracts.entity.Contract;
import com.bareun.contract.contracts.repository.ContractRepository;
import com.bareun.contract.contracts.security.ContractAccessTokenGenerator;
import com.bareun.contract.contracts.security.ContractTokenRepository;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.bareun.contract.global.exception.GlobalException;
import com.bareun.contract.global.response.ResultCode;


import java.io.IOException;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class ContractUploadService {

    private final ContractRepository contractRepository;
    private final FileStorageService fileStorageService;

    private final ContractAccessTokenGenerator tokenGenerator;
    private final ContractTokenRepository tokenRepository;

    public ContractUploadResponse upload(MultipartFile file, String filename) {
        validatePdf(file);

        // contractId 생성
        UUID contractId = UUID.randomUUID();

        // 파일 저장
        String path;
       try {
            path = fileStorageService.savePdf(file, contractId);
        } catch (IOException e) {
            throw new GlobalException(ResultCode.FILE_SAVE_FAILED);
        }

        // AccessToken 생성
        String accessToken = tokenGenerator.generate();

        // AccessToken Redis 저장
        tokenRepository.save(accessToken, contractId);

        Contract contract = Contract.create(filename, path);
        contractRepository.save(contract);


        return ContractUploadResponse.from(contract,accessToken);
    }

    private void validatePdf(MultipartFile file) {
        // TODO : 다른 검증 사항 추가
        if(!Objects.equals(file.getContentType(), "application/pdf")) {
            throw new GlobalException(ResultCode.INVALID_FILE_TYPE);
}
        }
    
}

