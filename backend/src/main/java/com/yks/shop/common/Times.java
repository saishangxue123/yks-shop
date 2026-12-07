package com.yks.shop.common;

import com.yks.shop.common.api.BizException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class Times {

    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    public static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Times() {
    }

    public static LocalDateTime nowDateTime() {
        return LocalDateTime.now(ZONE);
    }

    public static String now() {
        return nowDateTime().format(FMT);
    }

    public static String plusDays(int days) {
        return nowDateTime().plusDays(days).format(FMT);
    }

    public static String format(LocalDateTime time) {
        return time == null ? null : time.format(FMT);
    }

    public static LocalDateTime parse(String text) {
        if (text == null || text.isBlank()) {
            throw new BizException("时间格式应为 yyyy-MM-dd HH:mm:ss");
        }
        try {
            return LocalDateTime.parse(text.trim(), FMT);
        } catch (DateTimeParseException ex) {
            throw new BizException("时间格式应为 yyyy-MM-dd HH:mm:ss");
        }
    }

    public static String normalize(String text) {
        return parse(text).format(FMT);
    }

    public static boolean afterNow(String text) {
        return text != null && text.compareTo(now()) > 0;
    }

    public static Long epoch(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return parse(text).atZone(ZONE).toInstant().toEpochMilli();
    }

    /**
     * 开售阶段按当前时间现算，不写进商品状态。
     * NONE 未配置，UNAPPLIED 未上架，PENDING 未开售，STARTED 已开售。
     */
    public static String salePhase(String saleStartTime, int productStatus) {
        if (saleStartTime == null || saleStartTime.isBlank()) {
            return "NONE";
        }
        if (productStatus != 1) {
            return "UNAPPLIED";
        }
        if (saleStartTime.compareTo(now()) > 0) {
            return "PENDING";
        }
        return "STARTED";
    }

    public static boolean pendingSale(String saleStartTime, int productStatus) {
        return "PENDING".equals(salePhase(saleStartTime, productStatus));
    }
}
