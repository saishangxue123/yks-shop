package com.yks.shop.product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface ProductAttributeRepository extends JpaRepository<ProductAttribute, Long> {

    List<ProductAttribute> findByProductIdOrderByIdAsc(String productId);

    List<ProductAttribute> findByProductIdIn(Collection<String> productIds);

    @Modifying
    @Query("delete from ProductAttribute p where p.productId = ?1")
    void deleteByProductId(String productId);

    boolean existsByAttributeId(Long attributeId);
}
