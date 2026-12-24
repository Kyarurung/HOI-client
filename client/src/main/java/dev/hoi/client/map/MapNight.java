package dev.hoi.client.map;

public final class MapNight {
    private static float amount;
    public static float amount() { return amount; }
    static void set(float value) { amount = value; }
    private MapNight() {}
}
