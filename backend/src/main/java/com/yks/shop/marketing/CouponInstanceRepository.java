package com.yks.shop.marketing;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CouponInstanceRepository extends JpaRepository<CouponInstance, Long> {

    List<CouponInstance> findByUserIdOrderByIdDesc(Long userId);

    List<CouponInstance> findByUserIdAndStatus(Long userId, String status);

    long countByTemplateIdAndUserId(Long templateId, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CouponInstance c where c.id = ?1")
    Optional<CouponInstance> lockById(Long id);
}
