package dev.hoi.client.loading;

import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.map.MapModePayloads;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.networking.v1.FabricServerConfigurationPacketListenerImpl;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;

final class LoadingServerChecks {
    static final List<String> asked = new CopyOnWriteArrayList<>();
    static volatile boolean ignored, held;
    private record Held() implements ConfigurationTask {
        private static final Type TYPE = new Type("hoi-test:held");
        @Override public void start(Consumer<Packet<?>> sender) {}
        @Override public Type type() { return TYPE; }
    }
    private LoadingServerChecks() {}
    static ResourceKey<Level> key(String mode) { return ResourceKey.create(Registries.DIMENSION, Identifier.parse("hoi:atlas_" + mode + "_test")); }
    static void register() {
        asked.clear();
        ignored = false;
        ServerPlayNetworking.unregisterGlobalReceiver(MapModePayloads.Select.TYPE.id());
        ServerPlayNetworking.registerGlobalReceiver(MapModePayloads.Select.TYPE, (packet, context) -> {
            asked.add(packet.mode());
            if (!ignored) move(context.player(), packet.mode());
        });
    }
    static void holding() { ServerConfigurationConnectionEvents.CONFIGURE.register((handler, server) -> { if (held) ((FabricServerConfigurationPacketListenerImpl)handler).addTask(new Held()); }); }
    static void move(ServerPlayer player, String mode) {
        player.setGameMode(GameType.SPECTATOR);
        player.teleportTo(player.level().getServer().getLevel(key(mode)), .5, 90, .5, Set.of(), 0, 70, false);
    }
    static void play(ServerPlayer player, CountryHud hud) {
        ServerPlayNetworking.send(player, HudPayloads.State.of("KOR", hud));
        ServerPlayNetworking.send(player, new MapModePayloads.State(true));
    }
    static void onPlayer(ClientGameTestContext game, Consumer<ServerPlayer> action) {
        var server = game.computeOnClient(client -> client.getSingleplayerServer());
        var pending = server.submit(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
        game.waitFor(client -> pending.isDone());
        pending.join();
    }
}
