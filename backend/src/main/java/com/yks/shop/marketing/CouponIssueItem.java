package com.yks.shop.marketing;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "mkt_coupon_issue_item")
public class CouponIssueItem extends BaseEntity {

    @Column(nullable = false)
    private Long taskId;

    @Column(nullable = false)
    private Long userId;

    /** SUCCESS / FAILED */
    @Column(nullable = false, length = 16)
    private String status;

    @Column(length = 80)
    private String failReason;

    private Long instanceId;
}
