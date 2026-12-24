package dev.hoi.client.map;

import dev.hoi.protocol.map.MapFogPayloads;
import java.util.Arrays;
import java.util.stream.IntStream;

final class MapFogSight {
    private static final int REACH = 7, NONE = 2 * REACH + 1;
    private static final double[] DISTANCES = IntStream.range(0, NONE * NONE).mapToDouble(near -> 2 * Math.sqrt(near)).toArray();
    final int width, depth, floor;
    private final int[] regions, reliefs, values, countries, sizes, aside, near;
    private final int[][] boxes;
    private final int[] lands = new int[MapFogPayloads.MAX_COUNTRY + 1];
    MapFogSight(MapFogPayloads.Ground ground) {
        width = ground.width(); depth = ground.depth(); floor = ground.floor();
        int count = ground.reliefs().size() + 1, cell = 0;
        regions = new int[width * depth]; aside = new int[width * depth]; near = new int[width * depth];
        reliefs = new int[count]; values = new int[count]; countries = new int[count]; sizes = new int[count]; boxes = new int[count][];
        for (int i = 1; i < count; i++) reliefs[i] = ground.reliefs().get(i - 1) + 1;
        values[0] = 255; Arrays.setAll(boxes, i -> new int[]{width, depth, 0, 0});
        for (var run : ground.runs()) for (int end = cell + run.cells(); cell < end; cell++) {
            regions[cell] = run.region(); sizes[run.region()]++; grow(boxes[run.region()], cell % width, cell / width, cell % width + 1, cell / width + 1);
        }
        measure(new int[]{0, 0, width, depth});
    }
    private static void grow(int[] box, int left, int top, int right, int bottom) {
        box[0] = Math.min(box[0], left); box[1] = Math.min(box[1], top); box[2] = Math.max(box[2], right); box[3] = Math.max(box[3], bottom);
    }
    void accept(MapFogPayloads.Sight sight) {
        for (var change : sight.changes()) if (change.region() >= values.length) throw new IllegalArgumentException("Fog sight names region " + change.region());
        var moved = new int[]{width, depth, 0, 0};
        for (var change : sight.changes()) {
            int region = change.region(); values[region] = change.value();
            if (countries[region] == change.country()) continue;
            lands[countries[region]] -= sizes[region]; lands[change.country()] += sizes[region]; countries[region] = change.country();
            var box = boxes[region]; grow(moved, box[0], box[1], box[2], box[3]);
        }
        if (moved[0] < moved[2]) measure(moved);
    }
    private void measure(int[] box) {
        for (int z = box[1]; z < box[3]; z++) {
            int start = z * width;
            for (int x = 0, steps = NONE; x < width; x++) { steps = x > 0 && country(start + x) != country(start + x - 1) ? 1 : Math.min(steps + 2, NONE); aside[start + x] = steps; }
            for (int x = width - 1, steps = NONE; x >= 0; x--) { steps = x < width - 1 && country(start + x) != country(start + x + 1) ? 1 : Math.min(steps + 2, NONE); aside[start + x] = Math.min(aside[start + x], steps); }
        }
        for (int z = Math.max(0, box[1] - REACH); z < Math.min(depth, box[3] + REACH); z++)
            for (int x = Math.max(0, box[0] - REACH); x < Math.min(width, box[2] + REACH); x++) near[z * width + x] = nearest(x, z);
    }
    private int nearest(int x, int z) {
        int cell = z * width + x, country = country(cell), best = aside[cell] * aside[cell];
        for (int row = 1, down = 1; row <= REACH && down * down < best; row++, down += 2) for (int side = -1; side <= 1; side += 2) {
            if (z + side * row < 0 || z + side * row >= depth) continue;
            int other = cell + side * row * width, across = country(other) == country ? aside[other] : 0;
            best = Math.min(best, across * across + down * down);
        }
        return best;
    }
    private int country(int cell) { return countries[regions[cell]]; }
    int[] colors() {
        var spread = new double[lands.length];
        for (int i = 0; i < spread.length; i++) if (lands[i] > 0) spread[i] = 255 / (5 + (Math.clamp(lands[i] * 16.0, 300, 9000) - 300) / 8700 * 20);
        var rows = new int[width * depth]; var colors = new int[width * depth];
        for (int z = 0, cell = 0; z < depth; z++) for (int x = 0, left = values[regions[cell]], here = left; x < width; x++, cell++) {
            int right = x == width - 1 ? here : values[regions[cell + 1]];
            rows[cell] = left + 4 * here + right; left = here; here = right;
        }
        for (int z = 0, cell = 0; z < depth; z++) for (int x = 0; x < width; x++, cell++) {
            int region = regions[cell], seen = 4 * rows[cell] + rows[z == 0 ? cell : cell - width] + rows[z == depth - 1 ? cell : cell + width];
            colors[cell] = 0xFF000000 | (255 * 36 + 18 - seen) / 36 << 16 | reliefs[region] << 8 | (region == 0 ? 255 : band(near[cell], spread[countries[region]]));
        }
        return colors;
    }
    static int band(int near, double spread) {
        if (near >= NONE * NONE) return 0;
        double distance = DISTANCES[near];
        return Math.clamp((int)(distance <= 2 ? 255 - Math.floor(distance) : 253 - Math.floor((distance - 2) * spread)) - 8, 0, 255);
    }
}
