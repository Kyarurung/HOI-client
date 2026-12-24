package dev.hoi.client.map;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.protocol.map.MapFogPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.Util;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Consumer;

public final class MapFogRender {
    public interface Layer { SimpleFeatureRenderPhase hoi$aboveFog(); }
    private static final Set<String> MODES = Set.of("army", "navy", "resistance", "compliance", "factions");
    private static final BindGroupLayout PICTURES = BindGroupLayout.builder().withUniform("Scene", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("Depth", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("Sight", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("Land", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("Noise", UniformType.COMBINED_IMAGE_SAMPLER).build();
    private static final RenderPipeline PIPELINE = RenderPipeline.builder().withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS).withBindGroupLayout(BindGroupLayouts.FOG).withBindGroupLayout(PICTURES)
            .withLocation(Identifier.parse("hoi:pipeline/map_fog")).withVertexShader("core/screenquad").withFragmentShader(Identifier.parse("hoi:core/map_fog"))
            .withColorTargetState(ColorTargetState.DEFAULT).withPrimitiveTopology(PrimitiveTopology.TRIANGLES).build();
    private static final Matrix4f PROJECTION = new Matrix4f();
    static MapFogSight sight;
    private static DynamicTexture shown;
    private static boolean changed, drawn, above;
    private static Levels land, noise;
    private static TextureTarget scene;
    private static final class Levels extends AbstractTexture {
        Levels(String name, List<NativeImage> images) {
            var device = RenderSystem.getDevice();
            texture = device.createTexture(name, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, images.getFirst().getWidth(), images.getFirst().getHeight(), 1, images.size());
            textureView = device.createTextureView(texture);
            for (int i = 0; i < images.size(); i++) device.createCommandEncoder().writeToTexture(texture, images.get(i), i, 0, 0, 0);
        }
    }
    record Pictures(List<NativeImage> land, List<NativeImage> noise) {
        void close() { land.forEach(NativeImage::close); noise.forEach(NativeImage::close); }
    }
    public static void register() {
        RenderPipelines.register(PIPELINE);
        MapFogPayloads.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(MapFogPayloads.Ground.TYPE, (packet, context) -> accept(packet));
        ClientPlayNetworking.registerGlobalReceiver(MapFogPayloads.Sight.TYPE, (packet, context) -> accept(packet));
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Identifier.parse("hoi:map_fog"), new SimplePreparableReloadListener<Pictures>() {
            @Override protected Pictures prepare(ResourceManager manager, ProfilerFiller profiler) { return read(manager); }
            @Override protected void apply(Pictures pictures, ResourceManager manager, ProfilerFiller profiler) { show(pictures); }
        });
    }
    static void accept(MapFogPayloads.Ground ground) { clear(); sight = new MapFogSight(ground); }
    static void accept(MapFogPayloads.Sight changes) {
        if (sight == null) return;
        sight.accept(changes); changed = true;
    }
    public static void clear() {
        sight = null; changed = drawn = false;
        if (shown != null) { shown.close(); shown = null; }
        if (scene != null) { scene.destroyBuffers(); scene = null; }
    }
    private static Pictures read(ResourceManager manager) {
        var pictures = new Pictures(new ArrayList<>(), new ArrayList<>());
        try {
            for (var picture : List.of("land", "noise")) {
                var found = manager.getResource(Identifier.parse("hoi:textures/fog/" + picture + ".png"));
                if (found.isEmpty()) { pictures.close(); return null; }
                var levels = picture.equals("land") ? pictures.land() : pictures.noise();
                try (var input = found.get().open()) { levels.add(NativeImage.read(input)); }
                while (levels.getLast().getWidth() % 2 == 0 && levels.getLast().getHeight() % 2 == 0) levels.add(half(levels.getLast()));
            }
            return pictures;
        } catch (IOException | RuntimeException error) {
            pictures.close();
            org.slf4j.LoggerFactory.getLogger(MapFogRender.class).warn("전장의 안개 그림을 불러오지 못했습니다", error);
            return null;
        }
    }
    static NativeImage half(NativeImage image) {
        var half = new NativeImage(image.getWidth() / 2, image.getHeight() / 2, false);
        for (int y = 0; y < half.getHeight(); y++) for (int x = 0; x < half.getWidth(); x++) {
            int red = 2, green = 2;
            for (int i = 0; i < 4; i++) { int color = image.getPixel(2 * x + i % 2, 2 * y + i / 2); red += color >> 16 & 255; green += color >> 8 & 255; }
            half.setPixel(x, y, 0xFF000000 | red / 4 << 16 | green / 4 << 8);
        }
        return half;
    }
    static void show(Pictures pictures) {
        if (land != null) { land.close(); noise.close(); land = noise = null; }
        if (pictures == null) return;
        land = new Levels("HOI map fog land", pictures.land()); noise = new Levels("HOI map fog noise", pictures.noise()); pictures.close();
    }
    static boolean shown(Level level) {
        return shownOver(level) && fade(height()) > 0;
    }
    private static boolean shownOver(Level level) {
        return sight != null && (changed || shown != null) && land != null && !MapModeToggle.NO_FOG.on() && ClientCampaignHud.visible() && MapCountryNameVisibility.atlas(level) && MODES.contains(MapModeHud.mode());
    }
    private static double height() { return (Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState.pos.y - sight.floor + 2) * 4; }
    static double fade(double height) { return height <= 50 ? 1 : Math.pow(Math.max(0, 400 - height) / 350, 2); }
    static double inside(double height) { return (.95 - Math.clamp((height - 100) / 250, 0, 1)) / .25; }
    static float seconds() { return (float)(Util.getNanos() % 6_666_666_666_667L / 1e9); }
    public static void projection(Matrix4fc projection) { PROJECTION.set(projection); drawn = shown(Minecraft.getInstance().level); }
    public static boolean above() { return above; }
    public static void above(Runnable drawing) {
        above = drawn;
        try { drawing.run(); } finally { above = false; }
    }
    public static RenderPass draw(RenderPass open, RenderTarget target, Consumer<RenderPass> solid) {
        if (!drawn) return open;
        open.close();
        if (changed) {
            if (shown == null) shown = new DynamicTexture("HOI map fog sight", sight.width, sight.depth, false);
            shown.getPixels().getPixelBytes().asIntBuffer().put(sight.colors()); shown.upload(); changed = false;
        }
        if (scene == null) scene = new TextureTarget("HOI map fog scene", target.width, target.height, target.getColorTexture().getFormat(), null);
        else if (scene.width != target.width || scene.height != target.height) scene.resize(target.width, target.height);
        scene.copyColorFrom(target);
        var camera = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState.pos;
        var back = new Matrix4d(PROJECTION).mul(new Matrix4d(RenderSystem.getModelViewMatrixCopy())).invert();
        var values = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(back), new Vector4f(seconds(), (float)fade(height()), (float)inside(height()), MapNight.amount()),
                new Vector3f((float)camera.x, (float)(camera.y - sight.floor), (float)camera.z), new Matrix4f());
        var samplers = RenderSystem.getSamplerCache(); var exact = samplers.getClampToEdge(FilterMode.NEAREST);
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        try (var pass = encoder.createRenderPass(() -> "HOI map fog", target.getColorTextureView(), Optional.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", values);
            pass.setUniform("Scene", scene.getColorTextureView(), exact);
            pass.setUniform("Depth", target.getDepthTextureView(), exact);
            pass.setUniform("Sight", shown.getTextureView(), samplers.getClampToEdge(FilterMode.LINEAR));
            pass.setUniform("Land", land.getTextureView(), samplers.getClampToEdge(FilterMode.LINEAR, true));
            pass.setUniform("Noise", noise.getTextureView(), samplers.getRepeat(FilterMode.LINEAR, true));
            pass.draw(3, 1, 0, 0);
        }
        var after = encoder.createRenderPass(() -> "HOI map after fog", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty());
        RenderSystem.bindDefaultUniforms(after);
        above(() -> solid.accept(after));
        return after;
    }
    private MapFogRender() {}
}
