package com.yks.shop.marketing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CouponIssueItemRepository extends JpaRepository<CouponIssueItem, Long> {

    List<CouponIssueItem> findByTaskIdOrderByIdAsc(Long taskId);
}
