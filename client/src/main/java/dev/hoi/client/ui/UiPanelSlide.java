package dev.hoi.client.ui;

import dev.hoi.client.mixin.gui.GuiRenderStateAccess;
import dev.hoi.client.network.NetworkScreens;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.dialog.DialogStack;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.hud.HudAlertBar;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.protocol.menu.MenuTab;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

public final class UiPanelSlide {
    public interface SlidePanel { List<UiSlideWindow> slideWindows(); }
    public record SlidePointer(double x, double y, boolean blocked) {}
    private static final class Slide {
        private final UiSlideMotion motion;
        private List<UiSlideWindow> windows;
        private UiSlideRecording picture;
        private List<UiSlideWindow> around = List.of();
        private boolean open;
        private Slide(UiSlideMotion motion) { this.motion = motion; }
        private int dx() { return Math.round((motion.x(now, millis) - windows.getFirst().source().shownX()) * windows.getFirst().scale()); }
        private int dy() { return Math.round((motion.y(now, millis) - windows.getFirst().source().shownY()) * windows.getFirst().scale()); }
        private boolean moving() { return motion.moving(now, millis); }
        private boolean resting() { return motion.shown() && !moving(); }
        private boolean contains(double x, double y) { return windows.stream().anyMatch(window -> window.contains(x, y)); }
    }
    private static final int EDGE = 16;
    static LongSupplier clock = System::nanoTime;
    static int millis = UiSlideSource.MILLIS;
    private static final Map<UiSlideSource, Slide> slides = new EnumMap<>(UiSlideSource.class);
    private static long now;
    private static int width, height;
    private static boolean fresh = true, departed;
    private static MenuTab awaited;
    private static double shiftX, shiftY;
    private UiPanelSlide() {}
    static ScreenRectangle screen() { return new ScreenRectangle(0, 0, width, height); }
    private static List<UiSlideWindow> windows(Screen screen) { return screen instanceof SlidePanel panel ? panel.slideWindows() : List.of(); }
    private static Screen shown() { return Minecraft.getInstance().gui.screen(); }
    private static boolean full(Screen screen) { return HudVisibility.own(screen) && !(screen instanceof MapCursor) && !(screen instanceof HudVisibility.HudWindow) && windows(screen).isEmpty(); }
    private static Screen beneath(Screen screen) { return screen instanceof HudVisibility.HudWindow window ? window.backdrop() : null; }
    public static void rest() { slides.clear(); fresh = true; UiWindowFade.frame(true); }
    public static void frame() {
        var client = Minecraft.getInstance();
        departed = false;
        boolean resized = client.getWindow().getGuiScaledWidth() != width || client.getWindow().getGuiScaledHeight() != height;
        UiWindowFade.frame(client.level == null || resized);
        if (client.level == null) { slides.clear(); fresh = true; awaited = null; return; }
        if (resized) { slides.clear(); fresh = true; width = client.getWindow().getGuiScaledWidth(); height = client.getWindow().getGuiScaledHeight(); }
        var open = open();
        awaited = NetworkScreens.awaited();
        if (awaited != null && open.containsKey(UiSlideSource.of(awaited))) awaited = null;
        update(open, awaited == null ? null : awaitedWindow());
    }
    private static Map<UiSlideSource, List<UiSlideWindow>> open() {
        var open = new EnumMap<UiSlideSource, List<UiSlideWindow>>(UiSlideSource.class);
        for (var screen = shown(); HudVisibility.own(screen); screen = beneath(screen))
            for (var window : windows(screen)) open.computeIfAbsent(window.source(), source -> new ArrayList<>()).add(window);
        return open;
    }
    static void update(Map<UiSlideSource, List<UiSlideWindow>> open, UiSlideWindow waiting) {
        now = clock.getAsLong();
        for (var source : UiSlideSource.values()) {
            var windows = open.get(source);
            boolean wanted = waiting == null ? windows != null : waiting.source() == source;
            var slide = slides.get(source);
            if (slide == null) {
                if (windows == null && !wanted) continue;
                slide = new Slide(new UiSlideMotion(source, fresh, now, millis));
                slides.put(source, slide);
            }
            slide.open = windows != null;
            if (wanted && waiting != null) slide.windows = List.of(waiting);
            else if (windows != null) slide.windows = windows;
            slide.motion.show(wanted, now, millis);
            if (!wanted && !slide.moving() && windows == null) slides.remove(source);
        }
        fresh = false;
    }
    private static UiSlideWindow awaitedWindow() {
        int pane = UiPanelLayout.width(awaited, width);
        return UiSlideWindow.panel(UiSlideSource.of(awaited), UiMenuStyle.frame(UiMenuStyle.window(awaited), width, pane), pane, height);
    }
    public static boolean toggle(MenuTab tab) {
        boolean waiting = NetworkScreens.awaited() == tab;
        if (!waiting && (NetworkScreens.awaited() != null || !open().containsKey(UiSlideSource.of(tab)))) return false;
        NetworkScreens.cancelOpen();
        var content = DialogCoordinator.contentScreen();
        while (content instanceof HudVisibility.HudWindow) {
            content.onClose();
            var next = DialogCoordinator.contentScreen();
            if (next == content) return true;
            content = next;
        }
        if (content != null) content.onClose();
        return true;
    }
    public static void still(GuiGraphicsExtractor g, Runnable draw) {
        if (((GuiRenderStateAccess)g).hoiRenderState() instanceof UiSlideRecording recording) recording.still(draw);
        else draw.run();
    }
    static UiSlideRecording record(GuiGraphicsExtractor g, Runnable draw) {
        var access = (GuiRenderStateAccess)g;
        var state = access.hoiRenderState();
        var recording = new UiSlideRecording();
        access.hoiRenderState(recording);
        try { draw.run(); } finally { access.hoiRenderState(state); }
        return recording;
    }
    public static void render(Screen screen, GuiGraphicsExtractor g, Runnable draw) {
        var windows = windows(screen);
        if (windows.isEmpty()) {
            int fade = UiWindowFade.millis(screen);
            if (fade > 0) UiWindowFade.draw(UiWindowFade.key(screen), fade, true, null, 0, g, draw); else still(g, draw);
            if (screen == shown() && full(screen)) awaiting(g);
            return;
        }
        var recording = record(g, draw);
        boolean moving = false;
        for (var window : windows) {
            var slide = slides.get(window.source());
            if (slide == null) continue;
            slide.picture = recording; slide.around = windows;
            moving |= !slide.resting();
        }
        var state = ((GuiRenderStateAccess)g).hoiRenderState();
        boolean away = moving;
        Runnable replay = () -> { if (away) moved(recording, windows, state, g); else recording.replay(state); };
        if (state instanceof UiSlideRecording outer) outer.still(replay); else replay.run();
    }
    private static void moved(UiSlideRecording recording, List<UiSlideWindow> windows, GuiRenderState state, GuiGraphicsExtractor g) {
        var sources = windows.stream().map(UiSlideWindow::source).distinct().toList();
        for (boolean panel : new boolean[]{false, true}) for (var source : sources) {
            var slide = slides.get(source);
            if (source.panel() == panel && slide != null && !slide.resting()) depart(slide, recording, windows, state);
        }
        awaiting(g);
        recording.replayStill(state, area -> {
            var slide = slides.get(owner(area, windows));
            return slide != null && !slide.resting();
        });
    }
    private static void depart(Slide slide, UiSlideRecording recording, List<UiSlideWindow> windows, GuiRenderState state) {
        if (!slide.motion.shown() && !slide.moving()) return;
        var source = slide.windows.getFirst().source();
        Predicate<ScreenRectangle> own = area -> owner(area, windows) == source;
        recording.replay(state, slide.dx(), slide.dy(), own);
        state.nextStratum();
    }
    static UiSlideSource owner(ScreenRectangle area, List<UiSlideWindow> windows) {
        double x = area.left() + area.width() / 2.0, y = area.top() + area.height() / 2.0;
        UiSlideWindow panel = null;
        for (var window : windows) {
            if (!window.source().panel() && window.contains(x, y) && area.width() <= window.right() - window.left() + 2 * EDGE && area.height() <= window.bottom() - window.top() + 2 * EDGE) return window.source();
            if (window.source().panel() && (panel == null || window.right() > panel.right())) panel = window;
        }
        if (panel != null) return area.left() < panel.right() ? panel.source() : null;
        return windows.stream().filter(window -> area.left() >= window.left() - EDGE && area.right() <= window.right() + EDGE && area.top() >= window.top() - EDGE && area.bottom() <= window.bottom() + EDGE)
                .map(UiSlideWindow::source).findFirst().orElse(null);
    }
    public static void departing(GuiGraphicsExtractor g) {
        if (departed) return;
        departed = true;
        if (slides.isEmpty()) return;
        var state = ((GuiRenderStateAccess)g).hoiRenderState();
        boolean covered = false;
        for (boolean panel : new boolean[]{false, true}) for (var entry : slides.entrySet()) {
            var slide = entry.getValue();
            covered |= slide.open;
            if (entry.getKey().panel() == panel && !slide.open && !slide.motion.shown() && slide.picture != null) depart(slide, slide.picture, slide.around, state);
        }
        if (!covered && !full(shown())) awaiting(g);
    }
    private static void awaiting(GuiGraphicsExtractor g) {
        if (awaited == null) return;
        var window = awaitedWindow();
        var slide = slides.get(window.source());
        var style = UiMenuStyle.window(awaited);
        slide.picture = record(g, () -> UiMenuStyle.window(g, style, UiMenuStyle.frame(style, width, window.right()), height));
        slide.around = List.of(window);
        depart(slide, slide.picture, slide.around, ((GuiRenderStateAccess)g).hoiRenderState());
    }
    public static SlidePointer pointer(double x, double y) {
        if (slides.values().stream().allMatch(Slide::resting) || y < HudMenuBar.height(width) || HudAlertBar.covers(x, y)
                || Minecraft.getInstance().gui.screen() instanceof DialogStack stack && stack.covers(x, y)) return new SlidePointer(x, y, false);
        return through(x, y);
    }
    static SlidePointer through(double x, double y) {
        for (boolean panel : new boolean[]{true, false}) for (var entry : slides.entrySet()) {
            var slide = entry.getValue();
            if (entry.getKey().panel() != panel || !slide.open || !slide.motion.shown()) continue;
            if (slide.contains(x - slide.dx(), y - slide.dy())) return new SlidePointer(x - slide.dx(), y - slide.dy(), false);
        }
        return new SlidePointer(x, y, slides.values().stream().anyMatch(slide -> slide.open && !slide.resting() && slide.contains(x, y)));
    }
    public static void hover(SlidePointer pointer, double x, double y, Runnable draw) {
        shiftX = pointer.blocked() ? 0 : x - pointer.x(); shiftY = pointer.blocked() ? 0 : y - pointer.y();
        try { draw.run(); } finally { shiftX = 0; shiftY = 0; }
    }
    public static org.joml.Matrix3x2f hovered(org.joml.Matrix3x2fc pose) { return new org.joml.Matrix3x2f(pose).translateLocal((float)shiftX, (float)shiftY); }
}
