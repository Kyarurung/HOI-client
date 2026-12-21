package dev.hoi.client.screen.peace;

import dev.hoi.client.map.scene.SceneMesh;
import dev.hoi.client.screen.raid.RaidSources;
import dev.hoi.protocol.map.MapAtlasScene;
import dev.hoi.protocol.peace.PeacePayloads.Area;
import dev.hoi.protocol.peace.PeacePayloads.Zone;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class PeaceAreas {
    private static final float THICKNESS = .015f;
    private final String dimension;
    private final Area area;
    private final Map<Integer, Zone> zones = new HashMap<>();
    private final Map<Integer, Optional<SceneMesh>> built = new HashMap<>();
    private Map<Integer, Integer> colors = Map.of();
    private int hovered = -1;
    PeaceAreas(String dimension, Area area) {
        this.dimension = dimension;
        this.area = area;
        for (var zone : area.zones()) zones.put(zone.place(), zone);
    }
    String conference() { return area.conference(); }
    boolean current() {
        var level = Minecraft.getInstance().level;
        return level != null && dimension.equals(level.dimension().identifier().toString());
    }
    void paint(Map<Integer, Integer> colors, int hovered) { this.colors = Map.copyOf(colors); this.hovered = hovered; }
    public Map<String, SceneMesh> meshes() {
        if (!current()) return Map.of();
        var result = new LinkedHashMap<String, SceneMesh>();
        for (int place : colors.keySet()) mesh(place).ifPresent(mesh -> result.put(String.valueOf(place), mesh));
        return result;
    }
    public int color(String key) {
        int place = Integer.parseInt(key);
        return (place == hovered ? 0xB3000000 : 0x66000000) | colors.getOrDefault(place, 0) & 0xFFFFFF;
    }
    private Optional<SceneMesh> mesh(int place) {
        return built.computeIfAbsent(place, unused -> {
            var zone = zones.get(place);
            if (zone == null || zone.runs().isEmpty()) return Optional.empty();
            var boxes = new ArrayList<MapAtlasScene.Box>();
            for (int run : zone.runs()) for (int i = 0; i < Zone.length(run); i++)
                boxes.add(new MapAtlasScene.Box(Zone.x(run) + i, area.y() + Zone.height(run), Zone.z(run), 1, THICKNESS, 1, 0, MapAtlasScene.Material.DEPLOYMENT));
            return Optional.of(RaidSources.build(dimension, boxes));
        });
    }
    Vec3 anchor(int place) {
        var zone = zones.get(place);
        return zone == null ? null : new Vec3(zone.x() + .5, area.y() + zone.height() + THICKNESS, zone.z() + .5);
    }
    int placeAt(double x, double y, int width, int height, Collection<Integer> places) {
        if (!current()) return -1;
        var camera = Minecraft.getInstance().gameRenderer.mainCamera();
        var ray = camera.getViewRotationProjectionMatrix(new org.joml.Matrix4f()).invert()
                .transformProject(new org.joml.Vector3f((float)(x / width * 2 - 1), (float)(1 - y / height * 2), 1)).normalize();
        if (Math.abs(ray.y) < .00001) return -1;
        var from = camera.position();
        double closest = Double.POSITIVE_INFINITY;
        int found = -1;
        for (int place : places) {
            var zone = zones.get(place);
            if (zone == null) continue;
            for (int run : zone.runs()) {
                double t = (area.y() + Zone.height(run) + THICKNESS - from.y) / ray.y;
                if (t < 0 || t >= closest) continue;
                double px = from.x + ray.x * t, pz = from.z + ray.z * t;
                if (px >= Zone.x(run) && px < Zone.x(run) + Zone.length(run) && pz >= Zone.z(run) && pz < Zone.z(run) + 1) { closest = t; found = place; }
            }
        }
        return found;
    }
}
