package com.yks.shop.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShopUserRepository extends JpaRepository<ShopUser, Long> {

    Optional<ShopUser> findByUsername(String username);

    Optional<ShopUser> findByPhone(String phone);

    java.util.List<ShopUser> findByRoleOrderByIdAsc(String role);
}
