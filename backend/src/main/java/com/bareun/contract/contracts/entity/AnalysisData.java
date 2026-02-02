package com.bareun.contract.contracts.entity;

import com.bareun.contract.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "항목별_분석_데이터")
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalysisData extends BaseEntity {

    @Column(name = "청크_ID")
    private UUID chunkId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "계약서_ID", nullable = false)
    private Contract contract;

    @Column(name = "문서_순서", nullable = false)
    private Integer order;

    @Column(name = "페이지_번호")
    private Integer pageNo;

    @Column(name = "원문_텍스트", columnDefinition = "TEXT", nullable = false)
    private String content;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "하이라이트_좌표", columnDefinition = "jsonb", nullable = false)
    private List<Map<String, Object>> highlightCoords;

    @Column(name = "계약_문항_조", length = 255)
    private String label;

    @Column(name = "AI_분석_결과", columnDefinition = "TEXT")
    private String aiResult;
}