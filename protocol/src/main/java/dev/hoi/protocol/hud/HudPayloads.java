package dev.hoi.protocol.hud;

import dev.hoi.protocol.ProtocolJsonCodec;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.country.CountryView;
import com.google.gson.Gson;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class HudPayloads {
    private static final Gson JSON = new Gson();
    private static boolean registered;
    private HudPayloads() {}
    public static synchronized void registerPayloadTypes() {
        if (registered) return;
        PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Clock.TYPE, Clock.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Selection.TYPE, Selection.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Alert.TYPE, Alert.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Region.TYPE, Region.CODEC);
        registered = true;
    }
    public record Region(String country, String region, int action) implements CustomPacketPayload {
        public static final int FOCUS = 0, PIN = 1, ACCESS = 2, SELECT = 3;
        public Region {
            CountryView.tag(country);
            if (region == null || region.isEmpty() || region.length() > 128 || action < FOCUS || action > SELECT) throw new IllegalArgumentException("Invalid alert region click");
        }
        public static final Type<Region> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "hud_region_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Region> CODEC = StreamCodec.of(
                (b,p) -> { b.writeUtf(p.country,16); b.writeUtf(p.region,128); b.writeVarInt(p.action); }, b -> new Region(b.readUtf(16),b.readUtf(128),b.readVarInt()));
        @Override public Type<Region> type() { return TYPE; }
    }
    public record Alert(String country, int index, boolean shift, String target) implements CustomPacketPayload {
        public Alert {
            CountryView.tag(country);
            if (index < 0 || index >= CountryHud.Alerts.COUNT || target.length() > 128) throw new IllegalArgumentException("Invalid alert click");
        }
        public Alert(String country, int index, boolean shift) { this(country, index, shift, ""); }
        public static final Type<Alert> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "hud_alert_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Alert> CODEC = StreamCodec.of(
                (b,p) -> { b.writeUtf(p.country,16); b.writeVarInt(p.index); b.writeBoolean(p.shift); b.writeUtf(p.target,128); }, b -> new Alert(b.readUtf(16),b.readVarInt(),b.readBoolean(),b.readUtf(128)));
        @Override public Type<Alert> type() { return TYPE; }
    }
    public record Selection(String tab, List<String> ids) implements CustomPacketPayload {
        private static final Set<String> TABS = Set.of("ARMY", "NAVY", "AIR");
        public Selection {
            ids = List.copyOf(ids);
            if (!TABS.contains(tab) || ids.isEmpty() || ids.size() > 4096 || ids.stream().anyMatch(id -> id.isEmpty() || id.length() > 256)) throw new IllegalArgumentException("Invalid alert selection");
        }
        public static final Type<Selection> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "hud_selection_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Selection> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(8), Selection::tab, ByteBufCodecs.stringUtf8(256).apply(ByteBufCodecs.list(4096)), Selection::ids, Selection::new);
        @Override public Type<Selection> type() { return TYPE; }
    }
    public record Clock(String date, String speed, boolean control) implements CustomPacketPayload {
        public Clock {
            if (date == null || date.length() > 64) throw new IllegalArgumentException("Invalid campaign clock");
            dev.hoi.protocol.ProtocolCampaignStyle.requireSpeed(speed);
        }
        public static final Type<Clock> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "hud_clock_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Clock> CODEC = StreamCodec.of(
                (b,p) -> { b.writeUtf(p.date,64); b.writeUtf(p.speed,16); b.writeBoolean(p.control); }, b -> new Clock(b.readUtf(64),b.readUtf(16),b.readBoolean()));
        @Override public Type<Clock> type() { return TYPE; }
    }
    public record State(String country, String json) implements CustomPacketPayload {
        public static final State HIDDEN = new State("", "");
        public State {
            if (country == null || json == null || json.length() > 50_000) throw new IllegalArgumentException("Invalid HUD snapshot");
            if (!country.isEmpty()) CountryView.tag(country);
            if (country.isEmpty() != json.isEmpty()) throw new IllegalArgumentException("HUD visibility mismatch");
        }
        public static final Type<State> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hoi", "hud_state_v1"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(
                (b,p) -> { b.writeUtf(p.country,16); b.writeUtf(p.json,50_000); }, b -> new State(b.readUtf(16),b.readUtf(50_000)));
        public static State of(String country, CountryHud hud) { return new State(country, JSON.toJson(hud)); }
        public CountryHud hud() {
            if (country.isEmpty()) return CountryHud.UNKNOWN;
            var hud = ProtocolJsonCodec.read(JSON, json, CountryHud.class);
            if (hud == null) throw new IllegalArgumentException("Missing HUD data");
            return hud;
        }
        @Override public Type<State> type() { return TYPE; }
    }
}
