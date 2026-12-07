package com.yks.shop.product;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FreightTemplateRepository extends JpaRepository<FreightTemplate, Long> {

    List<FreightTemplate> findByDeletedFalseOrderByIdDesc();
}
