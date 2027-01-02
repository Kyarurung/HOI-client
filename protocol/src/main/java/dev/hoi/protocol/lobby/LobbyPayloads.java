package dev.hoi.protocol.lobby;

import dev.hoi.protocol.map.MapAtlasScene;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class LobbyPayloads {
    public static final int MAX_MEMBERS = 256, MAX_NAME = 16, MAX_REASON = 256, MAX_EXTENT = 8192;
    private static final UUID NOBODY = new UUID(0, 0);
    private static final Pattern TAG = Pattern.compile("[A-Z][A-Z0-9]{2}");
    private LobbyPayloads() {}
    public enum Order {
        READY, UNREADY, START, KICK, BAN;
        public boolean targeted() { return this == KICK || this == BAN; }
    }
    public record Member(UUID id, String name, String country, boolean ready, boolean host, boolean observer, boolean removable) {
        public Member {
            Objects.requireNonNull(id);
            if (name == null || name.isEmpty() || name.length() > MAX_NAME || country == null || !country.isEmpty() && !TAG.matcher(country).matches()
                    || ready && country.isEmpty()) throw new IllegalArgumentException("Invalid lobby member");
        }
        private void write(RegistryFriendlyByteBuf b) {
            b.writeUUID(id); b.writeUtf(name, MAX_NAME); b.writeUtf(country, 3);
            b.writeByte((ready ? 1 : 0) | (host ? 2 : 0) | (observer ? 4 : 0) | (removable ? 8 : 0));
        }
        private static Member read(RegistryFriendlyByteBuf b) {
            UUID id = b.readUUID(); String name = b.readUtf(MAX_NAME), country = b.readUtf(3); int flags = b.readUnsignedByte();
            if (flags > 15) throw new IllegalArgumentException("Invalid lobby member");
            return new Member(id, name, country, (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0, (flags & 8) != 0);
        }
    }
    public record State(boolean active, boolean startable, int width, int depth, int floor, List<Member> members) implements CustomPacketPayload {
        public static final State INACTIVE = new State(false, false, 0, 0, 0, List.of());
        public State {
            members = List.copyOf(members);
            if (members.size() > MAX_MEMBERS || width < 0 || width > MAX_EXTENT || depth < 0 || depth > MAX_EXTENT || Math.abs(floor) > MAX_EXTENT
                    || active == (width == 0 || depth == 0) || !active && (startable || !members.isEmpty()))
                throw new IllegalArgumentException("Invalid lobby state");
            var ids = new HashSet<UUID>();
            for (var member : members) if (!ids.add(member.id())) throw new IllegalArgumentException("Duplicate lobby member");
        }
        public Member member(UUID id) {
            for (var member : members) if (member.id().equals(id)) return member;
            return null;
        }
        public static final Type<State> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "lobby_state_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of((b, p) -> {
            b.writeBoolean(p.active); b.writeBoolean(p.startable); b.writeVarInt(p.width); b.writeVarInt(p.depth); b.writeInt(p.floor); b.writeVarInt(p.members.size());
            p.members.forEach(member -> member.write(b));
        }, b -> {
            boolean active = b.readBoolean(), startable = b.readBoolean(); int width = b.readVarInt(), depth = b.readVarInt(), floor = b.readInt(), size = b.readVarInt();
            if (size < 0 || size > MAX_MEMBERS) throw new IllegalArgumentException("Invalid lobby state");
            var members = new ArrayList<Member>(size);
            for (int i = 0; i < size; i++) members.add(Member.read(b));
            return new State(active, startable, width, depth, floor, members);
        });
        @Override public Type<State> type() { return TYPE; }
    }
    public record Selection(MapAtlasScene.Page page) implements CustomPacketPayload {
        public static final Type<Selection> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "lobby_selection_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Selection> CODEC = StreamCodec.of(
                (b, p) -> MapAtlasScene.Page.CODEC.encode(b, p.page), b -> new Selection(MapAtlasScene.Page.CODEC.decode(b)));
        @Override public Type<Selection> type() { return TYPE; }
    }
    public record Refusal(String reason) implements CustomPacketPayload {
        public Refusal {
            if (reason == null || reason.isBlank() || reason.length() > MAX_REASON) throw new IllegalArgumentException("Invalid lobby refusal");
        }
        public static final Type<Refusal> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "lobby_refusal_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Refusal> CODEC = StreamCodec.of(
                (b, p) -> b.writeUtf(p.reason, MAX_REASON), b -> new Refusal(b.readUtf(MAX_REASON)));
        @Override public Type<Refusal> type() { return TYPE; }
    }
    public record Request(Order order, UUID target) implements CustomPacketPayload {
        public Request {
            if (order == null || target == null || order.targeted() == target.equals(NOBODY)) throw new IllegalArgumentException("Invalid lobby request");
        }
        public Request(Order order) { this(order, NOBODY); }
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "lobby_request_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of((b, p) -> {
            b.writeEnum(p.order); if (p.order.targeted()) b.writeUUID(p.target);
        }, b -> {
            var order = b.readEnum(Order.class);
            return order.targeted() ? new Request(order, b.readUUID()) : new Request(order);
        });
        @Override public Type<Request> type() { return TYPE; }
    }
    private static boolean registered;
    public static synchronized void registerPayloadTypes() {
        if (registered) return;
        PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Selection.TYPE, Selection.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Refusal.TYPE, Refusal.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Request.TYPE, Request.CODEC);
        registered = true;
    }
}
