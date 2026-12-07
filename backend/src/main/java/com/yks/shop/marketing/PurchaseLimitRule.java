package com.yks.shop.marketing;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** SKU 人均限购。停用后新建是一条新规则，已占用件数留在旧规则上。 */
@Getter
@Setter
@Entity
@Table(name = "mkt_purchase_limit")
public class PurchaseLimitRule extends BaseEntity {

    @Column(nullable = false, length = 32)
    private String productId;

    @Column(nullable = false, length = 32)
    private String skuId;

    private int limitQty;

    /** ENABLED / DISABLED */
    @Column(nullable = false, length = 16)
    private String status;
}
