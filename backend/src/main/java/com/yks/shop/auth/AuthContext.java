package com.yks.shop.auth;

public final class AuthContext {

    private static final ThreadLocal<ShopUser> HOLDER = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(ShopUser user) {
        HOLDER.set(user);
    }

    public static ShopUser get() {
        return HOLDER.get();
    }

    public static Long userId() {
        ShopUser user = HOLDER.get();
        return user == null ? null : user.getId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
