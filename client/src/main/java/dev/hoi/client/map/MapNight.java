package dev.hoi.client.map;

import dev.hoi.client.ClientCampaignHud;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import org.joml.Vector3f;

public final class MapNight {
    public static final float GROUND = .2f, MODEL = 1;
    public static final int GROUND_LIGHT = 15728640, MODEL_LIGHT = 15728656;
    private static float amount;
    private static long drawn;
    public static float amount() { return amount; }
    static void set(float value) { amount = value; drawn = Util.getNanos(); }
    public static boolean advance() {
        float before = amount;
        set(step(before, MapModeToggle.NIGHT.on() && ClientCampaignHud.visible() ? 1 : 0, (Util.getNanos() - drawn) / 1e9f));
        return amount != before;
    }
    static float step(float from, float to, float seconds) {
        float next = from + (to - from) * Math.clamp(seconds * 12, .001f, 1);
        return Math.abs(to - next) < .002f ? to : next;
    }
    static Vector3f shade(Vector3f color, float glow) {
        var day = power(color, 2.2);
        var night = day.lerp(new Vector3f(.8f, .925f, 1.05f).mul(day.dot(.4f, .3f, .05f)), .8f * glow * glow * glow, new Vector3f()).mul(.5f);
        return power(day.lerp(night, .85f * amount), 1 / 2.2);
    }
    private static Vector3f power(Vector3f color, double by) { return new Vector3f((float) Math.pow(color.x, by), (float) Math.pow(color.y, by), (float) Math.pow(color.z, by)); }
    static float name() { return (float) Math.pow(1 - .35f * amount, 1 / 2.2); }
    public static int shade(int color, float glow) {
        return amount == 0 ? color : ARGB.color(ARGB.alpha(color), ARGB.colorFromVector3f(shade(ARGB.vector3fFromRGB24(color), glow)));
    }
    private MapNight() {}
}
