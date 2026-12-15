package com.example.shortlink.auth;

public final class ApiKeyContext {

    private static final ThreadLocal<AuthInfo> HOLDER = new ThreadLocal<>();

    private ApiKeyContext() {
    }

    public static void set(AuthInfo authInfo) {
        HOLDER.set(authInfo);
    }

    public static AuthInfo get() {
        return HOLDER.get();
    }

    public static Long tenantId() {
        AuthInfo info = HOLDER.get();
        return info == null ? null : info.tenantId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
