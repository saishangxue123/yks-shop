package com.yks.shop.product;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findByProductId(String productId);

    List<Product> findByProductIdIn(Collection<String> productIds);

    long countByClosedFalse();

    long countByClosedFalseAndStatus(int status);

    boolean existsByCategoryIdAndClosedFalse(Long categoryId);

    List<Product> findByClosedFalseOrderBySortNoDescIdDesc();

    @Query("""
            select p from Product p
            where p.closed = false
              and (:status is null or p.status = :status)
              and (:keyword is null or p.name like concat('%', :keyword, '%')
                   or p.productId like concat('%', :keyword, '%'))
            """)
    Page<Product> search(@Param("status") Integer status, @Param("keyword") String keyword, Pageable pageable);

    @Query("""
            select p from Product p
            where p.closed = false and p.status = 1
              and (:categoryId is null or p.categoryId = :categoryId)
              and (:keyword is null or p.name like concat('%', :keyword, '%'))
            order by p.sortNo desc, p.id desc
            """)
    List<Product> mallList(@Param("categoryId") Long categoryId, @Param("keyword") String keyword);
}
