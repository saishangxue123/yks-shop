package com.yks.shop.seed;

import com.yks.shop.auth.ShopUser;
import com.yks.shop.auth.ShopUserRepository;
import com.yks.shop.common.Money;
import com.yks.shop.common.Times;
import com.yks.shop.marketing.CouponInstance;
import com.yks.shop.marketing.CouponInstanceRepository;
import com.yks.shop.marketing.CouponTemplate;
import com.yks.shop.marketing.CouponTemplateRepository;
import com.yks.shop.marketing.DirectDiscount;
import com.yks.shop.marketing.DirectDiscountRepository;
import com.yks.shop.marketing.PurchaseLimitRule;
import com.yks.shop.marketing.PurchaseLimitRuleRepository;
import com.yks.shop.order.OrderLine;
import com.yks.shop.order.OrderLineRepository;
import com.yks.shop.order.OrderRepository;
import com.yks.shop.order.ShopOrder;
import com.yks.shop.product.Product;
import com.yks.shop.product.ProductRepository;
import com.yks.shop.product.Sku;
import com.yks.shop.product.SkuRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Component
@Order(10)
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final ShopUserRepository users;
    private final ProductRepository products;
    private final SkuRepository skus;
    private final CouponTemplateRepository templates;
    private final CouponInstanceRepository instances;
    private final DirectDiscountRepository discounts;
    private final PurchaseLimitRuleRepository limits;
    private final OrderRepository orders;
    private final OrderLineRepository lines;
    private final CatalogInstaller installer;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(ShopUserRepository users,
                          ProductRepository products,
                          SkuRepository skus,
                          CouponTemplateRepository templates,
                          CouponInstanceRepository instances,
                          DirectDiscountRepository discounts,
                          PurchaseLimitRuleRepository limits,
                          OrderRepository orders,
                          OrderLineRepository lines,
                          CatalogInstaller installer,
                          PasswordEncoder passwordEncoder) {
        this.users = users;
        this.products = products;
        this.skus = skus;
        this.templates = templates;
        this.instances = instances;
        this.discounts = discounts;
        this.limits = limits;
        this.orders = orders;
        this.lines = lines;
        this.installer = installer;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            log.info("演示数据已存在。商城 http://localhost:5174  运营平台 http://localhost:5173");
            return;
        }
        ShopUser demo = user("demo", "demo123", "演示买家", "USER", AccountAuthUpgrade.DEMO_PHONE);
        user("buyer", "buyer123", "体验买家", "USER", AccountAuthUpgrade.BUYER_PHONE);
        user("admin", "admin123", "运营同学", "ADMIN", null);

        CatalogInstaller.Layout layout = installer.install();

        product("P1001", "雾白陶瓷马克杯", "手作感雾面釉，350ml。雾白规格正在直降，墨蓝维持原价。",
                "口径 8cm，高 9.5cm。可微波，不可明火。买满 3 只雾白可叠满减券。",
                layout.leaves().get("马克杯"), 1, 2, "#d7c4b0", "杯", 90, null, "89.00");
        sku("S1001", "P1001", "雾白", "89.00", 40);
        sku("S1002", "P1001", "墨蓝", "89.00", 12);

        product("P1002", "雪松香薰蜡烛", "大豆蜡，冷杉和雪松。燃烧大约 28 小时。",
                "适合晚上点一支。演示订单已经买走 1 件，库存是扣过之后的数量。",
                layout.leaves().get("蜡烛"), 1, 2, "#c5d2c6", "烛", 60, null, "128.00");
        sku("S1003", "P1002", "雪松", "128.00", 29);

        product("P1003", "亚麻托特包", "原色亚麻，内袋可以放 13 寸电脑。每人限购 2 件。",
                "限购按用户和 SKU 累计。下单占用额度，支付后变成已消耗，未支付取消会释放。",
                layout.leaves().get("托特包"), 1, 2, "#e3d3b8", "包", 70, null, "159.00");
        sku("S1004", "P1003", "原色", "159.00", 20);

        String pending = Times.plusDays(2);
        product("P1004", "迷你石膏摆件", "开售前可以看、可以加购，不能提交订单。",
                "开售时间到了之后自动可买，不需要定时任务去改商品状态。",
                layout.leaves().get("石膏摆件"), 1, 2, "#d9d2e4", "摆", 80, pending, "99.00");
        sku("S1005", "P1004", "小号", "99.00", 50);

        product("P1005", "黄铜小徽章", "已经到开售时间，并且正在直降。",
                "开售和直降是两件独立的事，可以只配其中一个。",
                layout.leaves().get("徽章"), 1, 2, "#e6cbb8", "章", 50, Times.plusDays(-1), "39.00");
        sku("S1006", "P1005", "黄铜", "39.00", 8);

        product("P1006", "冷杉手工皂", "草稿，商城不展示。",
                "运营可以在商品列表里把它上架。",
                layout.leaves().get("手工皂"), 0, 2, "#efe4cf", "皂", 0, null, "36.00");
        sku("S1007", "P1006", "冷杉", "36.00", 10);

        product("P1007", "软木杯垫", "已下架，商城不展示。",
                "下架商品不能加购，也不能下单。",
                layout.leaves().get("杯垫"), 2, 2, "#d5ddd6", "垫", 0, null, "19.00");
        sku("S1008", "P1007", "圆形", "19.00", 5);

        installer.bind("P1001", layout.leaves().get("马克杯"), layout.freeTemplateId(),
                java.util.Map.of("材质", "陶瓷", "容量", "350ml"), java.util.Map.of("S1001", "雾白", "S1002", "墨蓝"));
        installer.bind("P1002", layout.leaves().get("蜡烛"), layout.paidTemplateId(),
                java.util.Map.of("燃烧时长", "28小时"), java.util.Map.of("S1003", "雪松"));
        installer.bind("P1003", layout.leaves().get("托特包"), layout.paidTemplateId(),
                java.util.Map.of("材质", "亚麻"), java.util.Map.of("S1004", "原色"));
        installer.bind("P1004", layout.leaves().get("石膏摆件"), layout.freeTemplateId(),
                java.util.Map.of("工艺", "石膏"), java.util.Map.of("S1005", "小号"));
        installer.bind("P1005", layout.leaves().get("徽章"), layout.freeTemplateId(),
                java.util.Map.of(), java.util.Map.of("S1006", "黄铜"));
        installer.bind("P1006", layout.leaves().get("手工皂"), layout.paidTemplateId(),
                java.util.Map.of(), java.util.Map.of("S1007", "冷杉"));
        installer.bind("P1007", layout.leaves().get("杯垫"), layout.paidTemplateId(),
                java.util.Map.of("材质", "软木"), java.util.Map.of("S1008", "圆形"));

        discount("春日杯盏直降", "P1001", "S1001", "69.00");
        discount("徽章开售直降", "P1005", "S1006", "29.00");
        limit("P1003", "S1004", 2);
        limit("P1004", "S1005", 1);

        CouponTemplate fullCut = coupon("全场满减券", "AMOUNT", "199", "30", null, "ALL", "", 100, 1);
        coupon("杯盏九折券", "PERCENT", "0", null, 90, "PRODUCT", "P1001", 100, 0);
        coupon("周末满减券", "AMOUNT", "99", "20", null, "ALL", "", 100, 0);
        CouponInstance owned = new CouponInstance();
        owned.setTemplateId(fullCut.getId());
        owned.setUserId(demo.getId());
        owned.setStatus("UNUSED");
        instances.save(owned);

        ShopOrder order = new ShopOrder();
        order.setOrderNo("YD202612070001");
        order.setUserId(demo.getId());
        order.setStatus("PAID");
        order.setGoodsAmount(money("128"));
        order.setCouponDiscount(Money.ZERO);
        order.setPayAmount(money("128"));
        order.setReceiverName("演示买家");
        order.setReceiverPhone("13800000000");
        order.setAddress("北京市海淀区演示路 1 号");
        order.setRemark("演示订单");
        order.setPaidAt(Times.nowDateTime());
        orders.save(order);
        OrderLine line = new OrderLine();
        line.setOrderNo(order.getOrderNo());
        line.setProductId("P1002");
        line.setProductName("雪松香薰蜡烛");
        line.setSkuId("S1003");
        line.setSpec("单规格");
        line.setQuantity(1);
        line.setOriginPrice(money("128"));
        line.setDealPrice(money("128"));
        line.setLineAmount(money("128"));
        line.setCouponShare(Money.ZERO);
        lines.save(line);

        log.info("演示数据已写入。买家 demo / demo123（{}），buyer / buyer123（{}）；运营 admin / admin123",
                AccountAuthUpgrade.DEMO_PHONE, AccountAuthUpgrade.BUYER_PHONE);
        log.info("商城 http://localhost:5174  运营平台 http://localhost:5173  接口 http://localhost:8080");
    }

    private ShopUser user(String username, String password, String nickname, String role, String phone) {
        ShopUser user = new ShopUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setPhone(phone);
        user.setNickname(nickname);
        user.setRole(role);
        return users.save(user);
    }

    private void product(String productId, String name, String description, String detail, Long categoryId,
                         int status, int shippingMode, String tone, String label, int sortNo, String saleStart, String price) {
        Product product = new Product();
        product.setProductId(productId);
        product.setName(name);
        product.setDescription(description);
        product.setDetail(detail);
        product.setCategoryId(categoryId);
        product.setProductType(3);
        product.setStatus(status);
        product.setShippingMode(shippingMode);
        product.setCoverTone(tone);
        product.setCoverLabel(label);
        product.setSortNo(sortNo);
        product.setSaleStartTime(saleStart);
        product.setPrice(money(price));
        product.setClosed(false);
        products.save(product);
    }

    private void sku(String skuId, String productId, String spec, String price, int stock) {
        Sku sku = new Sku();
        sku.setSkuId(skuId);
        sku.setProductId(productId);
        sku.setSpec(spec);
        sku.setPrice(money(price));
        sku.setStock(stock);
        sku.setClosed(false);
        skus.save(sku);
    }

    private void discount(String name, String productId, String skuId, String price) {
        DirectDiscount discount = new DirectDiscount();
        discount.setName(name);
        discount.setProductId(productId);
        discount.setSkuId(skuId);
        discount.setDiscountPrice(money(price));
        discount.setStartTime(Times.plusDays(-1));
        discount.setEndTime(Times.plusDays(7));
        discount.setStatus(1);
        discounts.save(discount);
    }

    private void limit(String productId, String skuId, int qty) {
        PurchaseLimitRule rule = new PurchaseLimitRule();
        rule.setProductId(productId);
        rule.setSkuId(skuId);
        rule.setLimitQty(qty);
        rule.setStatus("ENABLED");
        limits.save(rule);
    }

    private CouponTemplate coupon(String name, String type, String threshold, String amount, Integer rate,
                                  String scope, String productIds, int stock, int issued) {
        CouponTemplate template = new CouponTemplate();
        template.setName(name);
        template.setCouponType(type);
        template.setThresholdAmount(money(threshold));
        template.setDiscountAmount(amount == null ? Money.ZERO : money(amount));
        template.setDiscountRate(rate);
        template.setScopeType(scope);
        template.setScopeProductIds(productIds);
        template.setStartTime(Times.plusDays(-1));
        template.setEndTime(Times.plusDays(30));
        template.setTotalStock(stock);
        template.setIssuedCount(issued);
        template.setPerUserLimit(1);
        template.setStatus("ENABLED");
        template.setPromotionType("PUBLIC");
        return templates.save(template);
    }

    private BigDecimal money(String value) {
        return Money.scale(new BigDecimal(value));
    }
}
