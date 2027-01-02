package dev.hoi.client.screen.peace;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.map.agency.AgencyRaidHud;
import dev.hoi.client.map.commander.CommanderBattleMarkers;
import dev.hoi.client.screen.commander.CommanderConfirmation;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.UiDiplomacyAssets;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.country.CountryDisplays;
import dev.hoi.client.ui.country.CountryFlags;
import dev.hoi.client.ui.tooltip.TooltipKeywordIcons;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.protocol.peace.PeacePayloads;
import dev.hoi.protocol.peace.PeaceView;
import dev.hoi.protocol.peace.PeaceView.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public final class PeaceScreen extends Screen {
    private static final String ART = "diplomacy/peace/";
    private static final int ROW = 29, LEFT = 0, RIGHT = 1, POPUP = 2, WHITE = 0xFFFFFFFF;
    private static final List<Kind> ORDER = List.of(Kind.TAKE_STATES, Kind.LIBERATE, Kind.PUPPET, Kind.TAKE_NAVY);
    private static final List<Extra> STACKS = List.of(Extra.DEMILITARIZED_ZONE, Extra.RESOURCE_RIGHTS, Extra.WAR_REPARATION, Extra.DISMANTLE_INDUSTRY);
    private static final List<String> PARTS = List.of("BASE", "BUILDINGS", "RESOURCES", "MANPOWER");
    private static final Map<Kind, String> ACTIONS = Map.of(Kind.TAKE_STATES, "politics/occupied_active", Kind.LIBERATE, "politics/collaboration_active", Kind.PUPPET, ART + "puppet",
            Kind.TAKE_NAVY, "intel/source/gfx_repair_ships_icon/frame_0");
    private static final Map<Extra, String> EXTRAS = Map.of(Extra.DEMILITARIZED_ZONE, ART + "demilitarize", Extra.RESOURCE_RIGHTS, "keywords/source/resources_to_market_icon",
            Extra.WAR_REPARATION, "keywords/source/industry_texticon", Extra.DISMANTLE_INDUSTRY, ART + "dismantle");
    private static final PeaceSelection SELECTION = new PeaceSelection();
    private static final Set<String> SHOWN = new HashSet<>();
    private static PeaceView latest;
    private static PeaceAreas areas;
    private record Hit(float x, float y, float w, float h, Supplier<String> tooltip, Runnable left, Runnable right) {
        boolean contains(double px, double py) { return px >= x && px < x + w && py >= y && py < y + h; }
    }
    private record Entry(Demand demand, long cost, Claim claim, PeaceSelection.Pick pick) {}
    private enum Popup { NONE, CONTESTED, SELECTED }
    private final UiDiplomacyAssets assets = new UiDiplomacyAssets();
    private final List<Hit> hits = new ArrayList<>();
    private final Set<String> toggled = new HashSet<>();
    private final Set<Integer> checked = new HashSet<>();
    private final int[] scroll = new int[3];
    private final UiScrollBar[] bars = new UiScrollBar[3];
    private final float[][] lists = new float[3][];
    private Set<Integer> contestedPlaces = Set.of(), unresolvedPlaces = Set.of();
    private Map<Integer, Claim> standingClaims = Map.of();
    private Popup popup = Popup.NONE;
    private String conference;
    private int turn, dragging = -1, hovered = -1;
    private boolean beneficiaries, moving, waiting;
    private GuiGraphicsExtractor g;
    private float k = .5f, wide = 1920, high = 1080, clipTop = Float.NEGATIVE_INFINITY, clipBottom = Float.POSITIVE_INFINITY, popupX = Float.NaN, popupY;
    PeaceScreen() {
        super(net.minecraft.client.Minecraft.getInstance(), dev.hoi.client.ui.UiNativeFont.VCR02_14.font(), Component.empty());
        var view = latest;
        conference = view.conference();
        turn = view.turn();
        if (view.acting() && !SELECTION.unresolved(view).isEmpty()) popup = Popup.CONTESTED;
    }
    public static void register() {
        PeacePayloads.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(PeacePayloads.Response.TYPE, (packet, context) -> {
            PeaceView view;
            try {
                view = packet.view();
            } catch (RuntimeException error) {
                org.slf4j.LoggerFactory.getLogger(PeaceScreen.class).warn("Ignoring an invalid peace conference view", error);
                return;
            }
            accept(view);
        });
        ClientPlayNetworking.registerGlobalReceiver(PeacePayloads.Area.TYPE, (packet, context) -> {
            var level = Minecraft.getInstance().level;
            if (level != null) areas = new PeaceAreas(level.dimension().identifier().toString(), packet);
        });
        ClientTickEvents.END_CLIENT_TICK.register(PeaceScreen::update);
    }
    public static void reset() {
        latest = null;
        areas = null;
        SHOWN.clear();
        SELECTION.reset();
    }
    public static PeaceAreas areas() {
        var view = latest;
        var area = areas;
        return view != null && area != null && area.conference().equals(view.conference()) && current() != null ? area : null;
    }
    private static PeaceScreen current() {
        var screen = Minecraft.getInstance().gui.screen();
        if (screen instanceof CommanderConfirmation confirmation) screen = confirmation.backdrop();
        return screen instanceof PeaceScreen peace ? peace : null;
    }
    static PeaceSelection selection() { return SELECTION; }
    static void accept(PeaceView view) {
        var screen = current();
        if (view == null) {
            latest = null;
            areas = null;
            SELECTION.clear();
            if (screen != null) close(Minecraft.getInstance());
            return;
        }
        if (areas != null && !areas.conference().equals(view.conference())) areas = null;
        latest = view;
        SELECTION.sync(view);
        if (screen != null) screen.updated(view);
    }
    private static void close(Minecraft client) { client.gui.setScreen(AgencyRaidHud.active() ? new MapCursor() : null); }
    private static void update(Minecraft client) {
        var view = latest;
        var screen = current();
        boolean mine = view != null && view.country().equals(ClientCampaignHud.country());
        var me = mine ? view.winner(view.country()) : null;
        if (screen != null) {
            if (!mine || me != null && me.left()) close(client);
            return;
        }
        if (!mine || !AgencyRaidHud.active() || client.gui.screen() != null && !(client.gui.screen() instanceof MapCursor)) return;
        if (me != null ? me.left() : view.role() != Role.LOSER || SHOWN.contains(view.conference())) return;
        if (SHOWN.add(view.conference())) AudioUiSounds.play("ui.peace.conference");
        client.gui.setScreen(new PeaceScreen());
    }
    private void updated(PeaceView view) {
        waiting = false;
        if (view.conference().equals(conference) && view.turn() == turn) return;
        conference = view.conference();
        turn = view.turn();
        checked.clear();
        popup = Popup.NONE;
        if (view.acting() && !SELECTION.unresolved(view).isEmpty()) {
            show(Popup.CONTESTED);
            AudioUiSounds.play("ui.peace.contested_bid");
        } else AudioUiSounds.play("ui.peace.new_turn");
    }
    public boolean allowsMovement() { return popup == Popup.NONE; }
    @Override protected void init() {
        k = Math.min(.5f, Math.min(width / 1280f, height / 720f));
        wide = width / k;
        high = height / k;
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() {
        InputSidebarMovement.release(minecraft);
        assets.clear();
    }
    @Override public void onClose() {
        if (popup != Popup.NONE) {
            AudioUiSounds.play("ui.close");
            popup = Popup.NONE;
            checked.clear();
            return;
        }
        var view = latest;
        var me = view == null ? null : view.winner(view.country());
        minecraft.gui.setScreen(me != null && !me.left() ? new PauseScreen(true) : AgencyRaidHud.active() ? new MapCursor() : null);
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE) {
            onClose();
            return true;
        }
        return allowsMovement() && InputSidebarMovement.consumes(minecraft, event) || super.keyPressed(event);
    }
    @Override public boolean keyReleased(KeyEvent event) { return allowsMovement() && InputSidebarMovement.consumes(minecraft, event) || super.keyReleased(event); }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        int button = event.button();
        if (button == InputConstants.MOUSE_BUTTON_LEFT) for (int i = 0; i < bars.length; i++) {
            var bar = bars[i];
            if (bar == null || !bar.contains(mx, my)) continue;
            if (bar.arrow(my)) scroll[i] = bar.step(my, scroll[i], ROW);
            else {
                dragging = i;
                scroll[i] = bar.offset(my);
            }
            return true;
        }
        var hit = hitAt(mx, my);
        if (hit != null) {
            var action = button == InputConstants.MOUSE_BUTTON_LEFT ? hit.left() : button == InputConstants.MOUSE_BUTTON_RIGHT ? hit.right() : null;
            if (action != null) action.run();
            return true;
        }
        var view = latest;
        if (popup == Popup.NONE && view != null && hovered >= 0 && button == InputConstants.MOUSE_BUTTON_LEFT) {
            var offer = offerAt(view, hovered);
            if (offer != null) press(view, offer);
            return true;
        }
        return popup != Popup.NONE || super.mouseClicked(event, doubleClick);
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging >= 0 && bars[dragging] != null) {
            scroll[dragging] = bars[dragging].offset(event.y());
            return true;
        }
        if (moving) {
            popupX += (float) (dx / k);
            popupY += (float) (dy / k);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        boolean active = dragging >= 0 || moving;
        dragging = -1;
        moving = false;
        return active || super.mouseReleased(event);
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        for (int i = lists.length - 1; i >= 0; i--) {
            var region = lists[i];
            if (region == null || x < region[0] || x >= region[2] || y < region[1] || y >= region[3]) continue;
            scroll[i] = Math.clamp(scroll[i] - Math.round(vertical * ROW), 0, bars[i] == null ? 0 : bars[i].maximum());
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
        var view = latest;
        if (view == null) return;
        g = graphics;
        hits.clear();
        assets.beginFrame();
        Arrays.fill(bars, null);
        Arrays.fill(lists, null);
        var contested = new HashSet<Integer>();
        var standing = new HashMap<Integer, Claim>();
        for (var claim : view.claims()) if (claim.contested()) contested.add(claim.demand().place()); else standing.putIfAbsent(claim.demand().place(), claim);
        contestedPlaces = contested;
        standingClaims = standing;
        unresolvedPlaces = SELECTION.unresolved(view).stream().map(offer -> offer.demand().place()).collect(Collectors.toSet());
        var colors = colors(view);
        markers(view);
        g.nextStratum();
        top(view);
        sliding("peace/left", dev.hoi.client.ui.UiSlideSource.PEACE_ACTIONS, LEFT, () -> left(view));
        centre(view);
        sliding("peace/right", dev.hoi.client.ui.UiSlideSource.PEACE_DEMANDS, RIGHT, () -> right(view));
        waitWindow(view);
        if (popup != Popup.NONE) {
            hits.clear();
            Arrays.fill(bars, null);
            Arrays.fill(lists, null);
            dev.hoi.client.ui.UiWindowFade.draw("peace/popup", 200, g, () -> popup(view));
        }
        var hit = hitAt(mx, my);
        var area = areas();
        hovered = hit == null && popup == Popup.NONE && area != null ? area.placeAt(mx, my, width, height, colors.keySet()) : -1;
        if (area != null) area.paint(colors, hovered);
        String tooltip = hit != null ? hit.tooltip().get() : hovered >= 0 ? placeTooltip(view, hovered) : "";
        if (!tooltip.isEmpty()) Tooltips.draw(g, tooltip, mx, my);
    }
    private void sliding(String key, dev.hoi.client.ui.UiSlideSource source, int list, Runnable draw) {
        int first = hits.size();
        var shift = dev.hoi.client.ui.UiWindowFade.slide(key, source, 0, k, g, draw);
        if (!shift.moved()) return;
        bars[list] = null; lists[list] = null;
        for (int i = first; i < hits.size(); i++) { var hit = hits.get(i); hits.set(i, new Hit(hit.x() + shift.x(), hit.y() + shift.y(), hit.w(), hit.h(), hit.tooltip(), hit.left(), hit.right())); }
    }
    private Map<Integer, Integer> colors(PeaceView view) {
        var colors = new LinkedHashMap<Integer, Integer>();
        for (int place : unresolvedPlaces) colors.put(place, 0xFF0000);
        for (var offer : view.offers()) {
            int place = offer.demand().place();
            if (colors.containsKey(place)) continue;
            colors.put(place, switch (SELECTION.click(view, offer)) {
                case CONTESTED -> 0xFF0000;
                case CHANGE_TARGET -> 0x00CC80;
                case ADD_STACKABLE -> 0xFFFF00;
                case CANCEL, REMOVE_STACKABLE, OVERLAPPING -> 0x0000FF;
                case SELECT, TOO_EXPENSIVE -> 0x00FF00;
                case NONE -> SELECTION.pick(place) != null || offer.held() ? 0x0000FF : 0x00FF00;
            });
        }
        return colors;
    }
    private void markers(PeaceView view) {
        var area = areas();
        if (area == null) return;
        var camera = minecraft.gameRenderer.mainCamera();
        var matrix = camera.getViewRotationProjectionMatrix(new Matrix4f());
        var forward = new Vector3f(camera.forwardVector());
        var position = camera.position();
        var claims = new LinkedHashMap<Integer, List<Claim>>();
        for (var claim : view.claims()) claims.computeIfAbsent(claim.demand().place(), unused -> new ArrayList<>()).add(claim);
        var prices = new LinkedHashMap<Integer, Long>();
        for (var offer : view.offers()) prices.putIfAbsent(offer.demand().place(), SELECTION.price(view, offer));
        var places = new LinkedHashSet<>(prices.keySet());
        places.addAll(claims.keySet());
        for (int place : places) {
            var anchor = area.anchor(place);
            var at = anchor == null ? null : CommanderBattleMarkers.project(g, matrix, position, forward, anchor);
            if (at != null) marker(view, place, claims.getOrDefault(place, List.of()), prices.getOrDefault(place, 0L), at[0] / k - 55, at[1] / k - 32);
        }
    }
    private void marker(PeaceView view, int place, List<Claim> claims, long price, float ox, float oy) {
        var resources = claims.isEmpty() ? List.copyOf(view.places().get(place).resources().entrySet()) : List.<Map.Entry<String, Integer>>of();
        tile(ART + "map_icon", ox, oy + 17, 110, 30 + 23 * ((resources.size() + 1) / 2), 12);
        if (claims.isEmpty()) text("£victory_points " + price, ox, oy + 23, 100, 24, 0, WHITE);
        else image(ART + "conf_icons/frame_" + (claims.stream().anyMatch(Claim::contested) ? 2 : 0), ox + 41, oy + 23);
        for (int i = 0; i < resources.size(); i++) text(resources.get(i).getKey() + " " + resources.get(i).getValue(), ox + 8 + i % 2 * 48, oy + 42 + i / 2 * 23, 45, 23, -1, WHITE);
        var tags = claims.stream().map(Claim::country).distinct().toList();
        float step = tags.size() > 3 ? 74f / (tags.size() - 1) : 26, start = tags.size() > 3 ? ox : ox + 50 - tags.size() * 13;
        for (int i = 0; i < tags.size(); i++) flag(tags.get(i), start + i * step + 3, oy + 2);
    }
    private void top(PeaceView view) {
        float window = (float) Math.floor(wide * 1.02f) + 20;
        blockTile("commander/commands/tiled_peace_upper_bar/frame_0", -20, -3, window, 96, 52);
        blocker(-20, -3, window, 96);
        image(ART + "top_art", (float) Math.floor(window / 2) - 315, -3);
        var me = view.winner(view.country());
        if (me == null || me.left()) return;
        boolean taken = me.done() || !SELECTION.picks().isEmpty();
        button(UiNativeFont.VCR02_16, "mio/ui/gfx_button_261x34/frame_0", window - 340, 37, 261, 34, label("PEACE_DONE"), !taken && !waiting,
                (taken ? label("PEACE_DONE_HAS_TAKEN_ACTION") + "\n" : "") + label("PEACE_DONE_DESC"), () -> {
                    AudioUiSounds.play("ui.confirm");
                    leave();
                });
    }
    private void leave() {
        var dialog = new DialogView("", 0, DialogView.Kind.COMMANDER, label("PEACE_DONE_POPUP_TITLE"), "", label("PEACE_DONE_POPUP_DESCRIPTION"), "", "", "", List.of(),
                List.of(new DialogView.Choice("cancel", UiCommandLabels.text("PDXO_CANCEL", "취소"), ""), new DialogView.Choice("ok", "OK", "")));
        var confirmation = new CommanderConfirmation(dialog, (ignored, choice) -> {
            minecraft.gui.setScreen(this);
            if (!choice.equals("ok")) return;
            waiting = true;
            send(PeacePayloads.Action.LEAVE, List.of(), List.of());
        });
        confirmation.backdrop(this);
        minecraft.gui.setScreen(confirmation);
    }
    private void left(PeaceView view) {
        blockTile("diplomacy/dialog/panel_plain", -3, 87, 340, 290, 64);
        blocker(-3, 87, 340, 290);
        image(ART + "header", 7, 97);
        text(UiNativeFont.VCR02_16, label(switch (view.role()) {
            case WINNER -> "PEACE_MAKE_DEMANDS_LABEL";
            case LOSER -> "PEACE_DEFEATED_ACTIONS_LABEL";
            case OTHER -> "PEACE_THIRDPARTY_ACTIONS_LABEL";
        }), 7, 103, 319, 29, 0, WHITE);
        tile(ART + "description", 2, 145, 330, 75, 16);
        String action = view.actions().stream().filter(choice -> choice.kind() == view.focus().action()).map(Choice::name).findFirst().orElse("");
        paragraph(switch (view.role()) {
            case WINNER -> label("PEACE_FILTER_DEMANDS_DESCRIPTION", "ACTION", action);
            case LOSER -> label("PEACE_DEFEATED_ACTIONS_DESCRIPTION");
            case OTHER -> label("PEACE_THIRDPARTY_ACTIONS_DESCRIPTION");
        }, 12, 155, 270, -1, WHITE);
        blockTile("commander/commands/tiled_window_thin_border2/frame_0", 0, 217, 335, 155, 64);
        text(label("PEACE_BID_ACTIONS"), 15, 227, 300, 16, -1, WHITE);
        var actions = view.actions().stream().sorted(Comparator.comparingInt(choice -> ORDER.indexOf(choice.kind()))).toList();
        for (int i = 0; i < actions.size(); i++) action(view, actions.get(i), 15 + i * 50);
        if (actions.stream().anyMatch(choice -> choice.kind() == Kind.PUPPET)) {
            text(label("PEACE_STACKABLE_BID_ACTIONS"), 15, 292, 300, 16, -1, WHITE);
            for (int i = 0; i < STACKS.size(); i++) extra(view, STACKS.get(i), 15 + i * 50);
        }
        list(view);
    }
    private void action(PeaceView view, Choice choice, float ox) {
        boolean current = choice.kind() == view.focus().action(), enabled = choice.count() > 0;
        String background = ART + "action_button/frame_" + (current ? 1 : 0), icon = ACTIONS.get(choice.kind());
        float iy = choice.kind() == Kind.TAKE_NAVY ? 13 : 7;
        if (enabled) {
            image(background, ox, 247);
            image(icon, ox + 7, 247 + iy);
        } else {
            gray(background, ox, 247);
            gray(icon, ox + 7, 247 + iy);
        }
        hit(ox, 247, 46, 46, choice.name() + "\n" + (enabled ? choice.description() : label("PEACE_BID_ACTION_DISABLED_NO_ITEM")), enabled && !current ? () -> {
            AudioUiSounds.play("ui.confirm");
            focus(view.focus().viewer(), choice.kind(), view.focus().taker());
        } : null, null);
    }
    private void extra(PeaceView view, Extra extra, float ox) {
        var addition = view.additions().stream().filter(value -> value.extra() == extra).findFirst().orElse(null);
        if (addition == null) return;
        boolean puppet = view.focus().action() == Kind.PUPPET, items = view.offers().stream().anyMatch(offer -> view.places().get(offer.demand().place()).extras().contains(extra));
        boolean enabled = puppet && items && view.acting();
        String background = ART + "action_button/frame_" + (SELECTION.stack().contains(extra) ? 1 : 0);
        if (enabled) {
            image(background, ox, 312);
            image(EXTRAS.get(extra), ox + 13, 324);
        } else {
            gray(background, ox, 312);
            gray(EXTRAS.get(extra), ox + 13, 324);
        }
        hit(ox, 312, 46, 46, label("PEACE_STACK_WITH", "ACTION", addition.name()) + "\n"
                + (!puppet ? label("PEACE_STACKABLE_ACTION_DISABLED_NOT_RELEVANT_PRIMARY") : !items ? label("PEACE_BID_ACTION_DISABLED_NO_ITEM") : addition.description()), enabled ? () -> {
                    AudioUiSounds.play("ui.confirm");
                    SELECTION.toggle(extra);
                } : null, null);
    }
    private void list(PeaceView view) {
        float bottom = high - 92;
        blockTile("diplomacy/dialog/panel_dark", -3, 370, 340, high - 447, 64);
        blockTile("politics/choice/overlay/frame_0", -3, 370, 340, high - 447, 144);
        blocker(-3, 370, 340, high - 447);
        image(ART + "bottom", -5, high - 84);
        blocker(-5, high - 84, 341, 83);
        button(UiNativeFont.VCR02_14, "commander/commands/button_148x34/frame_0", 90, high - 60, 148, 36, label("PEACE_RESET_DEMAND"), view.acting(),
                label("PEACE_CONFERENCE_RESET"), () -> {
                    AudioUiSounds.play("ui.confirm");
                    SELECTION.clear();
                });
        if (view.focus().viewer().isEmpty()) {
            paragraph(label("PEACE_CONFERENCE_SELECT_A_VICTOR"), 22, 400, 260, 0, WHITE);
            return;
        }
        var groups = new LinkedHashMap<String, List<Offer>>();
        for (var offer : view.offers()) groups.computeIfAbsent(giver(view, offer.demand()), unused -> new ArrayList<>()).add(offer);
        float y = begin(LEFT, 383, bottom, 10, 302);
        for (var group : groups.entrySet()) {
            String key = "g" + view.focus().action() + group.getKey();
            boolean open = open(key, false);
            if (visible(y, 54)) header(view, group.getKey(), group.getValue(), y, key, open);
            y += 54;
            if (!open) continue;
            var all = SELECTION.group(view, group.getValue());
            if (all != null) {
                if (visible(y, ROW)) all(view, all, y);
                y += ROW;
            }
            for (var offer : group.getValue()) {
                if (visible(y + 2, ROW)) row(view, offer, y + 2);
                y += ROW;
            }
        }
        end(LEFT, 383, bottom, y, 314);
    }
    private static String giver(PeaceView view, Demand demand) {
        return demand.kind() == Kind.TAKE_STATES || demand.kind() == Kind.TAKE_NAVY ? view.places().get(demand.place()).giver() : demand.target();
    }
    private void header(PeaceView view, String tag, List<Offer> offers, float y, String key, boolean open) {
        image(ART + "giver/frame_" + (open ? 1 : 0), 10, y);
        hit(10, y, 312, 54, label("PEACE_CONFERENCE_RIGHTCLICK_GOTO_CAPITAL"), null, () -> send(PeacePayloads.Action.LOCATE, List.of(tag), List.of()));
        framed(tag, 26, y + 9);
        text(name(view, tag), 80, y + 7, 193, 20, -1, WHITE);
        long[] counts = {offers.stream().filter(offer -> !offer.held()).count(), offers.stream().filter(offer -> contestedPlaces.contains(offer.demand().place())).count(), offers.stream().filter(Offer::goal).count()};
        int[] frames = {0, 2, 1};
        float[] numbers = {100, 160, 218};
        for (int i = 0; i < counts.length; i++) if (counts[i] > 0) {
            image(ART + "conf_icons/frame_" + frames[i], 80 + i * 60, y + 30);
            text(String.valueOf(counts[i]), numbers[i], y + 29, 40, 20, -1, WHITE);
        }
        expander(key, open, 276, y + 30);
    }
    private void all(PeaceView view, PeaceSelection.Group group, float y) {
        image(ART + "row/frame_0", 12, y);
        long cost = group.cost();
        String key = group.mode().name();
        float column = column();
        text("£victory_points " + (cost > SELECTION.score(view) ? "§c" + cost + "§r" : String.valueOf(cost)), 40, y + 5, column - 44, 19, -1, WHITE);
        text(label("PEACE_" + key), column, y + 3, 262 - column, 23, -1, WHITE);
        hit(12, y, 301, ROW, label("PEACE_CONFERENCE_ON_CLICK_" + key + "_ACTIONS"), view.acting() ? () -> {
            if (SELECTION.applyAll(view, group)) AudioUiSounds.play("ui.click");
        } : null, null);
    }
    private void row(PeaceView view, Offer offer, float y) {
        int place = offer.demand().place();
        var click = SELECTION.click(view, offer);
        image(ART + "row/frame_" + (unresolvedPlaces.contains(place) ? 2 : 0), 12, y);
        Runnable left = () -> press(view, offer), right = () -> locate(place);
        hit(12, y, 301, ROW, () -> tooltip(view, offer, true), left, right);
        var claim = standingClaims.get(place);
        String owner = SELECTION.pick(place) != null ? view.country() : claim != null ? claim.country() : null;
        if (owner != null) {
            flag(owner, 33, y + 6);
            hit(30, y + 3, 26, 23, label("PEACE_COUNTRY_BIDDED_ON_STATE", "COUNTRY", name(view, owner)), left, right);
        }
        long price = SELECTION.price(view, offer);
        float column = column();
        text("£victory_points " + (click == PeaceSelection.Click.TOO_EXPENSIVE ? "§c" + price + "§r" : String.valueOf(price)), 60, y + 5, column - 64, 19, -1, WHITE);
        text(view.places().get(place).name(), column, y + 3, 262 - column, 23, -1, WHITE);
        if (contestedPlaces.contains(place)) image(ART + "conf_icons/frame_2", 265, y + 5);
        if (offer.goal()) image(ART + "conf_icons/frame_1", 282, y + 5);
    }
    private void expander(String key, boolean open, float ox, float oy) {
        String path = ART + "expand/frame_" + (open ? 1 : 0);
        var size = UiAssets.imageSize(path);
        image(path, ox, oy);
        hit(ox, oy, size[0], size[1], label("PEACE_PARTICIPANT_DELIMITER_ITEM"), toggle(key), null);
    }
    private Runnable toggle(String key) {
        return () -> {
            AudioUiSounds.play("ui.confirm");
            if (!toggled.remove(key)) toggled.add(key);
        };
    }
    private boolean open(String key, boolean initial) { return toggled.contains(key) != initial; }
    private void centre(PeaceView view) {
        float tx = wide / 2 - 257.5f, bx = wide / 2 - 200;
        image(ART + "turn", tx, 85);
        blocker(tx, 85, 515, 65);
        text(label(view.acting() ? "PEACE_CURRENTLY_MAKING_DEMANDS" : "PEACE_WAITING_PLAYERS_MAKE_DEMANDS"), tx + 55, 92, 400, 18, 0, WHITE);
        image(ART + "text_bg", tx + 130, 111);
        image("hud/world_tension", tx + 101, 112);
        double added = SELECTION.tension(view);
        text(label("PEACE_THREAT_GENERATED_TOTAL", "SUMMED", PeaceLabels.number(view.tension() + view.generated() + added, 2) + "%", "VALUE", PeaceLabels.number(view.generated() + added, 2) + "%"),
                tx + 130, 111, 154, 27, 0, WHITE);
        var focused = view.winner(view.focus().viewer());
        text(label("PEACE_CURRENT_SCORE", "SCORE", view.acting() ? SELECTION.score(view) : focused == null ? 0 : focused.score()), tx + 315, 115, 140, 20, -1, WHITE);
        tile("raids/gfx_tiled_window_small/frame_0", bx, 145, 400, 40, 32);
        blocker(bx, 145, 400, 40);
        text(label("PEACE_BID_PHASE", "PHASE", view.turn()), bx + 20, 157, 200, 16, -1, WHITE);
        String income = label("PEACE_SCORE_RECEIVED_THIS_TURN", "RECEIVEDSCORE", "§a+" + view.income() + "§r"), turns = label("PEACE_SCORE_REMAINING_TURNS_GIVING_SCORE", "CURRENTTURN", Math.min(view.turn(), view.turns()), "NBTURN", view.turns());
        float turnsX = Math.min(bx + 330, bx + 392 - span(turns)), incomeX = Math.min(bx + 250, turnsX - 16 - span(income));
        text(income, incomeX, 157, turnsX - 16 - incomeX, 16, -1, WHITE);
        hit(incomeX, 152, turnsX - 16 - incomeX, 26, view.incomeTooltip(), null, null);
        text(turns, turnsX, 157, bx + 392 - turnsX, 16, -1, WHITE);
        if (!view.message().isEmpty()) text("§c" + view.message(), bx - 100, 190, 600, 20, 0, WHITE);
    }
    private void right(PeaceView view) {
        float rx = wide - 335, bottom = high - 95;
        blockTile("diplomacy/dialog/panel_plain", rx, 87, 340, high - 87, 64);
        blocker(rx, 87, 340, high - 87);
        var receivers = receivers(view);
        tab(wide - 310, "PEACE_TAKER_TAB_VICTORS", false, true);
        tab(wide - 165, "PEACE_TAKER_TAB_BENEFICIARIES", true, !receivers.isEmpty());
        blockTile("diplomacy/dialog/panel_dark", wide - 338, 157, 343, high - 167, 64);
        blockTile("politics/choice/overlay/frame_0", wide - 338, 157, 343, high - 167, 144);
        image(ART + "header", wide - 330, 167);
        text(UiNativeFont.VCR02_16, label("PEACE_CURRENT_DEMANDS_LABEL"), wide - 330, 173, 319, 29, 0, WHITE);
        float y = begin(RIGHT, 213, bottom, wide - 325, 305);
        y = beneficiaries ? beneficiaries(view, receivers, y) : winners(view, y);
        end(RIGHT, 213, bottom, y, wide - 18);
        image(ART + "bottom", rx, high - 84);
        endTurn(view);
    }
    private void tab(float ox, String key, boolean value, boolean enabled) {
        boolean selected = beneficiaries == value;
        String background = "commander/commands/sort_button_140x29/frame_" + (selected ? 1 : 0);
        if (enabled) image(background, ox, 112); else gray(background, ox, 112);
        text(label(key), ox, 112, 140, 29, 0, WHITE);
        hit(ox, 112, 140, 29, "", selected || !enabled ? null : () -> {
            AudioUiSounds.play("ui.confirm");
            beneficiaries = value;
            scroll[RIGHT] = 0;
        }, null);
    }
    private float winners(PeaceView view, float y) {
        float ex = wide - 325;
        for (var winner : view.winners()) {
            String key = "w" + winner.tag();
            boolean focused = winner.tag().equals(view.focus().viewer()), open = open(key, focused);
            if (visible(y, 84)) victor(view, winner, ex, y, focused, key, open);
            y += 84;
            if (open) y = demands(view, winner.tag(), ex, y);
        }
        return y;
    }
    private void victor(PeaceView view, Winner winner, float ex, float y, boolean focused, String key, boolean open) {
        String tag = winner.tag(), name = name(view, tag), ratio = PeaceLabels.number(winner.share() * 100, 0) + "%";
        Runnable select = focused ? null : () -> {
            AudioUiSounds.play("ui.confirm");
            focus(tag, view.focus().action(), tag);
        };
        image(ART + "winner/frame_" + (focused ? 1 : 0), ex, y);
        hit(ex, y, 312, 84, label("PEACE_CONFERENCE_ON_CLICK_SELECT_NEGOTIATOR"), select, null);
        framed(tag, ex + 3, y + 11);
        String score = "£victory_points " + winner.score();
        float scoreX = Math.min(ex + 245, ex + 306 - span(score)), shift = ex + 245 - scoreX;
        text(name, ex + 55, y + 19, 145 - shift, 20, -1, WHITE);
        if (!winner.player().isEmpty()) {
            image("diplomacy/players_icon", ex + 200 - shift, y + 18);
            hit(ex + 200 - shift, y + 18, 20, 20, label("PEACE_COUNTRY_THIS_IS_HUMAN", "PLAYERNAME", winner.player()), select, null);
        }
        if (winner.left()) {
            image("diplomacy/dialog/accept/frame_1", ex + 220 - shift, y + 18);
            hit(ex + 220 - shift, y + 18, 24, 21, label("PEACE_COUNTRY_THIS_HAS_EXITED"), select, null);
        }
        text(score, scoreX, y + 18, ex + 306 - scoreX, 20, -1, WHITE);
        int bids = bids(view, tag), contests = (int) view.claims().stream().filter(claim -> claim.contested() && claim.country().equals(tag)).count();
        image(ART + "conf_icons/frame_0", ex + 55, y + 50);
        text(String.valueOf(bids), ex + 75, y + 49, 35, 20, -1, WHITE);
        hit(ex + 55, y + 47, 55, 25, label("PEACE_COUNTRY_NB_BIDS", "TAG", tag, "COUNTRY", name, "AMOUNT", bids), select, null);
        image(ART + "conf_icons/frame_2", ex + 115, y + 50);
        text(String.valueOf(contests), ex + 135, y + 49, 35, 20, -1, WHITE);
        hit(ex + 115, y + 47, 55, 25, label("PEACE_COUNTRY_NB_CONTESTED_BIDS", "TAG", tag, "COUNTRY", name, "AMOUNT", contests), select, null);
        image(ART + "war_score", ex + 175, y + 50);
        text(UiNativeFont.HOI_18MBS, ratio, ex + 196, y + 49, 60, 20, -1, WHITE);
        hit(ex + 175, y + 47, 80, 25, label("PEACE_COUNTRY_WAR_PARTICIPATION_RATIO", "TAG", tag, "COUNTRY", name, "RATIO", ratio), select, null);
        expander(key, open, ex + 280, y + 50);
    }
    private int bids(PeaceView view, String tag) {
        var places = new HashSet<Integer>();
        for (var claim : view.claims()) if (!claim.contested() && claim.country().equals(tag)) places.add(claim.demand().place());
        if (tag.equals(view.country())) for (var pick : SELECTION.picks()) places.add(pick.demand().place());
        return places.size();
    }
    private float demands(PeaceView view, String tag, float ox, float y) {
        boolean me = tag.equals(view.country()) && view.acting();
        if (me && !SELECTION.picks().isEmpty()) {
            if (visible(y, ROW)) quick(Popup.SELECTED, SELECTION.picks().size(), ox, y);
            y += ROW;
        }
        if (me && !view.contests().isEmpty()) {
            if (visible(y, ROW)) quick(Popup.CONTESTED, unresolvedPlaces.size(), ox, y);
            y += ROW;
        }
        var entries = new ArrayList<Entry>();
        for (var claim : view.claims()) if (claim.country().equals(tag)) entries.add(new Entry(claim.demand(), claim.cost(), claim, null));
        if (tag.equals(view.country())) for (var pick : SELECTION.picks()) entries.add(new Entry(pick.demand(), pick.cost(), null, pick));
        for (var kind : ORDER) {
            var countries = new LinkedHashMap<String, List<Entry>>();
            for (var entry : entries) if (entry.demand().kind() == kind) countries.computeIfAbsent(giver(view, entry.demand()), unused -> new ArrayList<>()).add(entry);
            if (countries.isEmpty()) continue;
            String key = "a" + tag + kind;
            boolean open = open(key, false);
            if (visible(y, 30)) separator(kind, countries.size(), ox, y, key, open);
            y += 30;
            if (!open) continue;
            for (var country : countries.entrySet()) {
                String sub = key + country.getKey();
                boolean shown = open(sub, true);
                if (visible(y, ROW)) delimiter(view, country.getKey(), country.getValue().size(), ox, y, sub, shown);
                y += ROW;
                if (!shown) continue;
                for (var entry : country.getValue()) {
                    if (visible(y, ROW)) entry(view, tag, entry, ox, y);
                    y += ROW;
                }
            }
        }
        return y;
    }
    private void quick(Popup kind, int count, float ox, float y) {
        boolean contest = kind == Popup.CONTESTED;
        image(ART + "row/frame_" + (contest ? 3 : 1), ox, y);
        hit(ox, y, 301, ROW, label(contest ? "PEACE_CONFERENCE_ON_CLICK_OPEN_CONFLICT_POPUP" : "PEACE_CONFERENCE_ON_CLICK_OPEN_SELECTED_POPUP"), () -> {
            AudioUiSounds.play("ui.confirm");
            show(kind);
        }, null);
        image(ART + "conf_icons/frame_" + (contest ? 2 : 0), ox + 20, y + 5);
        text(label(contest ? "PEACE_BIDDING_QUICK_ACCESS_CONTESTED" : "PEACE_BIDDING_QUICK_ACCESS_SELECTED"), ox + 50, y + 5, 180, 19, -1, WHITE);
        text(String.valueOf(count), ox + 240, y + 5, 60, 19, -1, WHITE);
    }
    private void separator(Kind kind, int count, float ox, float y, String key, boolean open) {
        image(ART + "action/frame_" + (open ? 1 : 0), ox, y);
        hit(ox, y, 301, 30, label("PEACE_PARTICIPANT_DELIMITER_ITEM"), toggle(key), null);
        var size = UiAssets.imageSize(ACTIONS.get(kind));
        image(ACTIONS.get(kind), ox + 20, y + (27 - size[1]) / 2.0);
        text(kindName(kind), ox + 21 + size[0], y + 6, 170, 19, -1, WHITE);
        text(String.valueOf(count), ox + 240, y + 5, 20, 19, -1, WHITE);
        image(ART + "expand/frame_" + (open ? 1 : 0), ox + 260, y + 4);
    }
    private void delimiter(PeaceView view, String tag, int count, float ox, float y, String key, boolean open) {
        image(ART + "country", ox, y);
        hit(ox, y, 301, ROW, label("PEACE_PARTICIPANT_DELIMITER_ITEM"), toggle(key), null);
        flag(tag, ox + 21, y + 6);
        text(name(view, tag), ox + 45, y + 3, 170, 23, -1, WHITE);
        text(String.valueOf(count), ox + 220, y + 5, 30, 19, -1, WHITE);
        image(ART + "expand/frame_" + (open ? 1 : 0), ox + 260, y + 4);
    }
    private void entry(PeaceView view, String tag, Entry entry, float ox, float y) {
        int place = entry.demand().place();
        boolean disputed = entry.claim() != null && entry.claim().contested(), mine = tag.equals(view.country()) && view.acting();
        Runnable left = mine && entry.pick() != null ? () -> {
            if (SELECTION.apply(view, entry.pick().offer(), PeaceSelection.Click.CANCEL)) AudioUiSounds.play("ui.click");
        } : mine && disputed ? () -> {
            AudioUiSounds.play("ui.confirm");
            show(Popup.CONTESTED);
        } : null;
        String hint = left == null ? "" : entry.pick() != null ? label("PEACE_CONFERENCE_ON_CLICK_CANCEL_SELECT") : label("PEACE_CONFERENCE_ON_CLICK_RESOLVE_CONFLICT");
        String sentence = entry.claim() != null ? entry.claim().text() : entry.pick().offer().text();
        image(ART + "row/frame_" + (disputed ? 2 : 0), ox, y);
        hit(ox, y, 301, ROW, () -> (hint.isEmpty() ? "" : hint + "\n") + sentence + "\n" + label("PEACE_CONFERENCE_RIGHTCLICK_GOTO_STATE"), left, () -> locate(place));
        flag(tag, ox + 21, y + 6);
        float column = column();
        text("£victory_points " + entry.cost(), ox + 48, y + 5, column - 64, 19, -1, WHITE);
        text(view.places().get(place).name(), ox + column - 12, y + 3, 262 - column, 23, -1, WHITE);
        if (disputed) image(ART + "conf_icons/frame_2", ox + 253, y + 5);
    }
    private static Set<String> receivers(PeaceView view) {
        var tags = new LinkedHashSet<>(view.takers());
        for (var claim : view.claims()) if (claim.demand().kind() != Kind.TAKE_NAVY) tags.add(claim.demand().target());
        for (var pick : SELECTION.picks()) if (pick.demand().kind() != Kind.TAKE_NAVY) tags.add(pick.demand().target());
        view.winners().forEach(winner -> tags.remove(winner.tag()));
        return tags;
    }
    private float beneficiaries(PeaceView view, Set<String> tags, float y) {
        for (String tag : tags) {
            if (visible(y, 84)) beneficiary(view, tag, wide - 325, y);
            y += 84;
        }
        return y;
    }
    private void beneficiary(PeaceView view, String tag, float ex, float y) {
        String name = name(view, tag);
        var claims = view.claims().stream().filter(claim -> claim.demand().kind() != Kind.TAKE_NAVY && claim.demand().target().equals(tag)).toList();
        boolean taker = view.takers().contains(tag), focused = tag.equals(view.focus().taker());
        Runnable select = taker && !focused ? () -> {
            AudioUiSounds.play("ui.confirm");
            focus(view.focus().viewer(), Kind.TAKE_STATES, tag);
        } : null;
        image(ART + "winner/frame_" + (focused ? 1 : 0), ex, y);
        hit(ex, y, 312, 84, taker ? label("PEACE_TAKER", "COUNTRY", name) + "\n" + label("PEACE_CONFERENCE_ON_CLICK_SELECT_TAKER") : "", select, null);
        framed(tag, ex + 3, y + 11);
        text(name, ex + 55, y + 19, 140, 20, -1, WHITE);
        image(ART + "conf_icons/frame_0", ex + 55, y + 50);
        text(String.valueOf(claims.size()), ex + 75, y + 49, 35, 20, -1, WHITE);
        hit(ex + 55, y + 47, 55, 25, label("PEACE_COUNTRY_NB_BIDS_FOR_BENEFICIARY", "TAG", tag, "COUNTRY", name, "AMOUNT", claims.size()), select, null);
        if (claims.isEmpty()) return;
        var kind = claims.getFirst().demand().kind();
        var negotiators = claims.stream().map(Claim::country).distinct().toList();
        var size = UiAssets.imageSize(ACTIONS.get(kind));
        image(ACTIONS.get(kind), ex + 200, y + 13);
        hit(ex + 200, y + 13, size[0], size[1], label("PEACE_BENEFICIARY_DESCRIPTION", "NEGOTIATOR", negotiators.stream().map(country -> name(view, country)).collect(Collectors.joining(", ")), "ACTION", kindName(kind)), select, null);
        float step = negotiators.size() > 2 ? 49f / (negotiators.size() - 1) : 26;
        for (int i = 0; i < negotiators.size(); i++) flag(negotiators.get(i), ex + 233 + i * step, y + 18);
    }
    private void endTurn(PeaceView view) {
        int open = unresolvedPlaces.size(), picks = SELECTION.picks().size();
        long spent = SELECTION.spent(view);
        boolean expensive = SELECTION.score(view) < 0, expected = picks > 0 && SELECTION.expectedContest(view);
        String caption = open > 0 ? label("PEACE_END_TURN_UNRESOLVED_CONTEST", "NUM", open) : picks == 0 ? label("PEACE_PASS") : label(expected ? "PEACE_END_TURN_EXPECTED_CONTEST" : "PEACE_END_TURN", "COST", spent);
        String tooltip = open > 0 ? label("PEACE_HAS_UNRESOLVED_ACTIONS") : expensive ? label("PEACE_CONFERENCE_COST_TOO_HIGH") : picks == 0 ? label("PEACE_PASS_DESC")
                : label("PEACE_END_TURN_DESC", "NUM", picks) + (expected ? "\n\n" + label("PEACE_END_TURN_EXPECTED_CONTEST_DESC") : "");
        button(UiNativeFont.VCR02_14, ART + "end_turn/frame_0", wide - 308, high - 60, 288, 36, caption, view.acting() && !waiting && (open > 0 || !expensive), tooltip, () -> {
            AudioUiSounds.play("ui.confirm");
            if (open > 0) {
                show(Popup.CONTESTED);
                return;
            }
            AudioUiSounds.play(picks == 0 ? "ui.peace.pass" : "ui.peace.submit_bid");
            waiting = true;
            send(PeacePayloads.Action.SUBMIT, List.of(), SELECTION.demands());
        });
    }
    private void waitWindow(PeaceView view) {
        var me = view.winner(view.country());
        if (me == null || !me.done() || me.left()) return;
        var others = view.winners().stream().filter(winner -> !winner.done() && !winner.left()).map(winner -> winner.player().isEmpty() ? name(view, winner.tag()) : winner.player()).toList();
        if (others.isEmpty()) return;
        g.nextStratum();
        float wx = wide / 2 - 200, wy = high / 2 - 50;
        tile("commander/commands/tiled_window/frame_0", wx, wy, 400, 100, 64);
        blocker(wx, wy, 400, 100);
        text(UiNativeFont.HOI_36HEADER, label("WAIT_END_TURN"), wx, wy + 40, 400, 20, 0, WHITE);
        paragraph(label("PEACE_WAITING_FOR_PLAYERS", "PLAYERS", String.join("\n", others)), wx - 10, wy + 100, 370, 0, WHITE);
    }
    private void popup(PeaceView view) {
        g.nextStratum();
        boolean contest = popup == Popup.CONTESTED;
        List<Offer> offers = contest ? SELECTION.unresolved(view) : SELECTION.picks().stream().map(PeaceSelection.Pick::offer).toList();
        var places = offers.stream().map(offer -> offer.demand().place()).collect(Collectors.toSet());
        checked.retainAll(places);
        if (Float.isNaN(popupX)) {
            popupX = wide / 2 - 200;
            popupY = high / 2 - 300;
        }
        popupX = Math.clamp(popupX, 0, Math.max(0, wide - 527));
        popupY = Math.clamp(popupY, 0, Math.max(0, high - 534));
        float px = popupX, py = popupY;
        image("tension/background", px, py, 527, 534);
        blocker(px, py, 527, 534);
        hit(px, py, 527, 60, "", () -> moving = true, null);
        text(UiNativeFont.HOI_24HEADER, label(contest ? "PEACE_BIDDINGS_POPUP_CONTESTED_TITLE" : "PEACE_BIDDINGS_POPUP_SELECTED_TITLE"), px, py + 20, 527, 42, 0, WHITE);
        boolean all = !offers.isEmpty() && checked.size() == offers.size();
        button(UiNativeFont.VCR02_14, "commander/commands/button_148x34/frame_0", px + 40, py + 84, 148, 36, label(all ? "PEACE_BIDDINGS_POPUP_UNSELECT_ALL" : "PEACE_BIDDINGS_POPUP_SELECT_ALL"), !offers.isEmpty(), "", () -> {
            AudioUiSounds.play("ui.confirm");
            if (all) checked.clear(); else checked.addAll(places);
        });
        text(label(contest ? "PEACE_BIDDINGS_POPUP_NB_CONTESTED" : "PEACE_BIDDINGS_POPUP_NB_SELECTED", "AMOUNT", offers.size()), px + 196, py + 92, 135, 20, 0, WHITE);
        if (contest) refund(view, px + 335, py + 92);
        blockTile("diplomacy/dialog/panel_plain", px + 13, py + 126, 500, 343, 64);
        if (offers.isEmpty()) paragraph(label(contest ? "PEACE_CONTESTED_ALL_RESOLVED" : "PEACE_SELECTED_ALL_CANCELLED"), px + 33, py + 280, 460, 0, WHITE);
        float y = begin(POPUP, py + 132, py + 462, px + 13, 486) + 2;
        for (var offer : offers) {
            if (visible(y, 44)) bidRow(view, offer, px + 32, y, contest);
            y += 44;
        }
        end(POPUP, py + 132, py + 462, y, px + 490);
        var selected = offers.stream().filter(offer -> checked.contains(offer.demand().place())).toList();
        long price = selected.stream().mapToLong(offer -> SELECTION.price(view, offer)).sum();
        String footer = "diplomacy/dialog/footer_button/frame_0";
        button(UiNativeFont.HOI_16MBS, footer, px + 40, py + 475, 123, 36, label("PEACE_BIDDINGS_POPUP_CLOSE"), true, label("PEACE_BIDDINGS_POPUP_TOOLTIP_CLOSE"), () -> {
            AudioUiSounds.play("ui.close");
            popup = Popup.NONE;
            checked.clear();
        });
        button(UiNativeFont.HOI_16MBS, footer, px + 202, py + 475, 123, 36, label("PEACE_BIDDINGS_POPUP_FORFEIT"), view.acting(), label("PEACE_BIDDINGS_POPUP_TOOLTIP_FORFEIT"), () -> {
            AudioUiSounds.play("ui.close");
            SELECTION.forfeit(selected);
            checked.clear();
        });
        if (contest) button(UiNativeFont.HOI_16MBS, footer, px + 364, py + 475, 123, 36, label("PEACE_BIDDINGS_POPUP_BID", "PRICE", price), view.acting() && !offers.isEmpty(),
                label("PEACE_BIDDINGS_POPUP_TOOLTIP_BID"), () -> {
                    AudioUiSounds.play("ui.close");
                    if (price <= SELECTION.score(view)) SELECTION.bid(selected);
                    checked.clear();
                });
    }
    private void refund(PeaceView view, float ox, float oy) {
        long refunded = 0, spent = 0;
        for (var claim : view.claims()) if (claim.contested() && claim.country().equals(view.country())) {
            refunded += claim.refund();
            spent += claim.cost();
        }
        long lost = spent - refunded;
        text(label(lost > 0 ? "PEACE_BIDDINGS_POPUP_REFUNDED_SCORE_DECREASE" : "PEACE_BIDDINGS_POPUP_REFUNDED_SCORE", "AMOUNT", refunded), ox, oy, 155, 20, 1, WHITE);
        hit(ox, oy - 4, 155, 28, lost > 0 ? label("PEACE_BIDDINGS_POPUP_REFUNDED_SCORE_TOOLTIP_DECREASE", "AMOUNT_REFUNDED", refunded, "AMOUNT_SPENT", spent, "AMOUNT_LOST", lost)
                : label("PEACE_BIDDINGS_POPUP_REFUNDED_SCORE_TOOLTIP", "AMOUNT_REFUNDED", refunded), null, null);
    }
    private void bidRow(PeaceView view, Offer offer, float ox, float y, boolean contest) {
        int place = offer.demand().place();
        var pick = SELECTION.pick(place);
        image(ART + "contest_row/frame_" + (checked.contains(place) ? 1 : 0), ox, y);
        hit(ox, y, 449, 41, offer.text() + "\n" + label("PEACE_CONFERENCE_RIGHTCLICK_GOTO_STATE"), () -> {
            AudioUiSounds.play("ui.click");
            if (!checked.remove(place)) checked.add(place);
        }, () -> locate(place));
        float shift = Math.max(0, span("£victory_points 9999") - 47);
        text("£victory_points " + (!contest && pick != null ? pick.cost() : SELECTION.price(view, offer)), ox + 21, y + 11, 47 + shift, 20, 1, WHITE);
        flag(offer.demand().target(), ox + 78 + shift, y + 13);
        text(actionName(view, view.country(), offer.demand()), ox + 105 + shift, y + 4, 220 - shift, 18, -1, WHITE);
        text(UiNativeFont.HOI_16MBS, view.places().get(place).name(), ox + 105 + shift, y + 23, 220 - shift, 18, -1, WHITE);
        if (offer.goal()) image(ART + "conf_icons/frame_1", ox + 330, y + 11);
        if (!contest) return;
        var bidders = view.claims().stream().filter(claim -> claim.demand().place() == place).map(Claim::country).distinct().sorted(Comparator.comparing(tag -> !tag.equals(view.country()))).toList();
        float step = bidders.size() > 3 ? 54f / (bidders.size() - 1) : 26;
        for (int i = 0; i < bidders.size(); i++) flag(bidders.get(i), ox + 358 + i * step, y + 13);
    }
    private String placeTooltip(PeaceView view, int place) {
        var offer = offerAt(view, place);
        return offer == null ? "" : tooltip(view, offer, false);
    }
    private static Offer offerAt(PeaceView view, int place) {
        for (var offer : view.offers()) if (offer.demand().place() == place) return offer;
        for (var offer : view.contests()) if (offer.demand().place() == place) return offer;
        return null;
    }
    private String tooltip(PeaceView view, Offer offer, boolean row) {
        int place = offer.demand().place();
        var info = view.places().get(place);
        var pick = SELECTION.pick(place);
        var claim = standingClaims.get(place);
        boolean shift = InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
        var lines = new ArrayList<String>();
        lines.add("§e" + info.name() + "§r " + label("PEACE_CONFERENCE_COST_TOOLTIP", "COST", SELECTION.price(view, offer)));
        String hint = hint(view, offer, SELECTION.click(view, offer), row);
        if (!hint.isEmpty()) lines.add(hint);
        if (row) lines.add(label("PEACE_CONFERENCE_RIGHTCLICK_GOTO_STATE"));
        lines.add(offer.text());
        if (!offer.held()) {
            lines.add("");
            lines.add(label(info.ship() ? "PEACE_COST_BREAKDOWN_SHIP_BASE_VALUE" : "PEACE_COST_BREAKDOWN_BASE_VALUE", "VAL", PeaceLabels.rounded(info.value(), 1)));
            if (shift && !info.ship()) for (int i = 0; i < Math.min(PARTS.size(), info.parts().size()); i++)
                lines.add(label("PEACE_COST_BREAKDOWN_BASE_VALUE_" + PARTS.get(i), "VAL", PeaceLabels.rounded(info.parts().get(i), 1)));
            lines.add(label("PEACE_COST_BREAKDOWN_MODIFIER", "PERC", (offer.factor() < 1 ? "§a" : "§c") + PeaceLabels.rounded(offer.factor(), 2) + "§r"));
            if (shift) lines.addAll(offer.breakdown());
        }
        if (!info.detail().isEmpty()) {
            lines.add("");
            lines.add(info.detail());
        }
        var later = new ArrayList<String>();
        if (pick != null || offer.held())
            later.add(label("PEACE_THREAT_GENERATED", "VALUE", PeaceLabels.number(pick != null ? pick.tension(view) : claim != null && claim.country().equals(view.country()) ? claim.tension() : 0, 2)));
        var others = view.claims().stream().filter(value -> value.demand().place() == place && !value.country().equals(view.country())).toList();
        var holders = others.stream().filter(value -> !value.contested()).toList();
        var rivals = others.stream().filter(Claim::contested).toList();
        if (!holders.isEmpty()) {
            lines.add("");
            lines.add(label(info.ship() ? "PEACE_CONFERENCE_SHIP_CLAIM_BREAKDOWN_BEGIN" : "PEACE_CONFERENCE_STATE_CLAIM_BREAKDOWN_BEGIN"));
            holders.forEach(value -> lines.add(item(view, value)));
            if (holders.stream().anyMatch(value -> offer.demand().contests(value.demand()))) lines.add(label("PEACE_CONFERENCE_BID_WILL_RESULT_IN_CONFLICT"));
            if (holders.stream().anyMatch(value -> {
                var winner = view.winner(value.country());
                return winner != null && winner.left();
            })) lines.add(label("PEACE_CONFERENCE_BID_WILL_PULL_BACK_PLAYER"));
        } else if (!rivals.isEmpty()) {
            lines.add("");
            lines.add(label(info.ship() ? "PEACE_CONFERENCE_SHIP_CONTEST_BREAKDOWN_BEGIN" : "PEACE_CONFERENCE_STATE_CONTEST_BREAKDOWN_BEGIN"));
            rivals.forEach(value -> lines.add(item(view, value)));
        }
        if (row && !shift) later.add(label("HOLD_SHIFT_FOR_BREAKDOWN"));
        return ProtocolTooltip.delayed(String.join("\n", lines), "\n\n", String.join("\n", later));
    }
    private String hint(PeaceView view, Offer offer, PeaceSelection.Click click, boolean row) {
        if (!row) return switch (click) {
            case CANCEL, REMOVE_STACKABLE -> label("PEACE_CONFERENCE_ON_CLICK_CANCEL_SELECT");
            case SELECT, CHANGE_TARGET, ADD_STACKABLE, TOO_EXPENSIVE -> label("PEACE_CONFERENCE_ON_CLICK_SELECT_ACTION");
            case CONTESTED -> label("PEACE_CONFERENCE_ON_CLICK_RESOLVE_CONFLICT");
            case OVERLAPPING, NONE -> "";
        };
        return switch (click) {
            case SELECT -> label("PEACE_CONFERENCE_ON_CLICK_SELECT_ACTION");
            case OVERLAPPING -> label("PEACE_CONFERENCE_OVERLAPPING_SELECTED_ACTION");
            case CANCEL -> label("PEACE_CONFERENCE_ON_CLICK_CANCEL_SELECT");
            case CONTESTED -> label("PEACE_CONFERENCE_ON_CLICK_RESOLVE_CONFLICT");
            case CHANGE_TARGET -> label("PEACE_CONFERENCE_ON_CLICK_CHANGE_TARGET_TAG", "COUNTRY", name(view, offer.demand().target()), "ACTION", kindName(offer.demand().kind()));
            case REMOVE_STACKABLE -> label("PEACE_CONFERENCE_ON_CLICK_REMOVE_STACKABLE");
            case ADD_STACKABLE -> label("PEACE_CONFERENCE_ON_CLICK_ADD_STACKABLE", "ACTION",
                    view.additions().stream().filter(addition -> SELECTION.stack().contains(addition.extra())).map(Addition::name).collect(Collectors.joining(", ")));
            case TOO_EXPENSIVE -> label("PEACE_CONFERENCE_TOO_EXPENSIVE_ACTION");
            case NONE -> "";
        };
    }
    private String item(PeaceView view, Claim claim) {
        return label("PEACE_CONFERENCE_CLAIM_OR_CONTEST_BREAKDOWN_ITEM", "TAG", claim.country(), "COUNTRY", name(view, claim.country()), "ACTION_NAME", actionName(view, claim.country(), claim.demand()));
    }
    private String actionName(PeaceView view, String country, Demand demand) {
        return switch (demand.kind()) {
            case TAKE_STATES -> demand.target().equals(country) ? label("PEACE_TAKE_STATES_DEMAND") : label("PEACE_GIVE_STATES_DEMAND", "TAG", demand.target(), "COUNTRY", name(view, demand.target())).strip();
            case PUPPET -> label("PEACE_PUPPET_COUNTRY_LABEL", "COUNTRY", name(view, demand.target()));
            case LIBERATE -> label("PEACE_LIBERATE_COUNTRY_LABEL", "COUNTRY", name(view, demand.target()));
            case TAKE_NAVY -> label("PEACE_TAKE_NAVY_LABEL");
        };
    }
    private String kindName(Kind kind) {
        return switch (kind) {
            case TAKE_STATES -> label("PEACE_TAKE_STATES_DEMAND");
            case PUPPET -> label("PEACE_PUPPET_COUNTRY_LABEL", "COUNTRY", "").strip();
            case LIBERATE -> label("PEACE_LIBERATE_LABEL");
            case TAKE_NAVY -> label("PEACE_TAKE_NAVY_LABEL");
        };
    }
    private void button(UiNativeFont face, String path, double ox, double oy, double ow, double oh, String caption, boolean enabled, String tooltip, Runnable action) {
        if (enabled) image(path, ox, oy); else gray(path, ox, oy);
        text(face, caption, ox, oy, ow, oh, 0, WHITE);
        hit(ox, oy, ow, oh, tooltip, enabled ? action : null, null);
    }
    private float x(double value) { return (float) (value * k); }
    private void image(String path, double ox, double oy) {
        var size = UiAssets.imageSize(path);
        image(path, ox, oy, size[0], size[1]);
    }
    private void image(String path, double ox, double oy, double ow, double oh) { UiAssets.drawExact(g, path, x(ox), x(oy), x(ow), x(oh)); }
    private void gray(String path, double ox, double oy) {
        var size = UiAssets.imageSize(path);
        scaled(ox, oy, () -> UiAssets.drawGrayscale(g, path, 0, 0, size[0], size[1]));
    }
    private void scaled(double ox, double oy, Runnable draw) {
        g.pose().pushMatrix();
        g.pose().translate(x(ox), x(oy));
        g.pose().scale(k, k);
        draw.run();
        g.pose().popMatrix();
    }
    private void tile(String path, double ox, double oy, double ow, double oh, int border) { scaled(ox, oy, () -> assets.tile(g, path, 0, 0, (int) Math.round(ow), (int) Math.round(oh), border, border, 1)); }
    private void blockTile(String path, double ox, double oy, double ow, double oh, int border) {
        var size = UiAssets.imageSize(path);
        scaled(ox, oy, () -> UiAssets.tiledNineSlice(g, path, 0, 0, (int) Math.round(ow), (int) Math.round(oh), border, 1, (size[0] + 3) / 4 * 4, (size[1] + 3) / 4 * 4));
    }
    private void framed(String tag, double ox, double oy) { scaled(ox, oy, () -> CountryFlags.framed(g, CountryDisplays.flag(tag), "tension/flag_frame", 0, 0, 41, 26)); }
    private void text(String value, double ox, double oy, double ow, double oh, int align, int color) { text(UiNativeFont.VCR02_14, value, ox, oy, ow, oh, align, color); }
    private void text(UiNativeFont face, String value, double ox, double oy, double ow, double oh, int align, int color) {
        float height = Math.max(UiText.MIN_HEIGHT, x(oh));
        UiText.marqueeCell(g, face.font(), Tooltips.officerText(value), x(ox), x(oy) + (x(oh) - height) / 2, x(ow), height, color, false, align);
    }
    private float span(String value) {
        Component text = Tooltips.officerText(value);
        if (text.getString().contains("£")) text = TooltipKeywordIcons.decorateLines(text, false);
        return font.width(text) * UiText.scale(font) / k;
    }
    private float column() { return Math.max(122, 64 + span("£victory_points 9999")); }
    private void paragraph(String value, double ox, double oy, double ow, int align, int color) {
        UiText.rows(g, font, Tooltips.split(font, TooltipKeywordIcons.decorateLines(Tooltips.officerText(value), false), Math.round(x(ow))), x(ox), x(oy), x(ow), color, align);
    }
    private void flag(String tag, double ox, double oy) { CountryFlags.draw(g, CountryDisplays.flag(tag), "small", x(ox), x(oy), x(20), x(17)); }
    private void blocker(double ox, double oy, double ow, double oh) { hit(ox, oy, ow, oh, "", null, null); }
    private void hit(double ox, double oy, double ow, double oh, String tooltip, Runnable left, Runnable right) { hit(ox, oy, ow, oh, () -> tooltip, left, right); }
    private void hit(double ox, double oy, double ow, double oh, Supplier<String> tooltip, Runnable left, Runnable right) {
        double top = Math.max(oy, clipTop), bottom = Math.min(oy + oh, clipBottom);
        if (bottom > top) hits.add(new Hit(x(ox), x(top), x(ow), x(bottom - top), tooltip, left, right));
    }
    String tooltip(double mx, double my) {
        var hit = hitAt(mx, my);
        return hit == null ? "" : hit.tooltip().get();
    }
    private Hit hitAt(double mx, double my) {
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).contains(mx, my)) return hits.get(i);
        return null;
    }
    private boolean visible(float y, float h) { return y + h > clipTop && y < clipBottom; }
    private float begin(int list, float top, float bottom, float left, float width) {
        g.enableScissor(Math.round(x(left)), Math.round(x(top)), Math.round(x(left + width)), Math.round(x(bottom)));
        clipTop = top;
        clipBottom = bottom;
        lists[list] = new float[]{x(left), x(top), x(left + width), x(bottom)};
        return top - scroll[list];
    }
    private void end(int list, float top, float bottom, float y, float bar) {
        g.disableScissor();
        clipTop = Float.NEGATIVE_INFINITY;
        clipBottom = Float.POSITIVE_INFINITY;
        bars[list] = new UiScrollBar(Math.round(x(bar)), Math.round(x(top)), Math.round(x(bottom)), Math.round(bottom - top), Math.round(y + scroll[list] - top));
        lists[list][2] = bars[list].x() + 9;
        scroll[list] = Math.clamp(scroll[list], 0, bars[list].maximum());
        bars[list].draw(g, scroll[list]);
    }
    private static String label(String key, Object... pairs) {
        var view = latest;
        return view == null ? "" : PeaceLabels.fill(view.labels(), key, pairs);
    }
    private static String name(PeaceView view, String tag) { return view.names().getOrDefault(tag, tag); }
    private void send(PeacePayloads.Action action, List<String> values, List<Demand> demands) {
        if (ClientPlayNetworking.canSend(PeacePayloads.Request.TYPE)) ClientPlayNetworking.send(new PeacePayloads.Request(action, conference, turn, values, demands));
    }
    private void focus(String viewer, Kind kind, String taker) { send(PeacePayloads.Action.VIEW, List.of(viewer, kind.name(), taker), List.of()); }
    private void locate(int place) { send(PeacePayloads.Action.LOCATE, List.of(String.valueOf(place)), List.of()); }
    private void press(PeaceView view, Offer offer) {
        var click = SELECTION.click(view, offer);
        if (click == PeaceSelection.Click.CONTESTED) {
            AudioUiSounds.play("ui.confirm");
            show(Popup.CONTESTED);
        } else if (SELECTION.apply(view, offer, click)) AudioUiSounds.play("ui.click");
    }
    private void show(Popup value) {
        popup = value;
        checked.clear();
        scroll[POPUP] = 0;
    }
}
