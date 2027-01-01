package dev.hoi.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

public final class UiGlow {
    private record Animation(int width, int height, List<int[]> frames, List<Blend> blends) {}
    private static final class Blend {
        private final Identifier id;
        private final DynamicTexture texture;
        private int shade = -1, used;
        private Blend(Identifier id, DynamicTexture texture) { this.id = id; this.texture = texture; }
    }
    private static final int LONGEST_STEP = 250;
    private static final Map<String, Double> STEPPED = Map.of("commander/commands/nv_training_anim_strip", 7.0, "commander/commands/active_battleplan_anim", 24.0,
            "commander/commands/exercise_icon_anim_strip", 7.0, "commander/commands/exercise_icon_anim_strip_big", 7.0, "doctrine/gfx_techtree_line_down_currently_researching", 12.0,
            "decision/icon/gfx_chi_test_of_will_category_anim", 3.0, "decision/icon/gfx_chi_test_of_will_blank_animated", 8.0);
    private static final Map<String, Double> BLENDED = Map.ofEntries(Map.entry("commander/commands/lg_select_group_btn", 1.0), Map.entry("commander/commands/lg_select_group_marshal_btn", 1.0),
            Map.entry("commander/commands/air_base_create_new_glow", 2.0), Map.entry("commander/commands/btn_yellow_glow", 1.0),
            Map.entry("commander/commands/give_role_leader_strip", 1.0), Map.entry("commander/commands/leader_details_icon_available_trait", 1.0),
            Map.entry("agency/operations/gfx_group_add_operative_anim", 1.0), Map.entry("agency/operations/gfx_operative_activity_captured_alert", 1.0));
    private static final Map<String, Animation> ANIMATIONS = new HashMap<>();
    private static final Map<String, long[]> CLOCKS = new HashMap<>();
    private static GuiGraphicsExtractor canvas;
    private static long now, held = -1;
    private static int turn;
    private UiGlow() {}
    public static void clear() {
        ANIMATIONS.values().forEach(animation -> animation.blends().forEach(blend -> Minecraft.getInstance().getTextureManager().release(blend.id)));
        ANIMATIONS.clear(); CLOCKS.clear(); canvas = null; now = turn = 0;
    }
    public static void hold(long millis) { held = millis; }
    public static long clock() { return held < 0 ? Util.getMillis() : held; }
    public static long shown(String key) { return CLOCKS.containsKey(key) ? CLOCKS.get(key)[1] : 0; }
    public static int frames(String path) { return animation(path).frames().size(); }
    public static void draw(GuiGraphicsExtractor g, String key, String path, float x, float y, float w, float h) { draw(g, key, path, 1, x, y, w, h, 0xFFFFFFFF); }
    public static void draw(GuiGraphicsExtractor g, String key, String path, double fps, float x, float y, float w, float h, int tint) {
        begin(g);
        long[] clock = CLOCKS.computeIfAbsent(key, ignored -> new long[]{now, 0});
        clock[1] += Math.min(now - clock[0], LONGEST_STEP);
        clock[0] = now;
        int frames = frames(path);
        if (frames > 0) still(g, path, (held < 0 ? clock[1] : held) * fps / 1000 % frames, x, y, w, h, tint);
    }
    public static void still(GuiGraphicsExtractor g, String path, double phase, float x, float y, float w, float h) {
        begin(g);
        still(g, path, phase, x, y, w, h, 0xFFFFFFFF);
    }
    private static void still(GuiGraphicsExtractor g, String path, double phase, float x, float y, float w, float h, int tint) {
        var animation = animation(path);
        if (animation.frames().isEmpty()) return;
        var id = blend(path, animation, phase);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(w / animation.width(), h / animation.height());
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0, 0, animation.width(), animation.height(), animation.width(), animation.height(), animation.width(), animation.height(), tint);
        g.pose().popMatrix();
    }
    private static void begin(GuiGraphicsExtractor g) { if (g != canvas) { canvas = g; now = Util.getMillis(); turn++; } }
    public static String step(String path, double fps) { return path + "/frame_" + (long)(clock() * fps / 1000) % Math.max(1, frames(path)); }
    static Identifier moving(GuiGraphicsExtractor g, String path, Identifier still) {
        String strip = path.endsWith("/frame_0") ? path.substring(0, path.length() - 8) : path;
        Double fps = STEPPED.get(strip);
        if (fps != null) return frames(strip) == 0 ? still : Identifier.fromNamespaceAndPath("hoi", "textures/gui/" + step(strip, fps) + ".png");
        fps = BLENDED.get(strip);
        if (fps == null || frames(strip) == 0) return still;
        begin(g);
        return blend(strip, animation(strip), clock() * fps / 1000 % frames(strip));
    }
    public static int blendTexel(int from, int to, int step) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8)
            out |= ((from >>> shift & 0xFF) * (255 - step) + (to >>> shift & 0xFF) * step + 127) / 255 << shift;
        return out;
    }
    private static Identifier blend(String path, Animation animation, double phase) {
        int from = (int)phase, step = (int)Math.round((phase - from) * 255), shade = from << 8 | step;
        Blend blend = null;
        for (var each : animation.blends()) {
            if (each.shade == shade) { blend = each; break; }
            if (each.used != turn) blend = each;
        }
        if (blend == null) {
            var id = Identifier.fromNamespaceAndPath("hoi", "glow/" + path + "/" + animation.blends().size());
            blend = new Blend(id, new DynamicTexture(id::getPath, animation.width(), animation.height(), false));
            Minecraft.getInstance().getTextureManager().register(id, blend.texture);
            animation.blends().add(blend);
        }
        blend.used = turn;
        if (blend.shade == shade) return blend.id;
        int[] first = animation.frames().get(from), second = animation.frames().get((from + 1) % animation.frames().size());
        var pixels = blend.texture.getPixels();
        for (int i = 0; i < first.length; i++) pixels.setPixel(i % animation.width(), i / animation.width(), blendTexel(first[i], second[i], step));
        blend.texture.upload();
        blend.shade = shade;
        return blend.id;
    }
    private static Animation animation(String path) { return ANIMATIONS.computeIfAbsent(path, UiGlow::load); }
    private static Animation load(String path) {
        var frames = new ArrayList<int[]>();
        int width = 0, height = 0;
        while (true) {
            var resource = Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("hoi", "textures/gui/" + path + "/frame_" + frames.size() + ".png"));
            if (resource.isEmpty()) return new Animation(width, height, frames, new ArrayList<>());
            try (var input = resource.get().open(); var image = NativeImage.read(input)) {
                if (!frames.isEmpty() && (image.getWidth() != width || image.getHeight() != height)) throw new IOException("Glow frames differ in size: " + path);
                width = image.getWidth(); height = image.getHeight();
                frames.add(image.getPixels());
            } catch (IOException failure) {
                return new Animation(0, 0, List.of(), List.of());
            }
        }
    }
}
