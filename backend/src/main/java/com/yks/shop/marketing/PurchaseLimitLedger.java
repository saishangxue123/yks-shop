package com.yks.shop.marketing;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

/** 用户在某条限购规则下的占用与已消耗。下单占用，支付转消耗，未支付关单释放。 */
@Getter
@Setter
@Entity
@Table(name = "mkt_limit_ledger", uniqueConstraints = {
        @UniqueConstraint(name = "uk_limit_user", columnNames = {"rule_id", "user_id"})
})
public class PurchaseLimitLedger extends BaseEntity {

    private Long ruleId;

    private Long userId;

    private String skuId;

    private int occupied;

    private int consumed;
}
