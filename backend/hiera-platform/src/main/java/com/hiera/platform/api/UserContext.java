package com.hiera.platform.api;

/** Current request's user id; backed by a virtual-thread-friendly Scoped Value could be swapped in later. */
public final class UserContext {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(String userId) {
        CURRENT.set(userId);
    }

    public static String userId() {
        String userId = CURRENT.get();
        return userId == null ? "guest" : userId;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
