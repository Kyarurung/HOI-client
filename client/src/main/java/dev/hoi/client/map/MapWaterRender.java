package dev.hoi.client.map;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import java.util.Optional;

public final class MapWaterRender {
    static final double SURFACE = 65 + 8 / 9.0;
    private static final BindGroupLayout PICTURES = BindGroupLayout.builder().withUniform("Scene", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("Depth", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("Day", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("Night", UniformType.COMBINED_IMAGE_SAMPLER).build();
    private static final RenderPipeline SEA = pipeline("sea").build(), RIVER = pipeline("river").withShaderDefine("RIVER").build();
    private static RenderPipeline.Builder pipeline(String name) {
        return RenderPipeline.builder().withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS).withBindGroupLayout(BindGroupLayouts.FOG).withBindGroupLayout(PICTURES)
                .withLocation(Identifier.parse("hoi:pipeline/" + name)).withVertexShader("core/screenquad").withFragmentShader(Identifier.parse("hoi:core/water"))
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)).withPrimitiveTopology(PrimitiveTopology.TRIANGLES);
    }
    public static void register() { RenderPipelines.register(SEA); RenderPipelines.register(RIVER); }
    static void sea(RenderTarget target, Matrix4fc view) { draw(target, view, SEA); }
    static void rivers(RenderTarget target, Matrix4fc view) { draw(target, view, RIVER); }
    private static void draw(RenderTarget target, Matrix4fc view, RenderPipeline pipeline) {
        var camera = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState.pos;
        if (!MapSkyRender.shown(Minecraft.getInstance().level) || camera.y <= SURFACE) return;
        var sun = MapSkyRender.sun() == null ? new Vector3f(2) : MapSkyRender.sun();
        var scene = MapEffectRender.copy(target);
        var values = RenderSystem.getDynamicUniforms().writeTransform(MapEffectRender.back(view), new Vector4f(MapFogRender.seconds(), MapNight.amount(), (float) camera.y, sun.x()),
                new Vector3f((float) camera.x, (float) camera.z, sun.z()), new Matrix4f(view));
        var samplers = RenderSystem.getSamplerCache(); var exact = samplers.getClampToEdge(FilterMode.NEAREST);
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "HOI map water reflection", target.getColorTextureView(), Optional.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", values);
            pass.setUniform("Scene", scene, exact);
            pass.setUniform("Depth", target.getDepthTextureView(), exact);
            MapSkyRender.pictures(pass, "Day", "Night");
            pass.draw(3, 1, 0, 0);
        }
    }
    private MapWaterRender() {}
}
