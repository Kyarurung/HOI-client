package dev.hoi.client.loading;

import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.map.scene.SceneRenderer;
import dev.hoi.protocol.map.MapAtlasScene;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

final class LoadingMap {
    record Chunks(int loaded, int needed, boolean compiled) {
        float progress() { return needed == 0 ? 0 : (float)loaded / needed; }
        boolean arrived() { return needed > 0 && loaded == needed; }
    }
    private static final long QUIET = 500_000_000L, SCENE = 3_000_000_000L;
    private static final Identifier PACK = Identifier.parse("hoi:textures/gui/map_modes/main_bg.png");
    private static final int FRAMES = 2;
    private static int frames;
    private static long quiet, arrival;
    private LoadingMap() {}
    static void reset() { frames = 0; quiet = arrival = 0; }
    static Chunks chunks(Minecraft client) {
        var level = client.level;
        var camera = client.gameRenderer.mainCamera();
        var frustum = camera.getCullFrustum();
        var center = client.player.chunkPosition();
        int distance = client.options.getEffectiveRenderDistance(), loaded = 0, needed = 0;
        boolean compiled = client.levelRenderer.hasRenderedAllSections();
        for (int x = center.x() - distance - 1; x <= center.x() + distance + 1; x++)
            for (int z = center.z() - distance - 1; z <= center.z() + distance + 1; z++) {
                if (!ChunkTrackingView.isInViewDistance(center.x(), center.z(), distance, x, z)) continue;
                var column = new AABB(x << 4, level.getMinY(), z << 4, (x << 4) + 16, level.getMaxY() + 1, (z << 4) + 16);
                if (!frustum.isVisible(column.inflate(16, 0, 16))) continue;
                needed++;
                if (!level.getChunkSource().hasChunk(x, z)) continue;
                loaded++;
                compiled = compiled && compiled(client, x, z, center, distance);
            }
        return new Chunks(loaded, needed, compiled);
    }
    private static boolean compiled(Minecraft client, int x, int z, ChunkPos center, int distance) {
        var level = client.level;
        var chunk = level.getChunk(x, z);
        int index = chunk.getHighestFilledSectionIndex();
        if (index < 0) return true;
        for (int nx = x - 1; nx <= x + 1; nx++)
            for (int nz = z - 1; nz <= z + 1; nz++) if (!ChunkTrackingView.isInViewDistance(center.x(), center.z(), distance, nx, nz)) return true;
        int y = SectionPos.sectionToBlockCoord(level.getSectionYFromSectionIndex(index));
        if (!client.gameRenderer.mainCamera().getCullFrustum().isVisible(new AABB(x << 4, y, z << 4, (x << 4) + 16, y + 16, (z << 4) + 16))) return true;
        return client.levelRenderer.isSectionCompiledAndVisible(new BlockPos((x << 4) + 8, y + 8, (z << 4) + 8), 0);
    }
    static boolean ready(Minecraft client, Chunks chunks, long now) {
        if (!client.getConnection().hasClientLoaded() || client.gameRenderer.mainCamera().entity() != client.player || !chunks.arrived() || !client.levelRenderer.hasRenderedAllSections()) {
            reset();
            return false;
        }
        if (quiet == 0) quiet = arrival = now;
        if (!chunks.compiled()) frames = 0;
        else frames++;
        return (frames >= FRAMES || now - quiet >= QUIET)
                && (SceneRenderer.arrived() || !MapModeHud.atlas() || !ClientPlayNetworking.canSend(MapAtlasScene.Ready.TYPE) || client.getResourceManager().getResource(PACK).isEmpty() || now - arrival >= SCENE);
    }
}
