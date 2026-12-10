package dev.hoi.protocol.map;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class MapModePayloads {
    private static boolean registered;
    private MapModePayloads() {}
    public static synchronized void registerPayloadTypes() {
        if (registered) return;
        PayloadTypeRegistry.serverboundPlay().register(Select.TYPE, Select.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Use.TYPE, Use.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
        registered = true;
    }
    public record Select(String mode) implements CustomPacketPayload {
        public Select {
            if (mode == null || mode.isEmpty() || mode.length() > 32 || !mode.chars().allMatch(c -> c >= 'a' && c <= 'z' || c == '_'))
                throw new IllegalArgumentException("Invalid map mode");
        }
        public static final Type<Select> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "map_mode_select_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Select> CODEC = StreamCodec.of((b, p) -> b.writeUtf(p.mode(), 32), b -> new Select(b.readUtf(32)));
        @Override public Type<Select> type() { return TYPE; }
    }
    public record Use() implements CustomPacketPayload {
        public static final Use INSTANCE = new Use();
        public static final Type<Use> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "map_mode_use_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Use> CODEC = StreamCodec.unit(INSTANCE);
        @Override public Type<Use> type() { return TYPE; }
    }
    public record State(boolean strategic) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "map_mode_state_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of((b, p) -> b.writeBoolean(p.strategic()), b -> new State(b.readBoolean()));
        @Override public Type<State> type() { return TYPE; }
    }
}
