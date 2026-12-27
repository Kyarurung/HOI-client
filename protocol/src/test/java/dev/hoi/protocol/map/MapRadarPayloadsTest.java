package dev.hoi.protocol.map;

import dev.hoi.protocol.map.MapRadarPayloads.*;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapRadarPayloadsTest {
    private static RegistryFriendlyByteBuf buffer() {
        return new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), net.minecraft.core.RegistryAccess.EMPTY);
    }
    private static <T> void same(StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        var wire = buffer(); codec.encode(wire, value);
        assertEquals(value, codec.decode(wire)); assertEquals(0, wire.readableBytes());
    }
    private static Station station(int state, float radius) { return new Station(state, 262.5f, 71, 131.5f, 260.25f, 133.75f, radius, state % 2 == 0); }
    @Test void stationsHoversAndTooltipsRoundTrip() {
        same(Stations.CODEC, new Stations("hoi:atlas_navy_1", List.of(station(525, 10), station(526, 64))));
        same(Stations.CODEC, new Stations("hoi:atlas_navy_1", List.of()));
        same(Hover.CODEC, new Hover(525)); same(Hover.CODEC, new Hover(0));
        same(Tooltip.CODEC, new Tooltip(525, "§e레이더 기지§r 레벨: §a1§r/§e1§r", "설명"));
        assertEquals("", new Tooltip(0, null, null).delayed());
    }
    @Test void valuesOutsideTheLimitsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> station(0, 10));
        assertThrows(IllegalArgumentException.class, () -> station(1, 0));
        assertThrows(IllegalArgumentException.class, () -> station(1, Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> station(1, 8193));
        assertThrows(IllegalArgumentException.class, () -> new Station(1, Float.NaN, 0, 0, 0, 0, 1, true));
        assertThrows(IllegalArgumentException.class, () -> new Station(1, 0, 0, 0, 0, Float.POSITIVE_INFINITY, 1, true));
        assertThrows(IllegalArgumentException.class, () -> new Stations("", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Stations("hoi:a", List.of(station(5, 1), station(5, 2))));
        var full = IntStream.rangeClosed(1, MapRadarPayloads.MAX_STATIONS).mapToObj(i -> station(i, 1)).toList();
        same(Stations.CODEC, new Stations("hoi:a", full));
        assertThrows(IllegalArgumentException.class, () -> new Stations("hoi:a", IntStream.rangeClosed(1, MapRadarPayloads.MAX_STATIONS + 1).mapToObj(i -> station(i, 1)).toList()));
        var wire = buffer(); wire.writeUtf("hoi:a", 128); wire.writeVarInt(MapRadarPayloads.MAX_STATIONS + 1);
        assertThrows(IllegalArgumentException.class, () -> Stations.CODEC.decode(wire));
        assertThrows(IllegalArgumentException.class, () -> new Hover(-1));
        assertThrows(IllegalArgumentException.class, () -> new Hover(MapRadarPayloads.MAX_STATE + 1));
        assertThrows(IllegalArgumentException.class, () -> new Tooltip(1, "x".repeat(4001), ""));
        assertThrows(IllegalArgumentException.class, () -> new Tooltip(1, "", "x".repeat(4001)));
    }
}
