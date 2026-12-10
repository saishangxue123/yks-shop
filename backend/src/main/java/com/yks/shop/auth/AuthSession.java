package com.yks.shop.auth;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 一次登录。访问令牌过期后，用同一行里的刷新令牌换成新的一对。 */
@Getter
@Setter
@Entity
@Table(name = "auth_session")
public class AuthSession extends BaseEntity {

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, unique = true, length = 64)
    private String accessToken;

    @Column(nullable = false, unique = true, length = 64)
    private String refreshToken;

    @Column(nullable = false)
    private LocalDateTime accessExpireAt;

    @Column(nullable = false)
    private LocalDateTime refreshExpireAt;

    /** mall 或 admin，刷新时必须对上，避免两个入口串用 */
    @Column(nullable = false, length = 16)
    private String portal;
}
