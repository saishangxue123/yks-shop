package com.yks.shop.common;

import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

public final class Ids {

    private static final AtomicLong SEQ = new AtomicLong(System.currentTimeMillis() % 100000);
    private static final DateTimeFormatter ORDER_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private Ids() {
    }

    public static String next(String prefix) {
        return prefix + SEQ.incrementAndGet();
    }

    public static String orderNo() {
        int suffix = ThreadLocalRandom.current().nextInt(1000, 10000);
        return "YD" + Times.nowDateTime().format(ORDER_FMT) + suffix;
    }
}
