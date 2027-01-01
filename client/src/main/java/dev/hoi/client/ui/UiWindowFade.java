package dev.hoi.client.ui;

import dev.hoi.client.mixin.gui.GuiRenderStateAccess;
import dev.hoi.client.screen.agency.AgencyCandidates;
import dev.hoi.client.screen.commander.CommanderAirAces;
import dev.hoi.client.screen.commander.CommanderAirCreation;
import dev.hoi.client.screen.commander.CommanderCaptivity;
import dev.hoi.client.screen.commander.CommanderConfirmation;
import dev.hoi.client.screen.commander.CommanderOfficerRoster;
import dev.hoi.client.screen.commander.CommanderRoster;
import dev.hoi.client.screen.commander.CommanderTraits;
import dev.hoi.client.screen.dialog.DialogCompletion;
import dev.hoi.client.screen.dialog.DialogLeaseNotification;
import dev.hoi.client.screen.dialog.DialogPeacePopup;
import dev.hoi.client.screen.dialog.DialogProposal;
import dev.hoi.client.screen.dialog.DialogScreen;
import dev.hoi.client.screen.diplomacy.DiplomacyWorldTension;
import dev.hoi.client.screen.doctrine.DoctrineScreen;
import dev.hoi.client.screen.research.ResearchScreen;
import dev.hoi.client.screen.ScreenKoreanMusic;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

public final class UiWindowFade {
    private static final class Fade {
        private double from;
        private long began;
        private boolean shown = true, screen;
        private int millis, seen;
        private Screen owner;
        private UiSlideRecording picture;
        private double alpha() { return UiWindowFade.alpha(from, shown, now - began, UiPanelSlide.millis == 0 ? 0 : millis); }
        private void show(boolean next) {
            if (shown == next) return;
            from = alpha(); began = now; shown = next;
        }
    }
    private static final int FRAMES = 60;
    private static final Map<Object, Fade> fades = new LinkedHashMap<>();
    private static long now;
    private static int turn;
    private static boolean fresh = true;
    private UiWindowFade() {}
    static double alpha(double from, boolean shown, long nanos, int millis) {
        if (millis <= 0) return shown ? 1 : 0;
        double frames = nanos / 1e9 * FRAMES, moved = frames * (frames + 1) / 2 / FRAMES / (millis / 1000.0);
        return Math.clamp(shown ? from + moved : from - moved, 0, 1);
    }
    static int millis(Screen screen) {
        return switch (screen) {
            case CommanderConfirmation ignored -> 200;
            case DialogCompletion ignored -> 200;
            case DialogLeaseNotification ignored -> 200;
            case DialogPeacePopup ignored -> 200;
            case DialogProposal ignored -> 200;
            case CommanderAirCreation ignored -> 200;
            case CommanderAirAces ignored -> 20;
            case CommanderRoster ignored -> 500;
            case CommanderOfficerRoster ignored -> 500;
            case CommanderTraits ignored -> 500;
            case CommanderCaptivity ignored -> 500;
            case AgencyCandidates ignored -> 500;
            case DiplomacyWorldTension ignored -> 200;
            case ScreenKoreanMusic ignored -> 200;
            case DoctrineScreen ignored -> 400;
            case ResearchScreen ignored -> 400;
            default -> 0;
        };
    }
    public static int millis(String layer) {
        return switch (layer) {
            case "hoi:division_window", "hoi:ship_window", "hoi:air_wing_window", "hoi:force_window" -> 300;
            case "hoi:combat_log" -> 400;
            default -> 0;
        };
    }
    static Object key(Screen screen) {
        return screen instanceof DialogCompletion || screen instanceof DialogLeaseNotification || screen instanceof DialogPeacePopup || screen instanceof DialogProposal
                ? screen.getClass().getName() + "/" + ((DialogScreen)screen).view().token() : screen.getClass();
    }
    static void frame(boolean reset) {
        now = UiPanelSlide.clock.getAsLong(); turn++;
        if (reset) { fades.clear(); fresh = true; }
    }
    public static void draw(String key, int millis, GuiGraphicsExtractor g, Runnable draw) { draw(key, millis, false, g, draw); }
    static void draw(Object key, int millis, boolean screen, GuiGraphicsExtractor g, Runnable draw) {
        var recording = UiPanelSlide.record(g, draw);
        boolean open = !recording.empty();
        var fade = fades.get(key);
        if (fade == null) {
            if (!open) return;
            fades.put(key, fade = new Fade());
            fade.from = fresh ? 1 : 0; fade.began = now;
        }
        fade.screen = screen; fade.owner = shown(); fade.seen = turn; fade.millis = millis;
        fade.show(open);
        if (open) fade.picture = recording;
        var state = ((GuiRenderStateAccess)g).hoiRenderState();
        double alpha = fade.alpha();
        if (!open) { leave(key, fade, g); return; }
        Runnable replay = () -> recording.replay(state, alpha, false);
        if (screen && state instanceof UiSlideRecording outer) outer.still(replay); else replay.run();
    }
    private static Screen shown() { return Minecraft.getInstance().gui.screen(); }
    private static void leave(Object key, Fade fade, GuiGraphicsExtractor g) {
        double alpha = fade.alpha();
        if (alpha <= 0) { fades.remove(key); return; }
        fade.picture.replay(((GuiRenderStateAccess)g).hoiRenderState(), alpha, true);
    }
    public static void leaving(GuiGraphicsExtractor g) {
        fresh = false;
        for (var entry : List.copyOf(fades.entrySet())) {
            var fade = entry.getValue();
            if (fade.seen == turn) continue;
            if (!fade.screen && fade.owner != shown()) { fades.remove(entry.getKey()); continue; }
            ((GuiRenderStateAccess)g).hoiRenderState().nextStratum();
            fade.show(false);
            leave(entry.getKey(), fade, g);
        }
    }
}
