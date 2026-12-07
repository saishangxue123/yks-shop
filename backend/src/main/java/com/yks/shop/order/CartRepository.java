package com.yks.shop.order;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CartRepository extends JpaRepository<CartItem, Long> {

    List<CartItem> findByUserIdOrderByIdDesc(Long userId);

    Optional<CartItem> findByUserIdAndSkuId(Long userId, String skuId);

    Optional<CartItem> findByIdAndUserId(Long id, Long userId);

    void deleteByUserIdAndSkuIdIn(Long userId, java.util.Collection<String> skuIds);
}
