package com.yks.shop.order;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "cart_item", uniqueConstraints = {
        @UniqueConstraint(name = "uk_cart_user_sku", columnNames = {"user_id", "sku_id"})
})
public class CartItem extends BaseEntity {

    private Long userId;

    private String skuId;

    private int quantity;

    private boolean selected;
}
