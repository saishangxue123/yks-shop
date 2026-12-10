package com.yks.shop.seed;

import com.yks.shop.auth.ShopUser;
import com.yks.shop.auth.ShopUserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 旧库里的明文密码改成哈希，并给两个演示买家补上手机号。 */
@Component
@Order(15)
public class AccountAuthUpgrade implements ApplicationRunner {

    public static final String DEMO_PHONE = "13800138001";
    public static final String BUYER_PHONE = "13800138002";

    private final ShopUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public AccountAuthUpgrade(ShopUserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (ShopUser user : users.findAll()) {
            String password = user.getPassword();
            if (password != null && !password.startsWith("$2")) {
                user.setPassword(passwordEncoder.encode(password));
            }
        }
        bindPhone("demo", DEMO_PHONE);
        bindPhone("buyer", BUYER_PHONE);
    }

    private void bindPhone(String username, String phone) {
        users.findByUsername(username).ifPresent(user -> {
            if (user.getPhone() != null && !user.getPhone().isBlank()) {
                return;
            }
            if (users.findByPhone(phone).isPresent()) {
                return;
            }
            user.setPhone(phone);
        });
    }
}
