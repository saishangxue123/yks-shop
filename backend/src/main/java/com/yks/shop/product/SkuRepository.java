package com.yks.shop.product;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SkuRepository extends JpaRepository<Sku, Long> {

    Optional<Sku> findBySkuId(String skuId);

    List<Sku> findBySkuIdIn(Collection<String> skuIds);

    List<Sku> findByProductIdInAndClosedFalse(Collection<String> productIds);

    List<Sku> findByProductIdOrderByIdAsc(String productId);

    List<Sku> findByClosedFalseOrderByIdDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sku s where s.skuId = ?1")
    Optional<Sku> lockBySkuId(String skuId);
}
