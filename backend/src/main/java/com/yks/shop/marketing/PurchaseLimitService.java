package com.yks.shop.marketing;

import com.yks.shop.common.api.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PurchaseLimitService {

    private final PurchaseLimitRuleRepository rules;
    private final PurchaseLimitLedgerRepository ledgers;

    public PurchaseLimitService(PurchaseLimitRuleRepository rules, PurchaseLimitLedgerRepository ledgers) {
        this.rules = rules;
        this.ledgers = ledgers;
    }

    @Transactional
    public void occupy(Long userId, Long ruleId, String skuId, int quantity) {
        PurchaseLimitRule rule = rules.lockById(ruleId).orElseThrow(() -> new BizException("限购规则不存在"));
        if (!"ENABLED".equals(rule.getStatus())) {
            return;
        }
        PurchaseLimitLedger ledger = ledgers.lockByRuleIdAndUserId(ruleId, userId).orElseGet(() -> {
            PurchaseLimitLedger created = new PurchaseLimitLedger();
            created.setRuleId(ruleId);
            created.setUserId(userId);
            created.setSkuId(skuId);
            created.setOccupied(0);
            created.setConsumed(0);
            return ledgers.saveAndFlush(created);
        });
        int used = ledger.getOccupied() + ledger.getConsumed();
        if (used + quantity > rule.getLimitQty()) {
            throw new BizException("超出限购，还可购买" + Math.max(rule.getLimitQty() - used, 0) + "件");
        }
        ledger.setOccupied(ledger.getOccupied() + quantity);
    }

    @Transactional
    public void consume(Long userId, Long ruleId, int quantity) {
        PurchaseLimitLedger ledger = ledgers.lockByRuleIdAndUserId(ruleId, userId).orElse(null);
        if (ledger == null) {
            return;
        }
        ledger.setOccupied(Math.max(0, ledger.getOccupied() - quantity));
        ledger.setConsumed(ledger.getConsumed() + quantity);
    }

    @Transactional
    public void release(Long userId, Long ruleId, int quantity) {
        PurchaseLimitLedger ledger = ledgers.lockByRuleIdAndUserId(ruleId, userId).orElse(null);
        if (ledger == null) {
            return;
        }
        ledger.setOccupied(Math.max(0, ledger.getOccupied() - quantity));
    }
}
