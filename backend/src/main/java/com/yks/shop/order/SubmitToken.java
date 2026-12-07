package com.yks.shop.order;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** 结算预览发出的提交号。创建订单成功后记下订单号，重复提交直接返回原订单。 */
@Getter
@Setter
@Entity
@Table(name = "submit_token")
public class SubmitToken extends BaseEntity {

    @Column(nullable = false, unique = true, length = 64)
    private String token;

    private Long userId;

    @Column(length = 32)
    private String orderNo;
}
