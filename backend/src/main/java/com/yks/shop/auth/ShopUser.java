package com.yks.shop.auth;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "shop_user")
public class ShopUser extends BaseEntity {

    @Column(nullable = false, unique = true, length = 32)
    private String username;

    /** BCrypt 哈希，不明文保存 */
    @Column(nullable = false, length = 72)
    private String password;

    /** 验证码登录用。买家可空，运营账号不绑定手机号 */
    @Column(unique = true, length = 20)
    private String phone;

    @Column(nullable = false, length = 32)
    private String nickname;

    /** USER 买家，ADMIN 运营 */
    @Column(nullable = false, length = 16)
    private String role;
}
