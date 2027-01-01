package dev.hoi.client.map;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class MapBlastRender {
    private static final Identifier TABLE = Identifier.parse("hoi:fx/nuclear_blast.json");
    private static final int MOST = 16, QUIET = 30, LATE = 3;
    private static final int SIZE = size();
    private static final RenderPipeline PIPELINE = RenderPipeline.builder().withBindGroupLayout(BindGroupLayout.builder().withUniform("Blasts", UniformType.UNIFORM_BUFFER)
                    .withUniform("Scene", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("Depth", UniformType.COMBINED_IMAGE_SAMPLER).build())
            .withLocation(Identifier.parse("hoi:pipeline/blast")).withVertexShader(Identifier.parse("hoi:core/blast")).withFragmentShader(Identifier.parse("hoi:core/blast"))
            .withColorTargetState(ColorTargetState.DEFAULT).withPrimitiveTopology(PrimitiveTopology.TRIANGLES).build();
    private static final List<Blast> BLASTS = new ArrayList<>();
    private static Table table;
    private static Blast flash;
    private static int lit = -QUIET;
    private static boolean twice;
    private static GpuBuffer buffer;
    record Frame(int start, int end) {}
    record Table(Map<Identifier, Frame> frames, float size) {}
    static final class Blast {
        final Display display;
        final float size;
        private Frame frame;
        private float start;
        Blast(Display display, float size) { this.display = display; this.size = size; }
        void show(Frame shown, int tick) {
            if (frame == null || shown.start() < frame.start()) start = tick - shown.start();
            else if (Math.abs(tick - start - shown.start()) > LATE) start = tick - Math.max(shown.start(), age(tick));
            frame = shown;
        }
        float age(float tick) { return Math.clamp(tick - start, 0, frame.end() + LATE); }
    }
    record Look(float light, float flash, float dazzle, float shock, float ring, float cloud, float heat, float dust, float height) {
        static Look at(float seconds, boolean twice) {
            float light = Math.max(twice && seconds < .12f ? (float) Math.sin(Math.PI * seconds / .12) : 0, pulse((seconds - .1f) / .42f) * (1 - step(3.8f, 4.8f, seconds)));
            float shock = 22 * (float) Math.pow(seconds / 5, .6);
            return new Look(light, step(.25f, 1, light), step(.5f, .9f, seconds) * (1 - step(1.2f, 3, seconds)), shock, step(.05f, .3f, seconds) * (1 - step(1.5f, 4.6f, seconds)),
                    step(.8f, 1.3f, seconds) * (1 - step(1.5f, 2.6f, seconds)), step(.2f, .8f, seconds) * (1 - step(2.5f, 4.8f, seconds)), step(1.2f, 2.6f, seconds) * (1 - step(3.2f, 4.9f, seconds)), 1.5f + 5.5f * (float) Math.pow(seconds / 5, .8));
        }
        private static float pulse(float time) { return time <= 0 ? 0 : 2 * time * time / (1 + time * time * time * time); }
        private static float step(float from, float to, float value) {
            float part = Math.clamp((value - from) / (to - from), 0, 1);
            return part * part * (3 - 2 * part);
        }
    }
    static final class Seen {
        final Blast blast;
        final float age, x, y, z, strength;
        Seen(Blast blast, Matrix4fc view, Vec3 camera, float part) {
            this.blast = blast; age = blast.age(blast.display.tickCount + part);
            var from = blast.display.position().subtract(camera);
            x = (float) from.x; y = (float) from.y; z = (float) from.z;
            strength = reach(view.transform(new Vector4f(x, y + Look.at(age / 20, false).height() * blast.size, z, 1)).w, (float) from.length());
        }
        float strength() { return strength; }
        static float reach(float ahead, float away) { return (.3f + .7f * Look.step(-.2f, .6f, ahead / Math.max(away, 1))) / (1 + away * away / 14400); }
    }
    private static int size() {
        var size = new Std140SizeCalculator().putMat4f().putMat4f().putVec4().putVec4();
        for (int i = 0; i < MOST * 3; i++) size.putVec4();
        return size.get();
    }
    public static void register() {
        RenderPipelines.register(PIPELINE);
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Identifier.parse("hoi:blast"), (ResourceManagerReloadListener) manager -> table = read(manager));
    }
    static Table read(ResourceManager manager) {
        var found = manager.getResource(TABLE);
        if (found.isEmpty()) return null;
        try (var reader = found.get().openAsReader()) {
            var saved = JsonParser.parseReader(reader).getAsJsonObject();
            var frames = new HashMap<Identifier, Frame>();
            for (var row : saved.getAsJsonArray("frames")) {
                var frame = row.getAsJsonObject();
                frames.put(Identifier.parse(frame.get("modelId").getAsString()), new Frame(frame.get("startTick").getAsInt(), frame.get("endTickExclusive").getAsInt()));
            }
            return new Table(frames, saved.get("scale").getAsFloat());
        } catch (IOException | RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger(MapBlastRender.class).warn("핵폭발 시간표를 불러오지 못했습니다", error);
            return null;
        }
    }
    public static void shown(Display display, ItemStack stack) {
        var model = table == null ? null : stack.get(DataComponents.ITEM_MODEL);
        var frame = model == null ? null : table.frames().get(model);
        if (frame == null) return;
        var blast = BLASTS.stream().filter(known -> known.display == display).findFirst().orElse(null);
        if (blast == null) BLASTS.add(blast = new Blast(display, table.size() / 12));
        blast.show(frame, display.tickCount);
    }
    static void draw(RenderTarget target, Matrix4fc view, float focal) {
        var client = Minecraft.getInstance();
        BLASTS.removeIf(blast -> blast.display.isRemoved() || blast.display.level() != client.level);
        if (!BLASTS.contains(flash)) flash = null;
        if (BLASTS.isEmpty() || client.player == null) return;
        var state = client.gameRenderer.gameRenderState().levelRenderState;
        var all = BLASTS.stream().map(blast -> new Seen(blast, view, state.cameraRenderState.pos, state.worldPartialTicks)).sorted(Comparator.comparingDouble(Seen::strength).reversed()).toList();
        boolean free = Math.abs(client.player.tickCount - lit) >= QUIET, calm = client.options.hideLightningFlash().get();
        double held = all.stream().filter(one -> one.blast == flash).mapToDouble(Seen::strength).findFirst().orElse(0);
        var next = all.stream().filter(one -> one.age < LATE).findFirst();
        if (next.isPresent() && (free || twice && next.get().strength > held * 1.5)) {
            flash = next.get().blast;
            lit = client.player.tickCount;
            twice = free;
        }
        var seen = all.stream().sorted(Comparator.comparing(one -> one.blast != flash)).limit(MOST).toList();
        var looks = seen.stream().map(one -> Look.at(one.age / 20, twice && !calm && one.blast == flash)).toList();
        float white = calm || flash == null ? 0 : seen.getFirst().strength;
        if (buffer == null) buffer = RenderSystem.getDevice().createBuffer(() -> "HOI map blasts", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SIZE);
        try (var stack = MemoryStack.stackPush()) {
            var data = Std140Builder.onStack(stack, SIZE).putMat4f(MapEffectRender.back(view)).putMat4f(view)
                    .putVec4(MapFogRender.seconds(), focal, client.options.screenEffectScale().get().floatValue(), MapNight.amount())
                    .putVec4(looks.getFirst().flash() * white, looks.getFirst().dazzle() * white, 0, seen.size());
            for (var one : seen) data.putVec4(one.x, one.y, one.z, one.blast.size);
            for (int i = seen.size(); i < MOST; i++) data.putVec4(0, 0, 0, 0);
            for (var look : looks) data.putVec4(look.light(), look.shock(), look.ring(), look.cloud());
            for (int i = seen.size(); i < MOST; i++) data.putVec4(0, 0, 0, 0);
            for (var look : looks) data.putVec4(look.heat(), look.dust(), look.height(), 0);
            for (int i = seen.size(); i < MOST; i++) data.putVec4(0, 0, 0, 0);
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), data.get());
        }
        var scene = MapEffectRender.copy(target);
        var samplers = RenderSystem.getSamplerCache();
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "HOI map blast", target.getColorTextureView(), Optional.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            pass.setUniform("Blasts", buffer);
            pass.setUniform("Scene", scene, samplers.getClampToEdge(FilterMode.LINEAR));
            pass.setUniform("Depth", target.getDepthTextureView(), samplers.getClampToEdge(FilterMode.NEAREST));
            pass.draw(3, 1, 0, 0);
        }
    }
    public static void clear() { BLASTS.clear(); flash = null; }
    private MapBlastRender() {}
}
