package dev.hoi.protocol.map;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class MapFogPayloads {
    public static final int MAX_SIDE = 1024, MAX_REGIONS = 16_384, MAX_RELIEF = 15, MAX_COUNTRY = 4096;
    private static boolean registered;
    private MapFogPayloads() {}
    public static synchronized void registerPayloadTypes() {
        if (registered) return;
        PayloadTypeRegistry.clientboundPlay().register(Ground.TYPE, Ground.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Sight.TYPE, Sight.CODEC);
        registered = true;
    }
    public record Run(int region, int cells) {}
    public record Ground(int width, int depth, int floor, List<Integer> reliefs, List<Run> runs) implements CustomPacketPayload {
        public Ground {
            size(width, depth, reliefs.size());
            if (Math.abs(floor) > 2048 || reliefs.stream().anyMatch(relief -> relief < 0 || relief > MAX_RELIEF)) throw new IllegalArgumentException("Invalid fog ground");
            long cells = 0;
            for (var run : runs) {
                if (run.region() < 0 || run.region() > reliefs.size() || run.cells() < 1 || run.cells() > width * depth) throw new IllegalArgumentException("Invalid fog ground run");
                cells += run.cells();
            }
            if (cells != width * depth) throw new IllegalArgumentException("Fog ground covers " + cells + " cells");
            reliefs = List.copyOf(reliefs); runs = List.copyOf(runs);
        }
        private static void size(int width, int depth, int regions) {
            if (width < 1 || width > MAX_SIDE || depth < 1 || depth > MAX_SIDE || regions < 0 || regions > MAX_REGIONS) throw new IllegalArgumentException("Invalid fog ground size");
        }
        public static final Type<Ground> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "map_fog_ground_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ground> CODEC = StreamCodec.of((b, p) -> {
            b.writeVarInt(p.width()); b.writeVarInt(p.depth()); b.writeInt(p.floor()); b.writeVarInt(p.reliefs().size());
            for (int relief : p.reliefs()) b.writeByte(relief);
            for (var run : p.runs()) { b.writeVarInt(run.region()); b.writeVarInt(run.cells()); }
        }, b -> {
            int width = b.readVarInt(), depth = b.readVarInt(), floor = b.readInt(), regions = b.readVarInt();
            size(width, depth, regions);
            var reliefs = new ArrayList<Integer>(regions); for (int i = 0; i < regions; i++) reliefs.add((int) b.readUnsignedByte());
            var runs = new ArrayList<Run>();
            for (int left = width * depth; left > 0; ) {
                var run = new Run(b.readVarInt(), b.readVarInt());
                if (run.cells() < 1 || run.cells() > left) throw new IllegalArgumentException("Invalid fog ground run");
                runs.add(run); left -= run.cells();
            }
            return new Ground(width, depth, floor, reliefs, runs);
        });
        @Override public Type<Ground> type() { return TYPE; }
    }
    public record Change(int region, int value, int country) {
        public Change {
            if (region < 1 || region > MAX_REGIONS || value < 0 || value > 255 || country < 1 || country > MAX_COUNTRY) throw new IllegalArgumentException("Invalid fog change");
        }
    }
    public record Sight(List<Change> changes) implements CustomPacketPayload {
        public Sight {
            if (changes.isEmpty() || changes.size() > MAX_REGIONS || changes.stream().mapToInt(Change::region).distinct().count() != changes.size()) throw new IllegalArgumentException("Invalid fog sight");
            changes = List.copyOf(changes);
        }
        public static final Type<Sight> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "map_fog_sight_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sight> CODEC = StreamCodec.of((b, p) -> {
            b.writeVarInt(p.changes().size());
            for (var change : p.changes()) { b.writeVarInt(change.region()); b.writeByte(change.value()); b.writeVarInt(change.country()); }
        }, b -> {
            int count = b.readVarInt();
            if (count < 1 || count > MAX_REGIONS) throw new IllegalArgumentException("Too many fog changes");
            var changes = new ArrayList<Change>(count);
            for (int i = 0; i < count; i++) changes.add(new Change(b.readVarInt(), b.readUnsignedByte(), b.readVarInt()));
            return new Sight(changes);
        });
        @Override public Type<Sight> type() { return TYPE; }
    }
}
