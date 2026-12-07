package com.yks.shop.seed;

import com.yks.shop.auth.ShopUserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Component
@Order(20)
public class CatalogUpgrade implements ApplicationRunner {

    private final ShopUserRepository users;
    private final CatalogInstaller installer;

    public CatalogUpgrade(ShopUserRepository users, CatalogInstaller installer) {
        this.users = users;
        this.installer = installer;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() == 0 || installer.hasThirdLevel()) {
            return;
        }
        CatalogInstaller.Layout layout = installer.install();
        installer.bind("P1001", layout.leaves().get("马克杯"), layout.freeTemplateId(),
                Map.of("材质", "陶瓷", "容量", "350ml"), Map.of("S1001", "雾白", "S1002", "墨蓝"));
        installer.bind("P1007", layout.leaves().get("杯垫"), layout.paidTemplateId(),
                Map.of("材质", "软木"), Map.of("S1008", "圆形"));
        installer.bind("P1002", layout.leaves().get("蜡烛"), layout.paidTemplateId(),
                Map.of("燃烧时长", "28小时"), Map.of("S1003", "雪松"));
        installer.bind("P1006", layout.leaves().get("手工皂"), layout.paidTemplateId(),
                Map.of(), Map.of("S1007", "冷杉"));
        installer.bind("P1003", layout.leaves().get("托特包"), layout.paidTemplateId(),
                Map.of("材质", "亚麻"), Map.of("S1004", "原色"));
        installer.bind("P1004", layout.leaves().get("石膏摆件"), layout.freeTemplateId(),
                Map.of("工艺", "石膏"), Map.of("S1005", "小号"));
        installer.bind("P1005", layout.leaves().get("徽章"), layout.freeTemplateId(),
                Map.of(), Map.of("S1006", "黄铜"));
        installer.closeFlatCategories();
    }
}
