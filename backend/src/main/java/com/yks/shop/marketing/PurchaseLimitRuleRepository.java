package com.yks.shop.marketing;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PurchaseLimitRuleRepository extends JpaRepository<PurchaseLimitRule, Long> {

    List<PurchaseLimitRule> findBySkuIdInAndStatus(Collection<String> skuIds, String status);

    boolean existsBySkuIdAndStatus(String skuId, String status);

    Optional<PurchaseLimitRule> findBySkuIdAndStatus(String skuId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from PurchaseLimitRule r where r.id = ?1")
    Optional<PurchaseLimitRule> lockById(Long id);
}
