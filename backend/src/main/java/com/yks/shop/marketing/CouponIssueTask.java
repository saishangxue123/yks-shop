package com.yks.shop.marketing;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** 人群灌券的一次发放。创建后当场按名单发完。 */
@Getter
@Setter
@Entity
@Table(name = "mkt_coupon_issue_task")
public class CouponIssueTask extends BaseEntity {

    @Column(nullable = false, length = 64)
    private String name;

    @Column(nullable = false)
    private Long templateId;

    private int totalCount;

    private int successCount;

    private int failCount;

    /** ALL_SUCCESS / PARTIAL / ALL_FAILED */
    @Column(nullable = false, length = 16)
    private String status;
}
