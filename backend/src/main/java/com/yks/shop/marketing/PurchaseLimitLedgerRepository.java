package com.yks.shop.marketing;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PurchaseLimitLedgerRepository extends JpaRepository<PurchaseLimitLedger, Long> {

    Optional<PurchaseLimitLedger> findByRuleIdAndUserId(Long ruleId, Long userId);

    List<PurchaseLimitLedger> findByUserIdAndRuleIdIn(Long userId, Collection<Long> ruleIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from PurchaseLimitLedger l where l.ruleId = ?1 and l.userId = ?2")
    Optional<PurchaseLimitLedger> lockByRuleIdAndUserId(Long ruleId, Long userId);
}
