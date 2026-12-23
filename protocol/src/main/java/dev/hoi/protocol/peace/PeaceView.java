package dev.hoi.protocol.peace;

import java.util.*;

public record PeaceView(String conference, Role role, String country, int turn, int turns, long income, String incomeTooltip,
        double tension, double generated, List<Winner> winners, Map<String, String> names, Focus focus, List<Choice> actions, List<Addition> additions,
        List<String> takers, List<Place> places, List<Offer> offers, List<Offer> contests, List<Claim> claims, String message, Map<String, String> labels) {
    public static final int MAX_PLACES = 2048;
    public enum Role { WINNER, LOSER, OTHER }
    public enum Kind { TAKE_STATES, PUPPET, LIBERATE, TAKE_NAVY }
    public enum Extra { DEMILITARIZED_ZONE, WAR_REPARATION, RESOURCE_RIGHTS, DISMANTLE_INDUSTRY }
    public PeaceView {
        checkText(conference, 128); checkTag(country); checkText(incomeTooltip, 8192); checkText(message, 512); Objects.requireNonNull(role); Objects.requireNonNull(focus);
        finite(tension); finite(generated);
        winners = list(winners, 256); names = map(names, 512); actions = list(actions, 8); additions = list(additions, 8); takers = list(takers, 256);
        places = list(places, MAX_PLACES); offers = list(offers, MAX_PLACES * 4); contests = list(contests, MAX_PLACES); claims = list(claims, MAX_PLACES * 4); labels = map(labels, 512);
        if (turn < 1 || turns < 1 || income < 0 || winners.isEmpty() || winners.stream().map(Winner::tag).distinct().count() != winners.size()) throw new IllegalArgumentException("Invalid peace conference view");
        var known = names.keySet(); var winning = winners.stream().map(Winner::tag).toList(); int size = places.size();
        if (role == Role.WINNER != winning.contains(country) || !known.containsAll(winning) || !known.containsAll(takers) || !focus.viewer().isEmpty() && !winning.contains(focus.viewer())
                || places.stream().anyMatch(place -> !known.contains(place.giver())) || claims.stream().anyMatch(claim -> !winning.contains(claim.country()))
                || java.util.stream.Stream.of(offers.stream().map(Offer::demand), contests.stream().map(Offer::demand), claims.stream().map(Claim::demand)).flatMap(demands -> demands).anyMatch(demand -> demand.place() >= size || !known.contains(demand.target())))
            throw new IllegalArgumentException("Invalid peace conference references");
    }
    public Winner winner(String tag) { return winners.stream().filter(winner -> winner.tag().equals(tag)).findFirst().orElse(null); }
    public boolean acting() { return role == Role.WINNER && focus.viewer().equals(country) && !winner(country).done(); }
    public record Winner(String tag, String player, boolean left, boolean done, long score, double share) {
        public Winner { checkTag(tag); checkText(player, 64); if (score < 0 || !(share >= 0 && share <= 1)) throw new IllegalArgumentException("Invalid peace winner"); }
    }
    public record Focus(String viewer, Kind action, String taker) {
        public Focus { if (!viewer.isEmpty()) checkTag(viewer); if (!taker.isEmpty()) checkTag(taker); Objects.requireNonNull(action); }
    }
    public record Choice(Kind kind, String name, String description, int count) {
        public Choice { Objects.requireNonNull(kind); checkText(name, 256); checkText(description, 2048); if (count < 0) throw new IllegalArgumentException("Invalid peace action"); }
    }
    public record Addition(Extra extra, String name, String description, String text, double factor, double tension) {
        public Addition { Objects.requireNonNull(extra); checkText(name, 256); checkText(description, 2048); checkText(text, 512); finite(factor); finite(tension); }
    }
    public record Place(String name, String giver, boolean ship, double value, List<Double> parts, String detail, Map<String, Integer> resources, Set<Extra> extras) {
        public Place {
            checkText(name, 256); checkTag(giver); finite(value); parts = list(parts, 4); parts.forEach(PeaceView::finite); checkText(detail, 16384);
            resources = map(resources, 16); extras = extras == null ? Set.of() : Set.copyOf(extras);
        }
    }
    public record Demand(Kind kind, int place, String target, Set<Extra> extras) {
        public Demand {
            Objects.requireNonNull(kind); checkTag(target); extras = extras == null ? Set.of() : Set.copyOf(extras);
            if (place < 0 || place >= MAX_PLACES || !extras.isEmpty() && kind != Kind.PUPPET) throw new IllegalArgumentException("Invalid peace demand");
        }
        public boolean contests(Demand other) { return kind != Kind.TAKE_STATES && kind != Kind.LIBERATE || other.kind != kind || !other.target.equals(target); }
        public Demand with(Set<Extra> extras) { return new Demand(kind, place, target, extras); }
    }
    public record Offer(Demand demand, List<Long> costs, double factor, double tension, double weight, boolean goal, boolean held, String text, List<String> breakdown) {
        public Offer {
            Objects.requireNonNull(demand); costs = list(costs, Extra.values().length + 1); breakdown = list(breakdown, 32); checkText(text, 1024); breakdown.forEach(line -> checkText(line, 256));
            finite(factor); finite(tension); finite(weight);
            if (costs.isEmpty() || costs.stream().anyMatch(cost -> cost < 1)) throw new IllegalArgumentException("Invalid peace cost");
        }
        public long cost(int extras) { return costs.get(Math.min(extras, costs.size() - 1)); }
    }
    public record Claim(String country, Demand demand, long cost, long refund, boolean contested, double tension, String text) {
        public Claim { checkTag(country); Objects.requireNonNull(demand); finite(tension); checkText(text, 1024); if (cost < 1 || refund < 0 || refund > cost) throw new IllegalArgumentException("Invalid peace claim"); }
    }
    static String checkText(String value, int limit) {
        if (value == null || value.length() > limit) throw new IllegalArgumentException("Invalid peace text");
        return value;
    }
    static String checkTag(String value) {
        if (value == null || !value.matches("[A-Z][A-Z0-9]{2}")) throw new IllegalArgumentException("Invalid peace country");
        return value;
    }
    private static void finite(double value) { if (!Double.isFinite(value)) throw new IllegalArgumentException("Invalid peace number"); }
    private static <T> List<T> list(List<T> values, int limit) {
        var result = values == null ? List.<T>of() : List.copyOf(values);
        if (result.size() > limit) throw new IllegalArgumentException("Too many peace entries");
        return result;
    }
    private static <T> Map<String, T> map(Map<String, T> values, int limit) {
        var result = values == null ? Map.<String, T>of() : Collections.unmodifiableMap(new LinkedHashMap<>(values));
        if (result.size() > limit) throw new IllegalArgumentException("Too many peace entries");
        return result;
    }
}
