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
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import java.util.Optional;

public final class MapEdgeRender {
    private static final int CHUNKS = 5, FADE = 12;
    private static final double TALLEST = 71.5;
    private static final RenderPipeline PIPELINE = RenderPipeline.builder().withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayout.builder().withUniform("Depth", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("Day", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("Night", UniformType.COMBINED_IMAGE_SAMPLER).build())
            .withLocation(Identifier.parse("hoi:pipeline/edge")).withVertexShader("core/screenquad").withFragmentShader(Identifier.parse("hoi:core/edge"))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)).withPrimitiveTopology(PrimitiveTopology.TRIANGLES).build();
    public static void register() { RenderPipelines.register(PIPELINE); }
    static void draw(RenderTarget target, Matrix4fc view) {
        var client = Minecraft.getInstance();
        var from = client.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.pos;
        if (!MapSkyRender.shown(client.level) || from.y <= MapSkyRender.LAND) return;
        var inChunk = new Vector3f((float) Mth.positiveModulo(from.x, 16) - 8, 0, (float) Mth.positiveModulo(from.z, 16) - 8);
        var values = RenderSystem.getDynamicUniforms().writeTransform(MapEffectRender.back(view), new Vector4f(Math.min(client.options.getEffectiveRenderDistance(), CHUNKS), FADE, (float) (TALLEST - from.y), MapNight.amount()), inChunk, new Matrix4f());
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "HOI map land edge", target.getColorTextureView(), Optional.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            pass.setUniform("DynamicTransforms", values);
            pass.setUniform("Depth", target.getDepthTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            MapSkyRender.pictures(pass, "Day", "Night");
            pass.draw(3, 1, 0, 0);
        }
    }
    private MapEdgeRender() {}
}
