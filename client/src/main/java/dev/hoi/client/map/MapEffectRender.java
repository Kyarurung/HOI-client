package dev.hoi.client.map;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Consumer;

public final class MapEffectRender {
    public interface Layer { SimpleFeatureRenderPhase hoi$aboveEffects(); }
    private static final Matrix4f PROJECTION = new Matrix4f(), VIEW = new Matrix4f();
    private static boolean drawn, above;
    private static TextureTarget scene;
    public static void projection(Matrix4fc projection) { PROJECTION.set(projection); drawn = MapCountryNameVisibility.atlas(Minecraft.getInstance().level); }
    public static boolean drawn() { return drawn; }
    public static boolean above() { return above; }
    public static void above(Runnable drawing) {
        above = drawn;
        try { drawing.run(); } finally { above = false; }
    }
    public static void clear() {
        if (scene != null) { scene.destroyBuffers(); scene = null; }
    }
    static GpuTextureView copy(RenderTarget target) {
        if (scene == null) scene = new TextureTarget("HOI map scene", target.width, target.height, target.getColorTexture().getFormat(), null);
        else if (scene.width != target.width || scene.height != target.height) scene.resize(target.width, target.height);
        scene.copyColorFrom(target);
        return scene.getColorTextureView();
    }
    static Matrix4f back(Matrix4fc view) { return new Matrix4f(new Matrix4d(view).invert()); }
    public static RenderPass draw(RenderPass open, RenderTarget target, Consumer<RenderPass> water, Consumer<RenderPass> solid) {
        if (!drawn) return open;
        open.close();
        var view = VIEW.set(PROJECTION).mul(RenderSystem.getModelViewMatrixCopy());
        MapWaterRender.rivers(target, view);
        MapFogRender.draw(target, view);
        MapEdgeRender.draw(target, view);
        try (var pass = open(target, "HOI map water")) { water.accept(pass); }
        MapWaterRender.sea(target, view);
        MapEdgeRender.draw(target, view);
        MapSunRender.draw(target, view, PROJECTION.m11());
        var after = open(target, "HOI map above effects");
        above(() -> solid.accept(after));
        return after;
    }
    public static void blasts(RenderTarget target) {
        if (drawn) MapBlastRender.draw(target, VIEW, PROJECTION.m11()); else MapBlastRender.clear();
    }
    private static RenderPass open(RenderTarget target, String name) {
        var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> name, target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty());
        RenderSystem.bindDefaultUniforms(pass);
        return pass;
    }
    private MapEffectRender() {}
}
