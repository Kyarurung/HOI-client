package dev.hoi.client.map;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import java.util.Optional;

public final class MapCountryNameRender {
    public static final int EDGE_ROOM = 16;
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.TEXT_SNIPPET)
            .withLocation(Identifier.parse("hoi:pipeline/country_name"))
            .withVertexShader(Identifier.parse("hoi:core/country_name")).withFragmentShader(Identifier.parse("hoi:core/country_name"))
            .withShaderDefine("EDGE_ROOM", EDGE_ROOM).withShaderDefine("IS_SEE_THROUGH").withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(Optional.empty()).build();
    public static void register() { RenderPipelines.register(PIPELINE); }
    public static GlyphRenderTypes smooth(GlyphRenderTypes types, Identifier page) {
        if (!page.toString().startsWith("hoi:country_names/")) return types;
        var smooth = RenderType.create("hoi_country_name", RenderSetup.builder(PIPELINE).withTexture("Sampler0", page)
                .setTextureTransform(new TextureTransform("hoi_night", () -> new Matrix4f().scaling(MapNight.name()))).createRenderSetup());
        return new GlyphRenderTypes(types.normal(), smooth, types.polygonOffset(), types.guiPipeline());
    }
    public static boolean outlined(GlyphRenderTypes types) { return types.seeThrough().pipeline() == PIPELINE; }
    private MapCountryNameRender() {}
}
