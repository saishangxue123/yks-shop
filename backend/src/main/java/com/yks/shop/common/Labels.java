package com.yks.shop.common;

import com.yks.shop.marketing.DirectDiscount;

public final class Labels {

    public static final String NOT_ON_SALE = "未到开售时间，暂时无法下单";

    private Labels() {
    }

    public static String productStatus(int status) {
        return switch (status) {
            case 0 -> "草稿";
            case 1 -> "售卖中";
            case 2 -> "已下架";
            default -> "未知";
        };
    }

    public static String shipping(int mode) {
        return mode == 1 ? "预售" : "现货";
    }

    public static String salePhase(String phase) {
        return switch (phase) {
            case "NONE" -> "未配置";
            case "UNAPPLIED" -> "未应用";
            case "PENDING" -> "未开售";
            case "STARTED" -> "已开售";
            default -> phase;
        };
    }

    public static String stockAction(String action) {
        return switch (action) {
            case "DEDUCT" -> "下单扣减";
            case "RELEASE" -> "取消归还";
            case "ADJUST" -> "运营调整";
            default -> action;
        };
    }

    public static String orderStatus(String status) {
        return switch (status) {
            case "PENDING_PAY" -> "待支付";
            case "PAID" -> "待发货";
            case "SHIPPED" -> "已发货";
            case "COMPLETED" -> "已完成";
            case "CANCELLED" -> "已取消";
            default -> status;
        };
    }

    public static String discountPhase(DirectDiscount discount, String now) {
        if (discount.getStatus() != 1) {
            return "DISABLED";
        }
        if (now.compareTo(discount.getStartTime()) < 0) {
            return "NOT_STARTED";
        }
        if (now.compareTo(discount.getEndTime()) >= 0) {
            return "ENDED";
        }
        return "RUNNING";
    }

    public static String discountPhaseText(String phase) {
        return switch (phase) {
            case "DISABLED" -> "已失效";
            case "NOT_STARTED" -> "未开始";
            case "ENDED" -> "已结束";
            case "RUNNING" -> "进行中";
            default -> phase;
        };
    }

    public static String promotion(String type) {
        return switch (type == null ? "" : type) {
            case "NEW_USER" -> "新人券";
            case "CROWD" -> "人群灌券";
            default -> "全网公开推广";
        };
    }

    public static String issueTaskStatus(String status) {
        return switch (status == null ? "" : status) {
            case "ALL_SUCCESS" -> "全部成功";
            case "PARTIAL" -> "部分成功";
            case "ALL_FAILED" -> "全部失败";
            default -> status;
        };
    }

    public static String couponPhase(String status, String start, String end, String now) {
        if (!"ENABLED".equals(status)) {
            return "DISABLED";
        }
        if (now.compareTo(start) < 0) {
            return "NOT_STARTED";
        }
        if (now.compareTo(end) >= 0) {
            return "ENDED";
        }
        return "RUNNING";
    }
}
