package dev.hoi.client.map;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.CubeMapTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import java.io.IOException;
import java.util.List;

public final class MapSkyRender {
    private static final Identifier COLORS = Identifier.parse("hoi:fx/sky.json");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION).withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(Identifier.parse("hoi:pipeline/sky")).withVertexShader(Identifier.parse("hoi:core/sky")).withFragmentShader(Identifier.parse("hoi:core/sky"))
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1).withColorTargetState(ColorTargetState.DEFAULT).withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR).withPrimitiveTopology(PrimitiveTopology.QUADS).build();
    private static final CubeMapTexture DAY = new CubeMapTexture(Identifier.parse("hoi:textures/sky/day")), NIGHT = new CubeMapTexture(Identifier.parse("hoi:textures/sky/night"));
    static final int LAND = 66;
    private static Fog fog;
    private static Vector3fc sun;
    record Fog(List<Vector3f> day, List<Vector3f> night) {
        Vector3f at(float amount, double height, double distance) {
            float below = (float) (Math.atan(Math.clamp(height / distance, 0, 1)) / (Math.PI / 4));
            return at(day, below).lerp(at(night, below), amount);
        }
        private static Vector3f at(List<Vector3f> colors, float below) {
            float place = below * (colors.size() - 1);
            int from = Math.min((int) place, colors.size() - 2);
            return colors.get(from).lerp(colors.get(from + 1), place - from, new Vector3f());
        }
    }
    record Pictures(Fog fog, Vector3fc sun, TextureContents day, TextureContents night) {}
    public static void register() {
        RenderPipelines.register(PIPELINE);
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Identifier.parse("hoi:sky"), new SimplePreparableReloadListener<Pictures>() {
            @Override protected Pictures prepare(ResourceManager manager, ProfilerFiller profiler) { return read(manager); }
            @Override protected void apply(Pictures pictures, ResourceManager manager, ProfilerFiller profiler) { show(pictures); }
        });
    }
    static Pictures read(ResourceManager manager) {
        var found = manager.getResource(COLORS);
        if (found.isEmpty()) return null;
        TextureContents day = null;
        try (var reader = found.get().openAsReader()) {
            var saved = JsonParser.parseReader(reader).getAsJsonObject();
            var fog = saved.getAsJsonObject("fog");
            var read = new Fog(colors(fog, "day"), colors(fog, "night"));
            var sun = saved.has("sun") ? direction(saved.getAsJsonObject("sun")) : null;
            day = DAY.loadContents(manager);
            return new Pictures(read, sun, day, NIGHT.loadContents(manager));
        } catch (IOException | RuntimeException error) {
            if (day != null) day.close();
            org.slf4j.LoggerFactory.getLogger(MapSkyRender.class).warn("지도 하늘 그림을 불러오지 못했습니다", error);
            return null;
        }
    }
    static void show(Pictures pictures) {
        fog = pictures == null ? null : pictures.fog(); sun = pictures == null ? null : pictures.sun();
        if (fog == null) { DAY.close(); NIGHT.close(); return; }
        DAY.apply(pictures.day()); NIGHT.apply(pictures.night());
    }
    private static List<Vector3f> colors(JsonObject fog, String name) {
        var colors = fog.getAsJsonArray(name).asList().stream().map(row -> {
            int value = Integer.decode(row.getAsString());
            return new Vector3f(value >> 16 & 255, value >> 8 & 255, value & 255).div(255);
        }).toList();
        if (colors.size() < 2) throw new IllegalArgumentException("sky fog " + name);
        return colors;
    }
    static Vector3f direction(JsonObject light) {
        double azimuth = Math.toRadians(light.get("azimuth").getAsDouble()), altitude = Math.toRadians(light.get("altitude").getAsDouble());
        return new Vector3f((float) (Math.sin(azimuth) * Math.cos(altitude)), (float) Math.sin(altitude), (float) (-Math.cos(azimuth) * Math.cos(altitude)));
    }
    static Vector3fc sun() { return sun; }
    static void pictures(RenderPass pass, String day, String night) {
        var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        pass.setUniform(day, DAY.getTextureView(), sampler);
        pass.setUniform(night, NIGHT.getTextureView(), sampler);
    }
    public static boolean shown(Level level) { return fog != null && MapCountryNameVisibility.atlas(level); }
    public static Vector3fc fog(Level level, double height, int chunks) { return shown(level) ? fog.at(MapNight.amount(), height - LAND, chunks * 16) : null; }
    public static boolean draw(RenderPass pass, GpuBuffer cube) {
        if (!shown(Minecraft.getInstance().level)) return false;
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        var buffer = indices.getBuffer(36);
        pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), new Vector4f(1, 1, 1, MapNight.amount()), new Vector3f(), new Matrix4f()));
        pictures(pass, "Sampler0", "Sampler1");
        pass.setVertexBuffer(0, cube.slice());
        pass.setIndexBuffer(buffer, indices.type());
        pass.drawIndexed(36, 1, 0, 0, 0);
        return true;
    }
    private MapSkyRender() {}
}
