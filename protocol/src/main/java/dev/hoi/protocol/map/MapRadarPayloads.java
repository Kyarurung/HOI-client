package dev.hoi.protocol.map;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class MapRadarPayloads {
    public static final int MAX_STATIONS = 2048, MAX_STATE = 999_999;
    private static boolean registered;
    private MapRadarPayloads() {}
    public static synchronized void registerPayloadTypes() {
        if (registered) return;
        PayloadTypeRegistry.serverboundPlay().register(Hover.TYPE, Hover.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Stations.TYPE, Stations.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Tooltip.TYPE, Tooltip.CODEC);
        registered = true;
    }
    public record Station(int state, float x, float y, float z, float centerX, float centerZ, float radius, boolean own) {
        public Station {
            if (state < 1 || state > MAX_STATE || !near(x) || !near(y) || !near(z) || !near(centerX) || !near(centerZ) || !(radius > 0 && radius <= 8192))
                throw new IllegalArgumentException("Invalid radar station");
        }
        private static boolean near(float value) { return Math.abs(value) <= 65536; }
        private static final StreamCodec<RegistryFriendlyByteBuf, Station> CODEC = StreamCodec.of((b, s) -> {
            b.writeVarInt(s.state()); b.writeFloat(s.x()); b.writeFloat(s.y()); b.writeFloat(s.z());
            b.writeFloat(s.centerX()); b.writeFloat(s.centerZ()); b.writeFloat(s.radius()); b.writeBoolean(s.own());
        }, b -> new Station(b.readVarInt(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readBoolean()));
    }
    public record Stations(String dimension, List<Station> stations) implements CustomPacketPayload {
        public Stations {
            if (dimension == null || dimension.isEmpty() || dimension.length() > 128 || stations.size() > MAX_STATIONS
                    || stations.stream().mapToInt(Station::state).distinct().count() != stations.size()) throw new IllegalArgumentException("Invalid radar stations");
            stations = List.copyOf(stations);
        }
        public static final Type<Stations> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "map_radar_stations_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Stations> CODEC = StreamCodec.of((b, p) -> {
            b.writeUtf(p.dimension(), 128); b.writeVarInt(p.stations().size());
            for (var station : p.stations()) Station.CODEC.encode(b, station);
        }, b -> {
            String dimension = b.readUtf(128); int count = b.readVarInt();
            if (count < 0 || count > MAX_STATIONS) throw new IllegalArgumentException("Too many radar stations");
            var stations = new ArrayList<Station>(count);
            for (int i = 0; i < count; i++) stations.add(Station.CODEC.decode(b));
            return new Stations(dimension, stations);
        });
        @Override public Type<Stations> type() { return TYPE; }
    }
    public record Hover(int state) implements CustomPacketPayload {
        public Hover { if (state < 0 || state > MAX_STATE) throw new IllegalArgumentException("Invalid radar hover"); }
        public static final Type<Hover> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "map_radar_hover_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hover> CODEC = StreamCodec.of((b, p) -> b.writeVarInt(p.state()), b -> new Hover(b.readVarInt()));
        @Override public Type<Hover> type() { return TYPE; }
    }
    public record Tooltip(int state, String text, String delayed) implements CustomPacketPayload {
        public Tooltip {
            text = text == null ? "" : text; delayed = delayed == null ? "" : delayed;
            if (state < 0 || state > MAX_STATE || text.length() > 4000 || delayed.length() > 4000) throw new IllegalArgumentException("Invalid radar tooltip");
        }
        public static final Type<Tooltip> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "map_radar_tooltip_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Tooltip> CODEC = StreamCodec.of((b, p) -> {
            b.writeVarInt(p.state()); b.writeUtf(p.text(), 4000); b.writeUtf(p.delayed(), 4000);
        }, b -> new Tooltip(b.readVarInt(), b.readUtf(4000), b.readUtf(4000)));
        @Override public Type<Tooltip> type() { return TYPE; }
    }
}
