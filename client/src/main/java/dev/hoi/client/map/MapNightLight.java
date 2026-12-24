package dev.hoi.client.map;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import java.util.Optional;

public final class MapNightLight {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder().withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(Identifier.parse("hoi:pipeline/night_light")).withVertexShader("core/screenquad").withFragmentShader(Identifier.parse("hoi:core/night_light"))
            .withColorTargetState(new ColorTargetState(new BlendFunction(BlendFactor.DST_COLOR, BlendFactor.ZERO))).withPrimitiveTopology(PrimitiveTopology.TRIANGLES).build();
    public static void register() { RenderPipelines.register(PIPELINE); }
    public static void draw(GpuTextureView light) {
        if (MapNight.amount() == 0 || !MapCountryNameVisibility.atlas(Minecraft.getInstance().level)) return;
        var colors = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(), new Vector4f(MapNight.shade(new Vector3f(1), MapNight.GROUND), 1),
                MapNight.shade(new Vector3f(1), MapNight.MODEL), new Matrix4f());
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "HOI map night", light, Optional.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            pass.setUniform("DynamicTransforms", colors);
            pass.draw(3, 1, 0, 0);
        }
    }
    private MapNightLight() {}
}
