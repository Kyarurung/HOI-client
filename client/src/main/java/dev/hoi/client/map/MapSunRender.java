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
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import java.util.Optional;

public final class MapSunRender {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder().withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS).withBindGroupLayout(BindGroupLayout.builder().withUniform("Depth", UniformType.COMBINED_IMAGE_SAMPLER).build())
            .withLocation(Identifier.parse("hoi:pipeline/sun")).withVertexShader(Identifier.parse("hoi:core/sun")).withFragmentShader(Identifier.parse("hoi:core/sun"))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)).withPrimitiveTopology(PrimitiveTopology.TRIANGLES).build();
    private static final float RADIUS = (float) Math.tan(Math.toRadians(1.6)), EDGE = .25f;
    public static void register() { RenderPipelines.register(PIPELINE); }
    static Vector4f place(Matrix4fc view, Vector3fc sun, float aspect, float night) {
        var at = view.transform(new Vector4f(sun, 0));
        if (at.w <= 0) return new Vector4f(0, 0, aspect, 0);
        float x = at.x / at.w * aspect, y = at.y / at.w, outside = Math.clamp(Math.max(Math.abs(x) - aspect, Math.abs(y) - 1) / EDGE, 0, 1);
        return new Vector4f(x, y, aspect, (1 - outside * outside * (3 - 2 * outside)) * (1 - night));
    }
    static void draw(RenderTarget target, Matrix4fc view, float focal) {
        var sun = MapSkyRender.sun();
        if (sun == null) return;
        var place = place(view, sun, (float) target.width / target.height, MapNight.amount());
        if (place.w <= 0) return;
        var values = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(), place, new Vector3f(RADIUS * focal, 0, 0), new Matrix4f());
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "HOI map sun", target.getColorTextureView(), Optional.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", values);
            pass.setUniform("Depth", target.getDepthTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.draw(3, 1, 0, 0);
        }
    }
    private MapSunRender() {}
}
