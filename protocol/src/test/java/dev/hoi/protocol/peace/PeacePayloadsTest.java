package dev.hoi.protocol.peace;

import dev.hoi.protocol.peace.PeacePayloads.*;
import dev.hoi.protocol.peace.PeaceView.*;
import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PeacePayloadsTest {
    private static final Demand TAKE = new Demand(Kind.TAKE_STATES, 0, "CHI", Set.of()), PUPPET = new Demand(Kind.PUPPET, 1, "KOR", Set.of(Extra.WAR_REPARATION, Extra.DEMILITARIZED_ZONE));
    private static PeaceView view(Role role, String country, String viewer, Demand offered) {
        return new PeaceView("conference/KOR/12", role, country, 2, 25, 20, "총 §G330§!", 45.5, -.25,
                List.of(new Winner("CHI", "player", false, false, 120, .75), new Winner("JAP", "", true, true, 40, .25)), Map.of("CHI", "중국", "JAP", "일본", "KOR", "대한민국"),
                new Focus(viewer, Kind.TAKE_STATES, viewer), List.of(new Choice(Kind.TAKE_STATES, "주 획득", "합병합니다.", 2)), List.of(new Addition(Extra.WAR_REPARATION, "전쟁 배상금", "", "", .25, .05)), List.of("CHI"),
                List.of(new Place("서울", "KOR", false, 93.5, List.of(10.0, 60.5, 8.0, 15.0), "", Map.of("STEEL", 12), Set.of(Extra.DEMILITARIZED_ZONE)), new Place("부산", "KOR", false, 40, List.of(), "", Map.of(), Set.of())),
                List.of(new Offer(offered, List.of(68L), .72, .09, .5, false, false, "획득", List.of())), List.of(), List.of(new Claim("JAP", PUPPET, 30, 28, true, .1, "괴뢰화")), "", Map.of("PEACE_PASS", "통과"));
    }
    private static <T> T sent(StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try { codec.encode(buffer, value); var result = codec.decode(buffer); assertEquals(0, buffer.readableBytes()); return result; } finally { buffer.release(); }
    }
    @Test void theViewAndTheEndOfAConferenceArriveUnchanged() {
        var view = view(Role.WINNER, "CHI", "CHI", TAKE);
        assertEquals(view, sent(Response.CODEC, Response.of(view)).view()); assertTrue(view.acting());
        assertFalse(view(Role.WINNER, "JAP", "JAP", TAKE).acting()); assertFalse(view(Role.WINNER, "CHI", "JAP", TAKE).acting()); assertFalse(view(Role.LOSER, "KOR", "", TAKE).acting());
        assertNull(sent(Response.CODEC, Response.ENDED).view());
        assertThrows(RuntimeException.class, () -> new Response("{}").view());
    }
    @Test void demandsAreSentWithTheirExtrasAndOncePerPlace() {
        var request = new Request(Action.SUBMIT, "conference/KOR/12", 2, List.of(), List.of(TAKE, PUPPET));
        assertEquals(request, sent(Request.CODEC, request));
        var look = new Request(Action.VIEW, "conference/KOR/12", 2, List.of("CHI", "PUPPET", "KOR"), List.of());
        assertEquals(look, sent(Request.CODEC, look));
        assertThrows(IllegalArgumentException.class, () -> new Request(Action.SUBMIT, "conference", 1, List.of(), List.of(TAKE, new Demand(Kind.LIBERATE, 0, "PRK", Set.of()))));
        assertThrows(IllegalArgumentException.class, () -> new Request(Action.LEAVE, "conference", 1, List.of(), List.of(TAKE)));
        assertThrows(IllegalArgumentException.class, () -> new Request(Action.VIEW, "conference", 0, List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Demand(Kind.TAKE_STATES, 0, "CHI", Set.of(Extra.WAR_REPARATION)));
    }
    @Test void aZoneKeepsTheCellsOfItsRows() {
        int run = Zone.run(1023, 611, 256, 15), small = Zone.run(0, 0, 1, 0);
        assertEquals(List.of(1023, 611, 256, 15), List.of(Zone.x(run), Zone.z(run), Zone.length(run), Zone.height(run)));
        assertEquals(List.of(0, 0, 1, 0), List.of(Zone.x(small), Zone.z(small), Zone.length(small), Zone.height(small)));
        var area = new Area("conference/KOR/12", 66.03f, List.of(new Zone(0, 1000, 611, 3, List.of(run, small)), new Zone(4, 2, 3, 0, List.of())));
        assertEquals(area, sent(Area.CODEC, area));
        assertThrows(IllegalArgumentException.class, () -> Zone.run(0, 0, 257, 0)); assertThrows(IllegalArgumentException.class, () -> Zone.run(1024, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Area("conference", 1, List.of(new Zone(0, 0, 0, 0, List.of()), new Zone(0, 0, 0, 0, List.of()))));
    }
    @Test void aViewRefersOnlyToItsOwnPlacesAndCountries() {
        assertThrows(IllegalArgumentException.class, () -> view(Role.WINNER, "CHI", "CHI", new Demand(Kind.TAKE_STATES, 2, "CHI", Set.of())));
        assertThrows(IllegalArgumentException.class, () -> view(Role.WINNER, "CHI", "CHI", new Demand(Kind.TAKE_STATES, 0, "VIN", Set.of())));
        assertThrows(IllegalArgumentException.class, () -> view(Role.WINNER, "KOR", "CHI", TAKE)); assertThrows(IllegalArgumentException.class, () -> view(Role.LOSER, "CHI", "", TAKE));
        assertThrows(IllegalArgumentException.class, () -> view(Role.WINNER, "CHI", "KOR", TAKE));
        assertTrue(TAKE.contests(new Demand(Kind.TAKE_STATES, 0, "JAP", Set.of()))); assertFalse(TAKE.contests(TAKE)); assertTrue(PUPPET.contests(PUPPET));
    }
}
