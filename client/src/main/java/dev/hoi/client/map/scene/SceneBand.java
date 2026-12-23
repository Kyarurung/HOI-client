package dev.hoi.client.map.scene;

import dev.hoi.protocol.map.MapAtlasScene.Box;
import dev.hoi.protocol.map.MapBorderBand;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.world.phys.Vec3;
import java.util.*;

final class SceneBand {
    private static final float HALF = MapBorderBand.THICKNESS / 2;
    private static final int VERTEX = 8, QUAD = 4 * VERTEX;
    private record BandEdge(boolean vertical, int x, int z) {}
    private final Map<BandEdge, Box> edges = new HashMap<>();
    private static BandEdge edge(Box box) {
        boolean vertical = box.sx() < box.sz();
        return new BandEdge(vertical, Math.round(vertical ? box.x() + HALF : box.x()), Math.round(vertical ? box.z() : box.z() + HALF));
    }
    boolean add(Box box) { return edges.putIfAbsent(edge(box), box) == null; }
    private Box joined(boolean vertical, int x, int z, int color) {
        var box = edges.get(new BandEdge(vertical, x, z));
        return box != null && box.color() == color ? box : null;
    }
    void append(FloatArrayList output, Box box) {
        var edge = edge(box); boolean vertical = edge.vertical();
        float low = box.y(), high = low + box.sy(), line = vertical ? edge.x() : edge.z();
        var along = new float[2][2];
        for (int end = 0; end < 2; end++) {
            int x = edge.x() + (vertical ? 0 : end), z = edge.z() + (vertical ? end : 0), inward = 1 - 2 * end;
            var ahead = joined(vertical, vertical ? x : x - 1 + end, vertical ? z - 1 + end : z, box.color());
            var plus = joined(!vertical, x, z, box.color());
            var minus = joined(!vertical, vertical ? x - 1 : x, vertical ? z : z - 1, box.color());
            int turn = (plus == null ? 0 : 1) - (minus == null ? 0 : 1);
            float inset = vertical && ahead != null && plus != null && minus != null ? HALF : 0, joint = low;
            for (int side = 0; side < 2; side++) along[end][side] = (vertical ? z : x) + inward * (inset + (2 * side - 1) * turn * HALF);
            for (var next : new Box[]{ahead, plus, minus}) if (next != null) joint = Math.max(joint, next.y() + next.sy());
            if (joint < high) quad(output, box, vertical, -inward * MapBorderBand.THICKNESS, 0, inward * (along[end][1] - along[end][0]),
                    along[end][0], joint, line - HALF, along[end][1], joint, line + HALF, along[end][1], high, line + HALF, along[end][0], high, line - HALF);
        }
        for (int side = 0; side < 2; side++) {
            float face = line + (2 * side - 1) * HALF;
            quad(output, box, vertical, 0, 0, 2 * side - 1, along[0][side], low, face, along[1][side], low, face, along[1][side], high, face, along[0][side], high, face);
        }
        quad(output, box, vertical, 0, 1, 0, along[0][0], high, line - HALF, along[0][1], high, line + HALF, along[1][1], high, line + HALF, along[1][0], high, line - HALF);
    }
    private static void quad(FloatArrayList output, Box box, boolean vertical, float normalAlong, float normalUp, float normalAcross, float... points) {
        for (int i = 0; i < points.length; i += 3) {
            output.add(vertical ? points[i + 2] : points[i]); output.add(points[i + 1]); output.add(vertical ? points[i] : points[i + 2]);
            output.add(0); output.add((points[i + 1] - box.y()) / box.sy());
            output.add(vertical ? normalAcross : normalAlong); output.add(normalUp); output.add(vertical ? normalAlong : normalAcross);
        }
    }
    static double opacity(int color, long millis) {
        double strength = .8 + .15 * Math.sin(millis * .0025);
        return Math.clamp(strength * strength * (3 - 2 * strength) * (color >>> 24) / 255 - .2, 0, 1);
    }
    static int color(int color, double opacity, float height) {
        return (int)Math.round(255 * opacity * (MapBorderBand.BOTTOM_OPACITY + (MapBorderBand.TOP_OPACITY - MapBorderBand.BOTTOM_OPACITY) * height)) << 24 | color & 0xffffff;
    }
    static void emit(SceneMesh.SceneTile tile, Vec3 camera, long millis, PoseStack.Pose pose, VertexConsumer consumer) {
        var v = tile.vertices(); double opacity = opacity(tile.color(), millis);
        for (int i = 0; i < v.length; i += QUAD) {
            if ((camera.x - v[i]) * v[i + 5] + (camera.y - v[i + 1]) * v[i + 6] + (camera.z - v[i + 2]) * v[i + 7] <= 0) continue;
            for (int j = i; j < i + QUAD; j += VERTEX) consumer.addVertex(pose, v[j], v[j + 1], v[j + 2]).setColor(color(tile.color(), opacity, v[j + 4]));
        }
    }
}
