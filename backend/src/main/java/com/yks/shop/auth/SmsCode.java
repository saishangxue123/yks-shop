package com.yks.shop.auth;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 模拟短信验证码。不调用短信网关，发送接口会把验证码返回给调用方。 */
@Getter
@Setter
@Entity
@Table(name = "sms_code")
public class SmsCode extends BaseEntity {

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(nullable = false, length = 6)
    private String code;

    @Column(nullable = false)
    private LocalDateTime expireAt;

    private int attempts;

    private boolean consumed;
}
