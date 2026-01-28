package com.bareun.contract.contracts.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.util.UUID;
import com.bareun.contract.global.entity.BaseEntity;
import lombok.Setter;


@Entity
@Table(name = "contract")
@Getter@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Contract extends BaseEntity {

    @Column(name = "name")
    private String name;

    // 계약서 처리 상태 ((UPLOADED / ANALYZING / COMPLETED / FAILED)
    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "origin_path", nullable = false)
    private String originPath;

    protected Contract(String name, String originPath) {
        this.name = name;
        this.originPath = originPath;
        this.status = "UPLOADED";
    }

    public static Contract create(String name, String originPath) {
        return new Contract(name, originPath);
    }
}
