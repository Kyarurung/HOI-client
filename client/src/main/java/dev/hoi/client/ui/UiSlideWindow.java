package dev.hoi.client.ui;

public record UiSlideWindow(UiSlideSource source, float scale, int left, int top, int right, int bottom) {
    public static UiSlideWindow at(UiSlideSource source, UiMenuStyle.Frame frame, int left, int top, int width, int bottom) {
        return new UiSlideWindow(source, frame.scale(), left, top, left + width, bottom);
    }
    public static UiSlideWindow panel(UiSlideSource source, UiMenuStyle.Frame frame, int right, int bottom) {
        return new UiSlideWindow(source, frame.scale(), Math.min(0, frame.ix(0)), frame.iy(0), right, bottom);
    }
    boolean contains(double x, double y) { return x >= left && x < right && y >= top && y < bottom; }
}
