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

public final class MapSkyRender {
    private static final Identifier COLORS = Identifier.parse("hoi:fx/sky.json");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION).withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(Identifier.parse("hoi:pipeline/sky")).withVertexShader(Identifier.parse("hoi:core/sky")).withFragmentShader(Identifier.parse("hoi:core/sky"))
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1).withColorTargetState(ColorTargetState.DEFAULT).withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR).withPrimitiveTopology(PrimitiveTopology.QUADS).build();
    private static final CubeMapTexture DAY = new CubeMapTexture(Identifier.parse("hoi:textures/sky/day")), NIGHT = new CubeMapTexture(Identifier.parse("hoi:textures/sky/night"));
    private static Fog fog;
    private static Vector3fc sun;
    record Fog(Vector3fc day, Vector3fc night) {
        Vector3f at(float amount) { return day.lerp(night, amount, new Vector3f()); }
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
            var colors = saved.getAsJsonObject("fog");
            var read = new Fog(color(colors, "day"), color(colors, "night"));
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
    private static Vector3fc color(JsonObject colors, String name) {
        int value = Integer.decode(colors.get(name).getAsString());
        return new Vector3f(value >> 16 & 255, value >> 8 & 255, value & 255).div(255);
    }
    static Vector3f direction(JsonObject light) {
        double azimuth = Math.toRadians(light.get("azimuth").getAsDouble()), altitude = Math.toRadians(light.get("altitude").getAsDouble());
        return new Vector3f((float) (Math.sin(azimuth) * Math.cos(altitude)), (float) Math.sin(altitude), (float) (-Math.cos(azimuth) * Math.cos(altitude)));
    }
    static Vector3fc sun() { return sun; }
    public static boolean shown(Level level) { return fog != null && MapCountryNameVisibility.atlas(level); }
    public static Vector3fc fog(Level level) { return shown(level) ? fog.at(MapNight.amount()) : null; }
    public static boolean draw(RenderPass pass, GpuBuffer cube) {
        if (!shown(Minecraft.getInstance().level)) return false;
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        var buffer = indices.getBuffer(36);
        var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), new Vector4f(1, 1, 1, MapNight.amount()), sun == null ? new Vector3f() : new Vector3f(sun), new Matrix4f()));
        pass.setUniform("Sampler0", DAY.getTextureView(), sampler);
        pass.setUniform("Sampler1", NIGHT.getTextureView(), sampler);
        pass.setVertexBuffer(0, cube.slice());
        pass.setIndexBuffer(buffer, indices.type());
        pass.drawIndexed(36, 1, 0, 0, 0);
        return true;
    }
    private MapSkyRender() {}
}
