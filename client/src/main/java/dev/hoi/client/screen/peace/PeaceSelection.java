package dev.hoi.client.screen.peace;

import dev.hoi.protocol.peace.PeaceView;
import dev.hoi.protocol.peace.PeaceView.*;
import java.util.*;

public final class PeaceSelection {
    public record Pick(Demand demand, Offer offer) {
        public long cost() { return offer.cost(demand.extras().size()); }
        double tension(PeaceView view) {
            return offer.tension() + offer.weight() * view.additions().stream().filter(addition -> demand.extras().contains(addition.extra())).mapToDouble(Addition::tension).sum();
        }
    }
    public enum Click { SELECT, CANCEL, CHANGE_TARGET, ADD_STACKABLE, REMOVE_STACKABLE, OVERLAPPING, TOO_EXPENSIVE, CONTESTED, NONE }
    public enum All { SELECT_ALL, CANCEL_ALL, STACK_ON_ALL, UNSTACK_ON_ALL }
    private final Map<Integer, Pick> picks = new LinkedHashMap<>();
    private final Map<Integer, Boolean> settled = new HashMap<>();
    private final EnumSet<Extra> stack = EnumSet.noneOf(Extra.class);
    private String conference = "";
    private int turn;
    private PeaceView indexed;
    private Map<Integer, Claim> mine = Map.of();
    public void sync(PeaceView view) {
        var me = view.winner(view.country());
        if (!view.conference().equals(conference) || view.turn() != turn || me == null || me.done()) {
            picks.clear(); settled.clear(); stack.clear(); conference = view.conference(); turn = view.turn();
        }
        if (view.focus().action() != Kind.PUPPET) stack.clear();
    }
    public void clear() { picks.clear(); stack.clear(); settled.replaceAll((place, bid) -> false); }
    public void reset() { clear(); settled.clear(); conference = ""; turn = 0; indexed = null; mine = Map.of(); }
    public Pick pick(int place) { return picks.get(place); }
    public Collection<Pick> picks() { return Collections.unmodifiableCollection(picks.values()); }
    public List<Demand> demands() { return picks.values().stream().map(Pick::demand).toList(); }
    public Set<Extra> stack() { return Collections.unmodifiableSet(stack); }
    public void toggle(Extra extra) { if (!stack.remove(extra)) stack.add(extra); }
    public long spent(PeaceView view) { return picks.values().stream().mapToLong(pick -> pick.cost() - standing(view, pick.demand().place()).map(Claim::cost).orElse(0L)).sum(); }
    public long score(PeaceView view) { var me = view.winner(view.country()); return me == null ? 0 : me.score() - spent(view); }
    public double tension(PeaceView view) {
        return picks.values().stream().mapToDouble(pick -> pick.tension(view) - standing(view, pick.demand().place()).map(Claim::tension).orElse(0.0)).sum();
    }
    private Optional<Claim> standing(PeaceView view, int place) {
        if (view != indexed) {
            var claims = new HashMap<Integer, Claim>();
            for (var claim : view.claims()) if (!claim.contested() && claim.country().equals(view.country())) claims.putIfAbsent(claim.demand().place(), claim);
            mine = claims;
            indexed = view;
        }
        return Optional.ofNullable(mine.get(place));
    }
    public long price(PeaceView view, Offer offer) {
        var pick = picks.get(offer.demand().place());
        return pick != null && pick.demand().kind() == offer.demand().kind() && pick.demand().target().equals(offer.demand().target()) ? pick.cost() : offer.cost(stacked(view, offer.demand()).size());
    }
    public List<Offer> unresolved(PeaceView view) { return view.contests().stream().filter(offer -> !settled.containsKey(offer.demand().place())).toList(); }
    public void bid(Collection<Offer> offers) { for (var offer : offers) { settled.put(offer.demand().place(), true); picks.put(offer.demand().place(), new Pick(offer.demand(), offer)); } }
    public void forfeit(Collection<Offer> offers) { for (var offer : offers) { settled.put(offer.demand().place(), false); picks.remove(offer.demand().place()); } }
    public boolean expectedContest(PeaceView view) {
        return picks.values().stream().anyMatch(pick -> view.claims().stream().anyMatch(claim -> claim.demand().place() == pick.demand().place()
                && !claim.country().equals(view.country()) && pick.demand().contests(claim.demand())));
    }
    private Set<Extra> stacked(PeaceView view, Demand demand) {
        if (demand.kind() != Kind.PUPPET) return Set.of();
        var extras = EnumSet.noneOf(Extra.class);
        extras.addAll(stack);
        extras.retainAll(view.places().get(demand.place()).extras());
        return extras;
    }
    private Demand wanted(PeaceView view, Offer offer, Click click) {
        var demand = offer.demand(); var pick = picks.get(demand.place());
        var extras = EnumSet.noneOf(Extra.class);
        if (pick != null) extras.addAll(pick.demand().extras());
        if (click == Click.REMOVE_STACKABLE) extras.removeAll(stack); else extras.addAll(stacked(view, demand));
        return demand.with(click == Click.CHANGE_TARGET ? stacked(view, demand) : extras);
    }
    public Click click(PeaceView view, Offer offer) {
        if (!view.acting()) return Click.NONE;
        var demand = offer.demand(); int place = demand.place();
        if (unresolved(view).stream().anyMatch(contest -> contest.demand().place() == place)) return Click.CONTESTED;
        var pick = picks.get(place);
        Click click;
        if (pick == null) click = offer.held() ? Click.NONE : Click.SELECT;
        else if (pick.demand().kind() != demand.kind()) return Click.OVERLAPPING;
        else if (!pick.demand().target().equals(demand.target())) click = Click.CHANGE_TARGET;
        else if (stack.isEmpty() || demand.kind() != Kind.PUPPET || stacked(view, demand).isEmpty()) return Click.CANCEL;
        else click = pick.demand().extras().containsAll(stacked(view, demand)) ? Click.REMOVE_STACKABLE : Click.ADD_STACKABLE;
        if (click == Click.NONE || click == Click.REMOVE_STACKABLE) return click;
        long before = pick == null ? standing(view, place).map(Claim::cost).orElse(0L) : pick.cost();
        return offer.cost(wanted(view, offer, click).extras().size()) - before > score(view) ? Click.TOO_EXPENSIVE : click;
    }
    public boolean apply(PeaceView view, Offer offer, Click click) {
        int place = offer.demand().place();
        switch (click) {
            case SELECT, CHANGE_TARGET, ADD_STACKABLE, REMOVE_STACKABLE -> picks.put(place, new Pick(wanted(view, offer, click), offer));
            case CANCEL -> picks.remove(place);
            default -> { return false; }
        }
        return true;
    }
    public long groupCost(PeaceView view, List<Offer> offers) {
        return offers.stream().filter(offer -> !offer.held()).mapToLong(offer -> offer.cost(stacked(view, offer.demand()).size())).sum();
    }
    private boolean allPicked(List<Offer> offers) {
        var open = offers.stream().filter(offer -> !offer.held()).toList();
        return !open.isEmpty() && open.stream().allMatch(offer -> { var pick = picks.get(offer.demand().place()); return pick != null && pick.demand().kind() == offer.demand().kind() && pick.demand().target().equals(offer.demand().target()); });
    }
    public All all(PeaceView view, List<Offer> offers) {
        var stackable = offers.stream().filter(offer -> !offer.held() && !stacked(view, offer.demand()).isEmpty()).toList();
        if (stackable.isEmpty()) return allPicked(offers) ? All.CANCEL_ALL : All.SELECT_ALL;
        return stackable.stream().allMatch(offer -> click(view, offer) == Click.REMOVE_STACKABLE) ? All.UNSTACK_ON_ALL : All.STACK_ON_ALL;
    }
    public boolean applyAll(PeaceView view, List<Offer> offers) {
        if (!view.acting()) return false;
        var mode = all(view, offers);
        boolean adding = mode == All.SELECT_ALL || mode == All.STACK_ON_ALL;
        var previous = new LinkedHashMap<>(picks);
        for (var offer : offers) {
            if (offer.held()) continue;
            var click = click(view, offer);
            if (switch (mode) {
                case CANCEL_ALL -> click == Click.CANCEL;
                case UNSTACK_ON_ALL -> click == Click.REMOVE_STACKABLE;
                case SELECT_ALL, STACK_ON_ALL -> click == Click.SELECT || click == Click.CHANGE_TARGET || click == Click.ADD_STACKABLE;
            }) apply(view, offer, click);
            else if (adding && click == Click.TOO_EXPENSIVE) { picks.clear(); picks.putAll(previous); return false; }
        }
        return !picks.equals(previous);
    }
}
