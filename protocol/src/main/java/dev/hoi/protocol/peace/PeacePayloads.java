package dev.hoi.protocol.peace;

import com.google.gson.Gson;
import dev.hoi.protocol.ProtocolJsonCodec;
import dev.hoi.protocol.peace.PeaceView.*;
import java.util.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class PeacePayloads {
    private static final Gson JSON = new Gson();
    public static final int MAX_JSON = 1_000_000, MAX_DEMANDS = 1024, MAX_RUNS = 200_000;
    private static boolean registered;
    private PeacePayloads() {}
    public enum Action { VIEW, SUBMIT, LEAVE, LOCATE }
    public record Request(Action action, String conference, int turn, List<String> values, List<Demand> demands) implements CustomPacketPayload {
        public Request {
            Objects.requireNonNull(action); PeaceView.checkText(conference, 128); values = List.copyOf(values); demands = List.copyOf(demands);
            if (turn < 1 || values.size() > 3 || demands.size() > MAX_DEMANDS || action != Action.SUBMIT && !demands.isEmpty()
                    || demands.stream().mapToInt(Demand::place).distinct().count() != demands.size()) throw new IllegalArgumentException("Invalid peace request");
            values.forEach(value -> PeaceView.checkText(value, 64));
        }
        public static final Type<Request> TYPE = new Type<>(Identifier.parse("hoi:peace_request_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of((b, p) -> {
            b.writeEnum(p.action); b.writeUtf(p.conference, 128); b.writeVarInt(p.turn);
            b.writeVarInt(p.values.size()); p.values.forEach(value -> b.writeUtf(value, 64));
            b.writeVarInt(p.demands.size());
            for (var demand : p.demands) {
                int extras = 0; for (var extra : demand.extras()) extras |= 1 << extra.ordinal();
                b.writeEnum(demand.kind()); b.writeVarInt(demand.place()); b.writeUtf(demand.target(), 3); b.writeByte(extras);
            }
        }, b -> {
            var action = b.readEnum(Action.class); String conference = b.readUtf(128); int turn = b.readVarInt();
            int size = count(b.readVarInt(), 3); var values = new ArrayList<String>(size); for (int i = 0; i < size; i++) values.add(b.readUtf(64));
            size = count(b.readVarInt(), MAX_DEMANDS); var demands = new ArrayList<Demand>(size);
            for (int i = 0; i < size; i++) {
                var kind = b.readEnum(Kind.class); int place = b.readVarInt(); String target = b.readUtf(3); int flags = b.readUnsignedByte(); var extras = EnumSet.noneOf(Extra.class);
                for (var extra : Extra.values()) if ((flags & 1 << extra.ordinal()) != 0) extras.add(extra);
                demands.add(new Demand(kind, place, target, extras));
            }
            return new Request(action, conference, turn, values, demands);
        });
        @Override public Type<Request> type() { return TYPE; }
    }
    public record Response(String json) implements CustomPacketPayload {
        public static final Response ENDED = new Response("");
        public Response { PeaceView.checkText(json, MAX_JSON); }
        public static final Type<Response> TYPE = new Type<>(Identifier.parse("hoi:peace_response_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Response> CODEC = StreamCodec.of((b, p) -> b.writeUtf(p.json, MAX_JSON), b -> new Response(b.readUtf(MAX_JSON)));
        public static Response of(PeaceView view) { return new Response(JSON.toJson(view)); }
        public PeaceView view() { return json.isEmpty() ? null : ProtocolJsonCodec.read(JSON, json, PeaceView.class); }
        @Override public Type<Response> type() { return TYPE; }
    }
    public record Zone(int place, int x, int z, int height, List<Integer> runs) {
        public static final int LENGTH = 256, HEIGHT = 16;
        public Zone {
            runs = List.copyOf(runs);
            if (place < 0 || place >= PeaceView.MAX_PLACES || x < 0 || x >= 1024 || z < 0 || z >= 1024 || height < 0 || height >= HEIGHT) throw new IllegalArgumentException("Invalid peace zone");
        }
        public static int run(int x, int z, int length, int height) {
            if (x < 0 || x >= 1024 || z < 0 || z >= 1024 || length < 1 || length > LENGTH || height < 0 || height >= HEIGHT) throw new IllegalArgumentException("Invalid peace zone run");
            return x << 22 | z << 12 | length - 1 << 4 | height;
        }
        public static int x(int run) { return run >>> 22; }
        public static int z(int run) { return run >>> 12 & 1023; }
        public static int length(int run) { return (run >>> 4 & 255) + 1; }
        public static int height(int run) { return run & 15; }
    }
    public record Area(String conference, float y, List<Zone> zones) implements CustomPacketPayload {
        public Area {
            PeaceView.checkText(conference, 128); zones = List.copyOf(zones);
            if (!Float.isFinite(y) || zones.size() > PeaceView.MAX_PLACES || zones.stream().mapToInt(zone -> zone.runs().size()).sum() > MAX_RUNS
                    || zones.stream().mapToInt(Zone::place).distinct().count() != zones.size()) throw new IllegalArgumentException("Invalid peace area");
        }
        public static final Type<Area> TYPE = new Type<>(Identifier.parse("hoi:peace_area_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Area> CODEC = StreamCodec.of((b, p) -> {
            b.writeUtf(p.conference, 128); b.writeFloat(p.y); b.writeVarInt(p.zones.size());
            for (var zone : p.zones) {
                b.writeVarInt(zone.place); b.writeShort(zone.x); b.writeShort(zone.z); b.writeByte(zone.height); b.writeVarInt(zone.runs.size()); zone.runs.forEach(b::writeInt);
            }
        }, b -> {
            String conference = b.readUtf(128); float y = b.readFloat(); int size = count(b.readVarInt(), PeaceView.MAX_PLACES), total = 0; var zones = new ArrayList<Zone>(size);
            for (int i = 0; i < size; i++) {
                int place = b.readVarInt(), x = b.readShort(), z = b.readShort(), height = b.readByte(), length = count(b.readVarInt(), MAX_RUNS - total); total += length;
                var runs = new ArrayList<Integer>(length); for (int j = 0; j < length; j++) runs.add(b.readInt());
                zones.add(new Zone(place, x, z, height, runs));
            }
            return new Area(conference, y, zones);
        });
        @Override public Type<Area> type() { return TYPE; }
    }
    private static int count(int size, int limit) {
        if (size < 0 || size > limit) throw new IllegalArgumentException("Too many peace entries");
        return size;
    }
    public static synchronized void registerPayloadTypes() {
        if (registered) return;
        PayloadTypeRegistry.serverboundPlay().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.clientboundPlay().registerLarge(Response.TYPE, Response.CODEC, MAX_JSON * 3 + 16);
        PayloadTypeRegistry.clientboundPlay().register(Area.TYPE, Area.CODEC);
        registered = true;
    }
}
