package dev.hoi.protocol.map;

import dev.hoi.protocol.country.CountryDisplay;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class MapModePayloads {
    private static boolean registered;
    private MapModePayloads() {}
    public static synchronized void registerPayloadTypes() {
        if (registered) return;
        PayloadTypeRegistry.serverboundPlay().register(Select.TYPE, Select.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Use.TYPE, Use.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AlliedPlans.TYPE, AlliedPlans.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Allies.TYPE, Allies.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Stripes.TYPE, Stripes.CODEC);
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
    public record AlliedPlans(boolean shown) implements CustomPacketPayload {
        public static final Type<AlliedPlans> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "map_allied_plans_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AlliedPlans> CODEC = StreamCodec.of((b, p) -> b.writeBoolean(p.shown()), b -> new AlliedPlans(b.readBoolean()));
        @Override public Type<AlliedPlans> type() { return TYPE; }
    }
    public record Allies(List<String> countries) implements CustomPacketPayload {
        public Allies {
            countries = List.copyOf(countries);
            if (countries.size() > CountryDisplay.MAX_COUNTRIES || countries.stream().distinct().count() != countries.size() || !countries.stream().allMatch(tag -> tag.matches("[A-Z0-9]{3}")))
                throw new IllegalArgumentException("Invalid allies");
        }
        public static final Type<Allies> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "map_allies_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Allies> CODEC = StreamCodec.of((b, p) -> { b.writeVarInt(p.countries().size()); p.countries().forEach(tag -> b.writeUtf(tag, 3)); }, b -> {
            int count = b.readVarInt();
            if (count < 0 || count > CountryDisplay.MAX_COUNTRIES) throw new IllegalArgumentException("Invalid allies");
            var countries = new ArrayList<String>(count);
            for (int i = 0; i < count; i++) countries.add(b.readUtf(3));
            return new Allies(countries);
        });
        @Override public Type<Allies> type() { return TYPE; }
    }
    public record State(boolean strategic) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "map_mode_state_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of((b, p) -> b.writeBoolean(p.strategic()), b -> new State(b.readBoolean()));
        @Override public Type<State> type() { return TYPE; }
    }
    public record Stripes(MapAtlasScene.Page page) implements CustomPacketPayload {
        public Stripes { Objects.requireNonNull(page); }
        public static final Type<Stripes> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "map_stripes_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Stripes> CODEC = StreamCodec.of((b, p) -> MapAtlasScene.Page.CODEC.encode(b, p.page()), b -> new Stripes(MapAtlasScene.Page.CODEC.decode(b)));
        @Override public Type<Stripes> type() { return TYPE; }
    }
}
