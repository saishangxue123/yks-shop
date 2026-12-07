package com.yks.shop.order;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<ShopOrder, Long> {

    Optional<ShopOrder> findByOrderNo(String orderNo);

    Page<ShopOrder> findByUserId(Long userId, Pageable pageable);

    long countByStatus(String status);

    List<ShopOrder> findByCreatedAtGreaterThanEqual(LocalDateTime time);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.orderNo = ?1")
    Optional<ShopOrder> lockByOrderNo(String orderNo);

    @Query("""
            select o from ShopOrder o
            where (:status is null or o.status = :status)
              and (:orderNo is null or o.orderNo like concat('%', :orderNo, '%'))
            """)
    Page<ShopOrder> search(@Param("status") String status, @Param("orderNo") String orderNo, Pageable pageable);
}
