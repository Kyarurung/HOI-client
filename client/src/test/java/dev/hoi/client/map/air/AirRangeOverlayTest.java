package dev.hoi.client.map.air;

import dev.hoi.protocol.commander.CommanderHudPayloads.AirRange;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AirRangeOverlayTest {
    @Test void sameCenterAndRadiusDeduplicateWithoutMergingDifferentRangesOrBases(){
        var circles=AirRangeOverlay.circles(List.of(new AirRange(650,12,-4,22),new AirRange(651,12,-4,22),new AirRange(650,13,-4,22),new AirRange(850,12,-4,30)));
        assertEquals(Map.of(new AirRangeOverlay.Circle(12,-4,22,0),0xffffff00,new AirRangeOverlay.Circle(13,-4,22,0),0xffffff00,new AirRangeOverlay.Circle(12,-4,30,0),0xffffff00),circles);
        assertEquals(Map.of(new AirRangeOverlay.Circle(12,-4,22,0),0xff66cc7f),AirRangeOverlay.circles(List.of(new AirRange(650,12,-4,22),new AirRange(651,12,-4,22))));
        assertTrue(AirRangeOverlay.circles(List.of()).isEmpty());
    }
}
