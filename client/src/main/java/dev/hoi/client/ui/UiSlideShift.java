package dev.hoi.client.ui;

public record UiSlideShift(int x, int y) {
    public static final UiSlideShift NONE = new UiSlideShift(0, 0);
    public boolean moved() { return x != 0 || y != 0; }
}
