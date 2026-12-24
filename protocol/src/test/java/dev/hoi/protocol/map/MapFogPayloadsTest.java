package dev.hoi.protocol.map;

import dev.hoi.protocol.map.MapFogPayloads.*;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapFogPayloadsTest {
    private static RegistryFriendlyByteBuf buffer() {
        return new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), net.minecraft.core.RegistryAccess.EMPTY);
    }
    private static <T> void same(StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        var wire = buffer(); codec.encode(wire, value);
        assertEquals(value, codec.decode(wire)); assertEquals(0, wire.readableBytes());
    }
    private static Ground ground(int width, int depth, List<Integer> reliefs, Run... runs) { return new Ground(width, depth, 66, reliefs, List.of(runs)); }
    @Test void groundAndSightRoundTrip() {
        same(Ground.CODEC, ground(4, 3, List.of(0, 2), new Run(0, 5), new Run(1, 3), new Run(2, 3), new Run(0, 1)));
        same(Ground.CODEC, ground(MapFogPayloads.MAX_SIDE, MapFogPayloads.MAX_SIDE, List.of(), new Run(0, 1 << 20)));
        same(Sight.CODEC, new Sight(List.of(new Change(1, 0, 1), new Change(300, 255, 200), new Change(MapFogPayloads.MAX_REGIONS, 150, MapFogPayloads.MAX_COUNTRY))));
        same(Sight.CODEC, new Sight(IntStream.rangeClosed(1, MapFogPayloads.MAX_REGIONS).mapToObj(i -> new Change(i, i % 256, 1)).toList()));
    }
    @Test void valuesOutsideTheLimitsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> ground(0, 3, List.of()));
        assertThrows(IllegalArgumentException.class, () -> ground(MapFogPayloads.MAX_SIDE + 1, 1, List.of(), new Run(0, MapFogPayloads.MAX_SIDE + 1)));
        assertThrows(IllegalArgumentException.class, () -> ground(2, 2, List.of(), new Run(0, 3)));
        assertThrows(IllegalArgumentException.class, () -> ground(2, 2, List.of(), new Run(0, 5)));
        assertThrows(IllegalArgumentException.class, () -> ground(2, 2, List.of(), new Run(0, 4), new Run(0, 0)));
        assertThrows(IllegalArgumentException.class, () -> ground(2, 2, List.of(1), new Run(2, 4)));
        assertThrows(IllegalArgumentException.class, () -> ground(2, 2, List.of(-1), new Run(1, 4)));
        assertThrows(IllegalArgumentException.class, () -> ground(2, 2, List.of(MapFogPayloads.MAX_RELIEF + 1), new Run(1, 4)));
        for (int[] wrong : new int[][]{{0, 0, 1}, {MapFogPayloads.MAX_REGIONS + 1, 0, 1}, {1, -1, 1}, {1, 256, 1}, {1, 0, 0}, {1, 0, MapFogPayloads.MAX_COUNTRY + 1}})
            assertThrows(IllegalArgumentException.class, () -> new Change(wrong[0], wrong[1], wrong[2]));
        assertThrows(IllegalArgumentException.class, () -> new Sight(List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Sight(List.of(new Change(1, 0, 1), new Change(1, 255, 1))));
        var many = buffer(); many.writeVarInt(MapFogPayloads.MAX_REGIONS + 1);
        assertThrows(IllegalArgumentException.class, () -> Sight.CODEC.decode(many));
        var wide = buffer(); wide.writeVarInt(MapFogPayloads.MAX_SIDE + 1); wide.writeVarInt(1); wide.writeInt(66); wide.writeVarInt(0);
        assertThrows(IllegalArgumentException.class, () -> Ground.CODEC.decode(wide));
        var over = buffer(); over.writeVarInt(2); over.writeVarInt(2); over.writeInt(66); over.writeVarInt(0); over.writeVarInt(0); over.writeVarInt(5);
        assertThrows(IllegalArgumentException.class, () -> Ground.CODEC.decode(over));
    }
}
