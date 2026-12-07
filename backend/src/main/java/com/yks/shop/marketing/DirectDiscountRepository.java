package com.yks.shop.marketing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface DirectDiscountRepository extends JpaRepository<DirectDiscount, Long> {

    List<DirectDiscount> findBySkuIdInAndStatus(Collection<String> skuIds, int status);

    List<DirectDiscount> findBySkuIdAndStatus(String skuId, int status);
}
