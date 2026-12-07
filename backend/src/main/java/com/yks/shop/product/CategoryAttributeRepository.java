package com.yks.shop.product;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CategoryAttributeRepository extends JpaRepository<CategoryAttribute, Long> {

    List<CategoryAttribute> findByCategoryIdAndClosedFalseOrderBySortNoAscIdAsc(Long categoryId);

    List<CategoryAttribute> findByCategoryIdInAndClosedFalseOrderBySortNoAscIdAsc(List<Long> categoryIds);
}
