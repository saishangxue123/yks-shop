package com.yks.shop.product;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * 库存变更明细。正数是增加，负数是扣减。
 */
@Getter
@Setter
@Entity
@Table(name = "pd_stock_log")
public class StockLog extends BaseEntity {

    @Column(nullable = false, length = 32)
    private String skuId;

    @Column(nullable = false, length = 32)
    private String productId;

    /** 正数增加，负数扣减 */
    private int changeQty;

    private int stockBefore;

    private int stockAfter;

    /** DEDUCT 下单扣减 / RELEASE 取消归还 / ADJUST 运营调整 */
    @Column(nullable = false, length = 16)
    private String orderAction;

    @Column(length = 32)
    private String bizNo;

    @Column(length = 80)
    private String remark;
}
