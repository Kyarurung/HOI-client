package dev.hoi.client.screen.peace;

import dev.hoi.client.screen.peace.PeaceSelection.All;
import dev.hoi.client.screen.peace.PeaceSelection.Click;
import dev.hoi.protocol.peace.PeaceView;
import dev.hoi.protocol.peace.PeaceView.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PeaceSelectionTest {
    private static final List<Place> PLACES = List.of(new Place("서울", "KOR", false, 90, List.of(), "", Map.of(), Set.of(Extra.DEMILITARIZED_ZONE, Extra.WAR_REPARATION)),
            new Place("부산", "KOR", false, 40, List.of(), "", Map.of(), Set.of()), new Place("평양", "KOR", false, 50, List.of(), "", Map.of(), Set.of()));
    private static Offer offer(Kind kind, int place, String target, Long... costs) {
        return new Offer(new Demand(kind, place, target, Set.of()), List.of(costs), 1, .1, .5, false, false, "", List.of());
    }
    private static PeaceView view(int turn, long score, Kind action, List<Offer> offers, List<Offer> contests, List<Claim> claims) {
        return new PeaceView("conference/JAP/1", Role.WINNER, "CHI", turn, 5, 0, "", 0, 0,
                List.of(new Winner("CHI", "", false, false, score, .7), new Winner("JAP", "", false, false, 50, .3)), Map.of("CHI", "중국", "JAP", "일본", "KOR", "대한민국"),
                new Focus("CHI", action, "CHI"), List.of(), List.of(new Addition(Extra.DEMILITARIZED_ZONE, "비무장지대", "", "", .2, .04), new Addition(Extra.WAR_REPARATION, "전쟁 배상금", "", "", .25, .06)),
                List.of("CHI"), PLACES, offers, contests, claims, "", Map.of());
    }
    @Test void selectingSpendsTheScoreAndCancellingReturnsIt() {
        var seoul = offer(Kind.TAKE_STATES, 0, "CHI", 40L);
        var busan = offer(Kind.TAKE_STATES, 1, "CHI", 70L);
        var view = view(1, 100, Kind.TAKE_STATES, List.of(seoul, busan), List.of(), List.of());
        var selection = new PeaceSelection();
        selection.sync(view);
        assertEquals(Click.SELECT, selection.click(view, seoul));
        assertTrue(selection.apply(view, seoul, Click.SELECT));
        assertEquals(40, selection.spent(view));
        assertEquals(60, selection.score(view));
        assertEquals(.1, selection.tension(view), 1e-9);
        assertEquals(Click.TOO_EXPENSIVE, selection.click(view, busan));
        assertFalse(selection.apply(view, busan, Click.TOO_EXPENSIVE));
        assertEquals(Click.CANCEL, selection.click(view, seoul));
        assertTrue(selection.apply(view, seoul, Click.CANCEL));
        assertEquals(100, selection.score(view));
        assertEquals(List.of(), selection.demands());
    }
    @Test void clickAllSelectsCancelsAndRollsBackWhenTheScoreRunsOut() {
        var seoul = offer(Kind.TAKE_STATES, 0, "CHI", 40L);
        var busan = offer(Kind.TAKE_STATES, 1, "CHI", 50L);
        var pyongyang = offer(Kind.TAKE_STATES, 2, "CHI", 30L);
        var view = view(1, 100, Kind.TAKE_STATES, List.of(seoul, busan, pyongyang), List.of(), List.of());
        var selection = new PeaceSelection();
        selection.sync(view);
        var all = selection.group(view, view.offers());
        assertEquals(All.SELECT_ALL, all.mode());
        assertEquals(120, all.cost());
        assertFalse(selection.applyAll(view, all));
        assertTrue(selection.picks().isEmpty());
        var two = List.of(seoul, busan);
        assertTrue(selection.applyAll(view, selection.group(view, two)));
        assertEquals(10, selection.score(view));
        var rest = selection.group(view, view.offers());
        assertEquals(All.SELECT_ALL, rest.mode());
        assertEquals(List.of(pyongyang), rest.offers());
        assertEquals(30, rest.cost());
        var picked = selection.group(view, two);
        assertEquals(All.CANCEL_ALL, picked.mode());
        assertEquals(90, picked.cost());
        assertTrue(selection.applyAll(view, picked));
        assertTrue(selection.picks().isEmpty());
    }
    @Test void stackedExtrasRaiseThePuppetPriceAndUnstackOnlyWhereTheyApply() {
        var seoul = offer(Kind.PUPPET, 0, "KOR", 50L, 60L, 75L);
        var busan = offer(Kind.PUPPET, 1, "KOR", 20L);
        var offers = List.of(seoul, busan);
        var view = view(1, 200, Kind.PUPPET, offers, List.of(), List.of());
        var selection = new PeaceSelection();
        selection.sync(view);
        selection.toggle(Extra.DEMILITARIZED_ZONE);
        assertEquals(60, selection.price(view, seoul));
        assertEquals(20, selection.price(view, busan));
        var all = selection.group(view, offers);
        assertEquals(80, all.cost());
        assertEquals(All.SELECT_ALL, all.mode());
        assertTrue(selection.applyAll(view, all));
        assertEquals(Set.of(Extra.DEMILITARIZED_ZONE), selection.pick(0).demand().extras());
        assertEquals(Set.of(), selection.pick(1).demand().extras());
        assertEquals(120, selection.score(view));
        assertEquals(.22, selection.tension(view), 1e-9);
        var unstack = selection.group(view, offers);
        assertEquals(All.UNSTACK_ON_ALL, unstack.mode());
        assertEquals(List.of(seoul), unstack.offers());
        assertEquals(60, unstack.cost());
        assertTrue(selection.applyAll(view, unstack));
        assertEquals(Set.of(), selection.pick(0).demand().extras());
        assertNotNull(selection.pick(1));
        assertEquals(50, selection.price(view, seoul));
        assertEquals(Click.ADD_STACKABLE, selection.click(view, seoul));
        assertEquals(All.STACK_ON_ALL, selection.group(view, offers).mode());
        selection.toggle(Extra.DEMILITARIZED_ZONE);
        var cancel = selection.group(view, offers);
        assertEquals(All.CANCEL_ALL, cancel.mode());
        assertTrue(selection.applyAll(view, cancel));
        assertTrue(selection.picks().isEmpty());
        selection.toggle(Extra.WAR_REPARATION);
        selection.sync(view(1, 200, Kind.TAKE_STATES, List.of(), List.of(), List.of()));
        assertTrue(selection.stack().isEmpty());
    }
    @Test void replacingAStandingClaimSpendsOnlyTheDifferenceAndWarnsOfAContest() {
        var standing = new Claim("CHI", new Demand(Kind.TAKE_STATES, 0, "CHI", Set.of()), 40, 40, false, .08, "");
        var rival = new Claim("JAP", new Demand(Kind.TAKE_STATES, 2, "JAP", Set.of()), 30, 30, false, .05, "");
        var liberate = offer(Kind.LIBERATE, 0, "KOR", 55L);
        var pyongyang = offer(Kind.TAKE_STATES, 2, "CHI", 35L);
        var view = view(1, 100, Kind.LIBERATE, List.of(liberate, pyongyang), List.of(), List.of(standing, rival));
        var selection = new PeaceSelection();
        selection.sync(view);
        assertTrue(selection.apply(view, liberate, selection.click(view, liberate)));
        assertEquals(15, selection.spent(view));
        assertEquals(85, selection.score(view));
        assertEquals(.02, selection.tension(view), 1e-9);
        assertFalse(selection.expectedContest(view));
        assertTrue(selection.apply(view, pyongyang, selection.click(view, pyongyang)));
        assertTrue(selection.expectedContest(view));
    }
    @Test void contestsStayUnresolvedUntilBidOrForfeitAndReturnOnANewTurn() {
        var busan = offer(Kind.TAKE_STATES, 1, "CHI", 30L);
        var view = view(2, 100, Kind.TAKE_STATES, List.of(), List.of(busan), List.of(new Claim("CHI", busan.demand(), 25, 18, true, 0, "")));
        var selection = new PeaceSelection();
        selection.sync(view);
        assertEquals(List.of(busan), selection.unresolved(view));
        assertEquals(Click.CONTESTED, selection.click(view, busan));
        assertNull(selection.group(view, List.of(busan)));
        selection.bid(List.of(busan));
        assertTrue(selection.unresolved(view).isEmpty());
        assertEquals(List.of(busan.demand()), selection.demands());
        selection.forfeit(List.of(busan));
        assertTrue(selection.unresolved(view).isEmpty());
        assertTrue(selection.picks().isEmpty());
        var next = view(3, 100, Kind.TAKE_STATES, List.of(), List.of(busan), List.of());
        selection.sync(next);
        assertEquals(List.of(busan), selection.unresolved(next));
    }
}
