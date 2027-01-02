package dev.hoi.client.ui;

public final class UiSlideMotion {
    private final UiSlideSource source;
    private int fromX, fromY;
    private long began;
    private boolean shown;
    UiSlideMotion(UiSlideSource source, boolean settled, long now, int millis) {
        this.source = source; shown = true;
        fromX = settled ? source.shownX() : source.hiddenX(); fromY = settled ? source.shownY() : source.hiddenY();
        began = settled ? now - millis * 1_000_000L : now;
    }
    boolean shown() { return shown; }
    void show(boolean next, long now, int millis) {
        if (shown == next) return;
        int x = x(now, millis), y = y(now, millis);
        fromX = x; fromY = y; began = now; shown = next;
    }
    boolean moving(long now, int millis) { return now - began < millis * 1_000_000L; }
    int x(long now, int millis) { return at(fromX, shown ? source.shownX() : source.hiddenX(), now, millis); }
    int y(long now, int millis) { return at(fromY, shown ? source.shownY() : source.hiddenY(), now, millis); }
    private int at(int from, int to, long now, int millis) {
        if (!moving(now, millis)) return to;
        double passed = (now - began) / (millis * 1_000_000.0);
        return to - (int)((1 - progress(passed, shown)) * (to - from));
    }
    public static double progress(double passed, boolean shown) {
        return shown ? (1 - 1 / ((1 + 4 * passed) * (1 + 4 * passed))) / (1 - 1 / 25.0) : passed * passed * passed * passed;
    }
}
