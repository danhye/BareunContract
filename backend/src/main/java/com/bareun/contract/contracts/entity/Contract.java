package com.bareun.contract.contracts.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.util.UUID;
import com.bareun.contract.global.entity.BaseEntity;
import com.fasterxml.jackson.databind.JsonNode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import lombok.Setter;


@Entity
@Table(name = "contract")
@Getter@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Contract extends BaseEntity {

    // 파일명
    @Column(name = "name")
    private String name;

    // 계약서 처리 상태 ((UPLOADED / ANALYZING / COMPLETED / FAILED)
    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "origin_path", nullable = false)
    private String originPath;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "analysis_result", columnDefinition = "jsonb")
    private JsonNode analysisResult;

    protected Contract(String name, String originPath) {
        this.name = name;
        this.originPath = originPath;
        this.status = "UPLOADED";
    }

    public static Contract create(String name, String originPath) {
        return new Contract(name, originPath);
    }
}
