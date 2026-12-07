package com.yks.shop.product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface FreightRuleRepository extends JpaRepository<FreightRule, Long> {

    List<FreightRule> findByTemplateIdAndDeletedFalseOrderByGroupIndexAscIdAsc(Long templateId);

    List<FreightRule> findByTemplateIdInAndDeletedFalse(Collection<Long> templateIds);

    @Modifying
    @Query("delete from FreightRule r where r.templateId = ?1")
    void deleteByTemplateId(Long templateId);
}
