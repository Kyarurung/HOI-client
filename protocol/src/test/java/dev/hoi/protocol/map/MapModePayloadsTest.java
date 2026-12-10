package dev.hoi.protocol.map;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapModePayloadsTest {
    private static net.minecraft.network.RegistryFriendlyByteBuf buffer() {
        return new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), net.minecraft.core.RegistryAccess.EMPTY);
    }
    @Test void modeSelectionsRoundTripWithinBounds() {
        var select = new MapModePayloads.Select("organizations");
        var wire = buffer(); MapModePayloads.Select.CODEC.encode(wire, select);
        assertEquals(select, MapModePayloads.Select.CODEC.decode(wire));
        assertThrows(IllegalArgumentException.class, () -> new MapModePayloads.Select(null));
        assertThrows(IllegalArgumentException.class, () -> new MapModePayloads.Select(""));
        assertThrows(IllegalArgumentException.class, () -> new MapModePayloads.Select("a".repeat(33)));
        assertThrows(IllegalArgumentException.class, () -> new MapModePayloads.Select("Army"));
        assertThrows(IllegalArgumentException.class, () -> new MapModePayloads.Select("army 1"));
    }
    @Test void useAndStateRoundTrip() {
        var wire = buffer(); MapModePayloads.Use.CODEC.encode(wire, MapModePayloads.Use.INSTANCE);
        assertSame(MapModePayloads.Use.INSTANCE, MapModePayloads.Use.CODEC.decode(wire));
        for (boolean strategic : new boolean[]{false, true}) {
            wire = buffer(); MapModePayloads.State.CODEC.encode(wire, new MapModePayloads.State(strategic));
            assertEquals(new MapModePayloads.State(strategic), MapModePayloads.State.CODEC.decode(wire));
        }
    }
}
