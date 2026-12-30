package net.shiroha233.roadweaver.api;

public final class RoadWeaverApi {
    public static Object provider;
    public static Object backend() { return provider; }
    public static boolean isAvailable() { return true; }
}
