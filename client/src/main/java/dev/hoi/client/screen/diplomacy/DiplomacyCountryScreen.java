package dev.hoi.client.screen.diplomacy;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.HoiClient;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.UiMenuButton;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.country.CountryFlags;
import dev.hoi.protocol.*;
import dev.hoi.client.screen.agency.AgencyIntelLedger;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.protocol.agency.*;
import dev.hoi.protocol.country.*;
import dev.hoi.protocol.diplomacy.*;
import dev.hoi.protocol.menu.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import java.util.*;

public final class DiplomacyCountryScreen extends Screen implements InputSidebarMovement.InputMovementScreen {
    private CountryView view;
    private java.util.function.Consumer<CountryPayloads.Action> actionTransport = ClientPlayNetworking::send;
    private java.util.function.BooleanSupplier actionAvailable = () -> ClientPlayNetworking.canSend(CountryPayloads.Action.TYPE);
    private DiplomacyHeader header;
    private AgencyIntelLedger intelLedger;
    private final dev.hoi.client.ui.UiDiplomacyAssets assets = new dev.hoi.client.ui.UiDiplomacyAssets();
    private final DiplomacyArt art = new DiplomacyArt();
    private final DiplomacyCountryList list = new DiplomacyCountryList(assets);
    private long ledgerOpenedAt;
    private String target, token = UUID.randomUUID().toString();
    private AgencyIntelDomain domain = AgencyIntelDomain.CIVILIAN;
    private boolean ledger, choosing;
    private CountryView.Action sending;
    private String openingAction = "";
    private int pane, top, scroll, actionScroll, total, ticks, hudScroll;
    private boolean draggingActions;
    private int leaderTooltipScroll, spiritTooltipScroll;
    private MenuView.Entry hoveredSpirit;
    public DiplomacyCountryScreen(String target) { super(Component.literal("외교")); this.target = target; choosing = target.isEmpty(); }
    public String target() { return target; }
    public DiplomacyCountryScreen(CountryView fixture) { this(fixture.target()); view = fixture; }
    public DiplomacyCountryScreen(CountryView fixture, java.util.function.Consumer<CountryPayloads.Action> transport) {
        this(fixture);
        actionTransport = Objects.requireNonNull(transport);
        actionAvailable = () -> true;
    }
    public DiplomacyCountryScreen(String target, String action) { this(target); openingAction = action; }
    private static boolean leaseAction(String id) { return id.equals("lend_lease") || id.equals("request_lend_lease") || id.startsWith("answer_lease:"); }
    private static boolean listed(String id) { return !id.equals("open_logistics") && !id.startsWith("answer_lease:") && !id.startsWith("join:") && !id.startsWith("transfer:"); }
    String token() { return token; }
    CountryView view() { return view; }
    int panelWidth() { return pane; }
    boolean choosing() { return choosing; }
    List<String> listed() { return view == null ? List.of() : list.rows(view).stream().map(CountryView.Choice::tag).toList(); }
    DiplomacyCountryList list() { return list; }
    void select(String tag) {
        ledgerOpenedAt = net.minecraft.util.Util.getMillis();
        target = tag; view = null; token = UUID.randomUUID().toString(); scroll = 0; actionScroll = 0; sending = null; choosing = false;
        ticks = 0; rebuildWidgets();
    }
    public void requestRefresh() {
        token = UUID.randomUUID().toString();
        ticks = 0;
        sending = null;
    }
    public void update(DiplomacyPayloads.Response packet) {
        if (packet.status() != DiplomacyPayloads.Status.OPEN || !token.equals(packet.token())
                || sending == null || !leaseAction(sending.id()) || view == null) return;
        var editor = packet.view();
        if (!editor.viewer().equals(view.viewer()) || !editor.target().equals(target)) return;
        boolean answer = sending.id().startsWith("answer_lease:");
        boolean request = sending.id().equals("request_lend_lease");
        sending = null;
        DialogCoordinator.setContent(new DiplomacyLease(this, editor, answer ? DiplomacyLease.Presentation.ANSWER : request ? DiplomacyLease.Presentation.REQUEST : DiplomacyLease.Presentation.OFFER));
    }
    public void update(DiplomacyVolunteerPayloads.Response packet) {
        if (packet.status() != DiplomacyVolunteerPayloads.Status.OPEN || !token.equals(packet.token())
                || sending == null || !sending.id().equals("volunteers") || view == null) return;
        var editor = packet.view();
        if (!editor.viewer().equals(view.viewer()) || !editor.target().equals(target)) return;
        sending = null;
        DialogCoordinator.setContent(new DiplomacyVolunteers(this, editor));
    }
    public void update(CountryPayloads.Response packet) {
        if (!token.equals(packet.token())) return;
        if (packet.json().isEmpty()) { view = null; DialogCoordinator.setContent(null); return; }
        var next = packet.view();
        if (!target.isEmpty() && !next.target().equals(target)) return;
        if (view != null && view.actions() != null && next.actions() != null
                && view.actions().session().equals(next.actions().session()) && next.actions().revision() < view.actions().revision()) return;
        if (next.equals(view)) return;
        sending = null;
        view = next; target = next.target();
        if (!openingAction.isEmpty()) {
            String action = openingAction; openingAction = "";
            if (next.actions() != null) next.actions().entries().stream().filter(entry -> entry.id().equals(action) && entry.enabled()).findFirst().ifPresent(entry -> send(entry, action));
            if (sending != null) return;
        }
        rebuildWidgets();
    }
    @Override protected void init() {
        pane = Math.min(width - 20, Math.max(210, width * 550 / 2560)); top = HudMenuBar.height(width);
        HudMenuBar.buttons(width, view == null ? "" : view.viewer(), null, tab -> {
            if (tab == MenuTab.RESEARCH) HoiClient.open(); else HoiClient.openMenu(tab);
        }).forEach(this::addRenderableWidget);
        addRenderableWidget(UiMenuStyle.close(pane - 24.5f, top + 2.5f, this::onClose));
        list.layout(pane, top - 2, height);
        if (view == null) return;
        header = new DiplomacyHeader(view, pane);
        intelLedger = null;
        if (choosing) return;
        int half = (pane - 18) / 2;
        var dip = new UiMenuButton("외교", 4, DiplomacyHeader.tabs(top), half, 20, () -> { ledger = false; choosing = false; scroll = 0; rebuildWidgets(); });
        var intel = new UiMenuButton("첩보 장부", 8 + half, DiplomacyHeader.tabs(top), half, 20, () -> { ledgerOpenedAt = net.minecraft.util.Util.getMillis(); ledger = true; choosing = false; scroll = 0; rebuildWidgets(); });
        dip.background("none"); intel.background("none");
        dip.setTooltip(null); intel.setTooltip(null);
        addRenderableWidget(dip); addRenderableWidget(intel);
        if (ledger) {
            int cell = (pane - 16) / 4;
            for (var d : AgencyIntelDomain.values()) {
                var report = view.report(d);
                var button = new UiMenuButton(d.label + " 정보", 5 + d.ordinal() * cell, DiplomacyHeader.tabs(top) + 25, cell, 30,
                        () -> { ledgerOpenedAt = net.minecraft.util.Util.getMillis(); domain = d; scroll = 0; rebuildWidgets(); }).caption("").background("none");
                button.setTooltip(null);
                addRenderableWidget(button);
            }
            intelLedger = new AgencyIntelLedger(view.report(domain), view.target(), domain, DiplomacyHeader.LEFT, pane, DiplomacyHeader.tabs(top) + 55, height - 33, ledgerOpenedAt, assets);
            intelLedger.addHoverRegions(this::addRenderableWidget);
        }
        addRenderableWidget(new UiMenuButton("국가 목록 열기", DiplomacyHeader.scaled(44, pane), height - DiplomacyHeader.scaled(48, pane), DiplomacyHeader.scaled(221, pane), DiplomacyHeader.scaled(36, pane), () -> { choosing = true; list.reset(); sending = null; rebuildWidgets(); }).background("agency/operations/gfx_button_221x34/frame_0").nativeFont(UiNativeFont.VCR_14, 17 / 36f));
        total = entries().size() * relationPitch() + (ledger ? 0 : relationsTop() - bodyTop());
        scroll = Math.clamp(scroll, 0, Math.max(0, total - (height - 33 - bodyTop())));
        if (view.actions() != null && !ledger) {
            view.actions().entries().stream().filter(action -> action.id().equals("open_logistics")).findFirst().ifPresent(action -> {
                var logistics = new UiMenuButton(action.name(), DiplomacyHeader.scaled(290, pane), height - DiplomacyHeader.scaled(48, pane), DiplomacyHeader.scaled(221, pane), DiplomacyHeader.scaled(36, pane),
                        () -> dev.hoi.client.network.NetworkScreens.openForeignLogistics(target)).background("agency/operations/gfx_button_221x34/frame_0").sound("ui.close").nativeFont(UiNativeFont.VCR_14, 17 / 36f);
                logistics.active = action.enabled() && sending == null;
                logistics.setTooltip(dev.hoi.client.ui.tooltip.Tooltips.createExact(action.detail()));
                addRenderableWidget(logistics);
            });
        }
        if (actionsVisible()) {
            float s = pane / 550f, pitch = 29 * s, rowsTop = actionsTop() + 32 * s;
            var rows = view.actions().entries().stream().filter(action -> listed(action.id())).toList();
            actionScroll = Math.clamp(actionScroll, 0, actionBar().maximum());
            for (int index = 0; index < rows.size(); index++) {
                var action = rows.get(index);
                float actionY = rowsTop + index * pitch - actionScroll;
                if (actionY < rowsTop || actionY + 28 * s > height - 33) continue;
                var button = new DiplomacyActionButton(action, actionsLeft() + 12 * s, actionY, 228 * s, 28 * s, () -> choose(action));
                button.active = action.enabled() && sending == null;
                addRenderableWidget(button);
            }
        }
    }
    private boolean actionsVisible() { return view != null && !ledger && !choosing && view.actions() != null && !view.actions().entries().isEmpty(); }
    private float actionsLeft() { return 266 * pane / 550f; }
    private dev.hoi.client.ui.UiScrollBar actionBar() {
        float s = pane / 550f, rowsTop = actionsTop() + 32 * s;
        long rows = view.actions().entries().stream().filter(action -> listed(action.id())).count();
        return new dev.hoi.client.ui.UiScrollBar(Math.round(508 * s), actionsTop(), height - 31, (int)(height - 33 - rowsTop), (int)Math.ceil(rows * 29 * s));
    }
    private int actionsTop() { return bodyTop() - 4; }
    private void choose(CountryView.Action action) {
        String id = action.id();
        if (id.startsWith("page_") || leaseAction(id) || id.equals("volunteers")) { actionScroll = 0; send(action, id); }
        else DialogCoordinator.setContent(id.equals("join") || id.equals("transfer")
                ? new DiplomacyTargets(this, action, view.actions().entries().stream().filter(entry -> entry.id().startsWith(id + ":")).toList())
                : id.equals("recall_volunteers") ? new DiplomacyVolunteerRecall(this, action) : new DiplomacyConfirmation(this, action));
    }
    void send(CountryView.Action action, String id) {
        if (sending != null || view == null || view.actions() == null || !actionAvailable.getAsBoolean()) return;
        sending = action; ticks = 1;
        actionTransport.accept(new CountryPayloads.Action(token, view.actions().session(), view.actions().revision(), id, 0));
        rebuildWidgets();
    }
    private List<MenuView.Entry> entries() {
        if (ledger) return view.report(domain).entries();
        return view.relations().stream().map(r -> new MenuView.Entry(r.name(), "",
                relationTooltip(r))).toList();
    }
    private static String relationTooltip(CountryView.Relation relation) {
        return relation.detail().isEmpty() ? relation.name() + "\n" + relation.countries().stream().map(CountryView.Choice::name).collect(java.util.stream.Collectors.joining("\n"))
                : relation.detail();
    }
    String relationTooltipAt(double x, double y) {
        if (view == null || ledger || choosing || x < 9 || x >= pane / 2 - 3 || y < bodyTop() || y >= height - 33) return "";
        int row = Math.floorDiv((int)(y - relationsTop() + scroll), relationPitch());
        int rowY = relationsTop() + row * relationPitch() - scroll;
        if (row < 0 || row >= view.relations().size() || y >= rowY + relationPitch() - 2) return "";
        var relation = view.relations().get(row);
        int flag = relation.countryDetails().isEmpty() ? -1 : flagIndex(x, y);
        return flag < 0 ? relationTooltip(relation) : relation.countryDetails().get(flag);
    }
    private int relationsTop() { return bodyTop() + DiplomacyHeader.scaled(9, pane); }
    private int bodyTop() { return choosing ? DiplomacyHeader.tabs(top) + 25 : ledger ? DiplomacyHeader.tabs(top) + 75 : DiplomacyHeader.body(top, pane); }
    private int relationPitch() { return DiplomacyHeader.scaled(50, pane); }
    String ledgerDetailAt(double x, double y) { return intelLedger == null ? "" : intelLedger.detailAt(x, y); }
    @Override public void tick() {
        if (sending != null && ++ticks >= 100) {
            sending = null;
            ticks = 0;
            rebuildWidgets();
        }
        if (sending == null && ticks++ % 40 == 0 && ClientPlayNetworking.canSend(CountryPayloads.Request.TYPE)) {
            token = UUID.randomUUID().toString(); ClientPlayNetworking.send(new CountryPayloads.Request(token, target));
        }
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        assets.beginFrame();
        HudMenuBar.draw(g, width, view == null ? CountryHud.UNKNOWN : view.hud(), mx, my, hudScroll);
        UiMenuStyle.window(g, UiMenuStyle.DIPLOMACY, DiplomacyHeader.LEFT, top - 2, pane, height - top + 2);
        UiMenuStyle.title(g, font, UiMenuStyle.DIPLOMACY, "외교", DiplomacyHeader.LEFT, top - 2, pane);
        if (view == null) dev.hoi.client.ui.UiText.text(g, font, "서버 정보 불러오는 중…", 12, top + 38, UiMenuStyle.MUTED);
        else if (choosing) list.draw(g, font, view, mx, my);
        else {
            MenuView.Entry[] stats = {DiplomacyHeader.entry(view, "안정도"), DiplomacyHeader.entry(view, "전쟁 지지도")};
            int[] opinions = view.opinion() == null ? new int[2] : new int[]{view.opinion().ours(), view.opinion().theirs()};
            var statTexts = new String[2]; var opinionTexts = new String[2];
            for (int i = 0; i < 2; i++) {
                String value = stats[i].value();
                statTexts[i] = value.endsWith("%") ? ProtocolNumberBounds.percent(stats[i].progress(), 0) : value.equals("정보 없음") ? "0" : value;
                opinionTexts[i] = (opinions[i] > 0 ? "+" : "") + opinions[i];
            }
            float s = pane / 550f, scale = dev.hoi.client.ui.UiText.scale(font);
            var row = DiplomacyHeader.titleRow(s, 7 * scale, headerWidths(opinionTexts), headerWidths(statTexts));
            g.pose().pushMatrix();
            g.pose().translate(DiplomacyHeader.LEFT, -2);
            if (!view.player().isEmpty()) {
                float left = row.box() - 157 * s;
                UiAssets.drawExact(g, "production/picker/text_bg", left, top + 9 * s, 168 * s, 33 * s);
                UiAssets.drawExact(g, "diplomacy/players_icon", left + 10 * s, top + 15 * s, 20 * s, 20 * s);
                headerText(g, view.player(), left + 33 * s, top + 25.5f * s, 120 * s, -1, UiMenuStyle.TEXT);
            } else if (view.opinion() != null) {
                for (int i = 0; i < 2; i++) {
                    float x = i == 0 ? row.ours() : row.theirs();
                    headerText(g, opinionTexts[i], x, top + (i == 0 ? row.oursTop() : row.theirsTop()) + 4 * scale, (i == 0 ? row.box() - 9 * s : row.ours() - 2 * s) - x, 0, opinions[i] < 0 ? 0xFFFF4444 : opinions[i] > 0 ? 0xFF44FF44 : UiMenuStyle.TEXT);
                }
                CountryFlags.draw(g, "country/" + view.viewer().toLowerCase(Locale.ROOT) + "/flag", "small", row.ours() - 32 * s, top + row.viewerFlag(), 20 * s, 17 * s);
                CountryFlags.draw(g, "country/" + view.target().toLowerCase(Locale.ROOT) + "/flag", "small", row.ours() + 12 * s, top + row.targetFlag(), 20 * s, 17 * s);
            }
            UiAssets.drawExact(g, "diplomacy/unity_bg", row.box(), top + 10 * s, 472 * s - row.box(), 33 * s);
            for (int i = 0; i < 2; i++) {
                var stat = stats[i];
                float x = i == 0 ? row.stability() : row.warSupport(), icon = i == 0 ? row.icon() : 443 * s;
                UiAssets.drawExact(g, i == 0 ? "hud/stability" : "hud/war_support", icon, top + 14 * s, (i == 0 ? 27 : 26) * s, (i == 0 ? 25 : 24) * s);
                headerText(g, statTexts[i], x, top + 26.5f * s, icon - (i == 0 ? s : 2 * s) - x, 0, UiMenuStyle.TEXT);
                if (mx + 3 >= (i == 0 ? row.box() + s : row.icon() + 27 * s) && mx + 3 < icon + 27 * s && my + 2 >= top + 10 * s && my + 2 < top + 43 * s)
                    dev.hoi.client.ui.tooltip.Tooltips.drawExact(g, font, dev.hoi.client.ui.country.CountryDisplays.name(view.target(), view.name()) + " · " + stat.name() + ": " + (stat.value().endsWith("%") ? ProtocolNumberBounds.percent(stat.progress(), 2) : stat.value()), mx, my);
            }
            g.pose().popMatrix();
            int headerX = DiplomacyHeader.scaled(133, pane), headerW = DiplomacyHeader.scaled(399, pane), infoTop = top + 23;
            UiAssets.nineSlice(g, "diplomacy/header", headerX, top + 21, headerW, DiplomacyHeader.scaled(71, pane), 5, pane / 550.0);
            int flagH = 32, flagW = flagH * 98 / 67;
            HudMenuBar.drawFlag(g, view.target(), (headerX - flagW) / 2, infoTop, flagW, flagH);
            int headerEdge = Math.max(1, DiplomacyHeader.scaled(5, pane));
            int ideologyCell = headerEdge + Math.round((headerW - headerEdge * 2) * 91f / 388);
            int ideologyX = headerX + headerEdge, textX = headerX + ideologyCell + 5;
            var ideology = DiplomacyHeader.entry(view, "이념");
            UiAssets.draw(g, ideology.icon().isEmpty() ? "politics/empty/ideology" : ideology.icon(), ideologyX, infoTop, Math.max(1, ideologyCell - headerEdge), 32);
            String faction = view.diplomacy().stream().filter(e -> e.name().equals("세력")).map(MenuView.Entry::value).findFirst().orElse("세력 없음");
            var factionEntry = DiplomacyHeader.entry(view, "세력");
            boolean factionIcon = !factionEntry.icon().isEmpty() && !factionEntry.value().isBlank()
                    && !Set.of("세력 없음", "미가입", "없음", "정보 없음", "—").contains(factionEntry.value().strip());
            String[] info = {dev.hoi.client.ui.country.CountryDisplays.name(view.target(), view.name()), faction, DiplomacyHeader.entry(view, "지도자").value()};
            for (int i = 0; i < info.length; i++)
                dev.hoi.client.ui.UiText.scrollingCell(g, font, Component.literal(info[i]), textX, infoTop + i * 10, pane - textX - (factionIcon ? 50 : 15), 10, UiMenuStyle.TEXT, false);
            if (factionIcon) {
                UiAssets.draw(g, factionEntry.icon(), pane - 47, infoTop, 32, 32);
                if (mx >= pane - 47 && mx < pane - 15 && my >= infoTop && my < infoTop + 32)
                    dev.hoi.client.ui.tooltip.Tooltips.draw(g, font, factionEntry.detail().isEmpty() ? factionEntry.value() : factionEntry.detail(), mx, my);
            }
            int half = (pane - 18) / 2;
            UiAssets.nineSlice(g, AgencyIntelLedger.source("tab_intel_ledger", ledger ? 0 : 1), 4, DiplomacyHeader.tabs(top), half, 20, 5, pane / 550.0);
            UiAssets.nineSlice(g, AgencyIntelLedger.source("tab_intel_ledger", ledger ? 1 : 0), 8 + half, DiplomacyHeader.tabs(top), half, 20, 5, pane / 550.0);
            if (ledger) for (var d : AgencyIntelDomain.values()) {
                int cell = (pane - 16) / 4, x = 5 + d.ordinal() * cell;
                int y = DiplomacyHeader.tabs(top) + 25;
                UiAssets.nineSlice(g, AgencyIntelLedger.source("intel_ledger_tab_btn", domain == d ? 1 : 0), x, y, cell, 30, 5, pane / 550.0);
                UiAssets.draw(g, d.icon, x + (cell - 22) / 2, y + 1, 22, 16);
                dev.hoi.client.ui.UiText.centered(g, font, Math.round(view.report(d).percent()) + "%", x, y + 17, cell, 12, UiMenuStyle.BUTTON);
            }
            if (!ledger) header.draw(g, font, view, pane, top, assets);
            if (!ledger) {
                assets.tile(g, "commander/commands/tiled_window_1b_thin_border/frame_0", 5, bodyTop() - 4, pane / 2 - 8, Math.max(6, height - 27 - bodyTop()), 64, 64, pane / 550.0);
                int actionsX = Math.round(actionsLeft());
                assets.tile(g, "commander/commands/tiled_window_1b_thin_border/frame_0", actionsX, actionsTop(), (int)(531 * s) - actionsX, Math.max(6, height - 27 - bodyTop()), 64, 64, pane / 550.0);
                UiAssets.drawExact(g, "diplomacy/header_short", actionsLeft() + 8 * s, actionsTop() + 6 * s, 233 * s, 112 * s);
                if (actionsVisible()) actionBar().draw(g, actionScroll);
            }
            if (intelLedger != null) intelLedger.draw(g, font);
            g.enableScissor(6, bodyTop(), pane - 6, height - 33);
            for (int i = 0; !ledger && i < entries().size(); i++) {
                int y = relationsTop() + i * relationPitch() - scroll;
                if (y + relationPitch() - 2 < bodyTop() || y > height - 33) continue;
                UiAssets.draw(g, "diplomacy/relations", 9, y + DiplomacyHeader.scaled(3, pane), DiplomacyHeader.scaled(235, pane), DiplomacyHeader.scaled(44, pane));
                if (entries().get(i).name().equals("정보가 충분하지 않습니다"))
                    UiAssets.draw(g, "intel/no_intel", 9, y, pane / 2 - 12, 36);
                var relation=view.relations().get(i);
                int[] iconSize=UiAssets.imageSize(relation.icon());
                UiAssets.draw(g,relation.icon(),9-DiplomacyHeader.scaled(3,pane),y+DiplomacyHeader.scaled(12,pane),DiplomacyHeader.scaled(iconSize[0],pane),DiplomacyHeader.scaled(iconSize[1],pane));
                int fw=DiplomacyHeader.scaled(47,pane),fh=DiplomacyHeader.scaled(32,pane);
                g.enableScissor(9 + DiplomacyHeader.scaled(40, pane), y + DiplomacyHeader.scaled(3, pane), 9 + DiplomacyHeader.scaled(200, pane), y + DiplomacyHeader.scaled(47, pane));
                for(int j=0;j<relation.countries().size();j++) {
                    var country=relation.countries().get(j);
                    int fx=dev.hoi.client.ui.country.CountryFlagStack.left(j,relation.countries().size(),9+DiplomacyHeader.scaled(40,pane),DiplomacyHeader.scaled(160,pane),fw);
                    assets.relationFlag(g,"country/"+country.tag().toLowerCase(Locale.ROOT)+"/flag",fx,DiplomacyHeader.flagTop(y,pane),fw,fh);
                }
                g.disableScissor();
            }
            g.disableScissor();
        }
        if (!choosing || view == null) UiAssets.draw(g, AgencyIntelLedger.source("main_screens_bottom", 0), DiplomacyHeader.LEFT, height - DiplomacyHeader.scaled(55, pane), pane, DiplomacyHeader.scaled(55, pane));
        super.extractRenderState(g, mx, my, delta);
        String relationTooltip = relationTooltipAt(mx, my);
        if (!relationTooltip.isEmpty()) dev.hoi.client.ui.tooltip.Tooltips.drawExact(g, font, relationTooltip, mx, my);
        if (intelLedger != null) {
            int cell = (pane - 16) / 4, tabs = DiplomacyHeader.tabs(top) + 25;
            String tooltip = my >= tabs && my < tabs + 30 && mx >= 5 && mx < 5 + 4 * cell ? view.report(AgencyIntelDomain.values()[(int)((mx - 5) / cell)]).tooltip() : intelLedger.detailAt(mx, my);
            if (!tooltip.isEmpty()) dev.hoi.client.ui.tooltip.Tooltips.drawWide(g, font, tooltip, mx, my);
        }
        if (view != null && !ledger && !choosing) {
            art.draw(g, view, pane, top);
            art.tooltip(g, font, view, pane, top, mx, my);
            var focus = header.focusAt(view, mx, my, pane, top);
            if (focus != null) dev.hoi.client.ui.tooltip.Tooltips.drawExact(g, font, focus.detail(), mx, my);
            var spirit = header.spiritAt(mx, my, pane, top);
            var party = header.partyAt(view,mx,my,pane,top);
            if(party!=null) dev.hoi.client.ui.tooltip.Tooltips.drawExact(g,font,party.detail(),mx,my);
            if (header.leaderAt(mx, my, pane, top))
                leaderTooltipScroll = dev.hoi.client.ui.politics.PoliticsTooltip.drawLeader(g, font, DiplomacyHeader.entry(view, "지도자"),
                        view.target(), dev.hoi.client.ui.country.CountryDisplays.name(view.target(), view.name()), mx, my, width, height, leaderTooltipScroll);
            else leaderTooltipScroll = 0;
            if (!java.util.Objects.equals(spirit, hoveredSpirit)) spiritTooltipScroll = 0;
            hoveredSpirit = spirit;
            if (spirit != null) spiritTooltipScroll = dev.hoi.client.ui.politics.PoliticsTooltip.draw(g, font,
                    new MenuView.Entry(spirit.name(), "", spirit.detail().substring("국가 정신\n".length()), spirit.progress(), spirit.icon()),
                    mx, my, width, height, spiritTooltipScroll);
        } else art.leave();
    }
    CountryView.Choice flagAt(double x,double y) {
        int index=flagIndex(x,y);
        return index<0?null:view.relations().get(Math.floorDiv((int)(y-relationsTop()+scroll),relationPitch())).countries().get(index);
    }
    private int flagIndex(double x,double y) {
        if(view==null||ledger||choosing||x<9||x>=pane/2-3||y<bodyTop()||y>=height-33||view.relations().isEmpty())return -1;
        int row=Math.floorDiv((int)(y-relationsTop()+scroll),relationPitch());
        if(row<0||row>=view.relations().size())return -1;
        var countries=view.relations().get(row).countries();
        int fw=DiplomacyHeader.scaled(47,pane),fh=DiplomacyHeader.scaled(32,pane);
        float ry=DiplomacyHeader.flagTop(relationsTop()+row*relationPitch()-scroll,pane);
        if (x < 9 + DiplomacyHeader.scaled(40, pane) || x >= 9 + DiplomacyHeader.scaled(200, pane)) return -1;
        for(int i=0;i<countries.size();i++) {
            int fx=dev.hoi.client.ui.country.CountryFlagStack.left(i,countries.size(),9+DiplomacyHeader.scaled(40,pane),DiplomacyHeader.scaled(160,pane),fw);
            int visible=dev.hoi.client.ui.country.CountryFlagStack.visibleWidth(i,countries.size(),9+DiplomacyHeader.scaled(40,pane),DiplomacyHeader.scaled(160,pane),fw);
            if(x>=fx&&x<fx+visible&&y>=ry&&y<ry+fh)return i;
        }
        return -1;
    }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event,boolean twice) {
        if (intelLedger != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            String folder = intelLedger.doctrineFolder(event.x(), event.y());
            if (!folder.isEmpty()) {
                dev.hoi.client.audio.AudioUiSounds.play("ui.click");
                dev.hoi.client.screen.doctrine.DoctrineScreen.open(this, folder, view.target());
                return true;
            }
            if (intelLedger.click(event.x(), event.y())) return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && actionsVisible() && actionBar().contains(event.x(), event.y())) {
            var bar = actionBar();
            if (bar.arrow(event.y())) actionScroll = bar.step(event.y(), actionScroll, Math.max(14, DiplomacyHeader.scaled(29, pane)));
            else { draggingActions = true; actionScroll = bar.offset(event.y()); }
            rebuildWidgets();
            return true;
        }
        if (choosing && view != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (super.mouseClicked(event, twice)) return true;
            String tag = list.click(view, event.x(), event.y());
            if (tag != null && !tag.isEmpty()) select(tag);
            return tag != null;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && view != null && !ledger && !choosing && header.pressSpirits(event.x(), event.y(), pane, top)) return true;
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && view != null && !ledger && !choosing
                && DiplomacyHeader.focusButton(event.x(), event.y(), pane, top)) {
            dev.hoi.client.audio.AudioUiSounds.play("ui.click");
            dev.hoi.client.network.NetworkScreens.openForeignFocus(this, view.target());
            return true;
        }
        if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            var country=flagAt(event.x(),event.y());
            if(country!=null){select(country.tag());return true;}
        }
        return super.mouseClicked(event,twice);
    }
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && header != null && header.dragSpirits(event.y(), pane, top)) return true;
        if (draggingActions && event.button() == InputConstants.MOUSE_BUTTON_LEFT && actionsVisible()) { actionScroll = actionBar().offset(event.y()); rebuildWidgets(); return true; }
        return event.button() == InputConstants.MOUSE_BUTTON_LEFT && (intelLedger != null && intelLedger.drag(event.x(), event.y()) || choosing && view != null && list.drag(view, event.y())) || super.mouseDragged(event, dx, dy);
    }
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if (draggingActions) { draggingActions = false; return true; }
        if (header != null && header.releaseSpirits()) return true;
        return list.release() || intelLedger != null && intelLedger.release() || super.mouseReleased(event);
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (view != null && !ledger && !choosing && art.scroll(view, pane, top, x, y, vertical)) return true;
        if (intelLedger != null && intelLedger.scroll(x, y, vertical)) return true;
        if (choosing && view != null && list.scroll(view, x, y, vertical)) return true;
        if (y < HudMenuBar.STATS_HEIGHT && x >= 40 && x < HudMenuBar.statsRight(width)) {
            hudScroll = HudMenuBar.scroll(width, view == null ? CountryHud.UNKNOWN : view.hud(), hudScroll, horizontal, vertical); return true;
        }
        if (view != null && !ledger && !choosing && header.spiritAt(x, y, pane, top) != null
                && (com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_RSHIFT))) {
            spiritTooltipScroll -= (int)(vertical * 3); return true;
        }
        if (view != null && !ledger && !choosing && header.scrollSpirits(x, y, horizontal != 0 ? horizontal : vertical, pane, top)) return true;
        if (view != null && !ledger && !choosing && header.leaderAt(x, y, pane, top) && (com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_RSHIFT))) {
            leaderTooltipScroll -= (int)(vertical * 3); return true;
        }
        if (x < pane && y >= bodyTop()) {
            if (actionsVisible() && x >= actionsLeft()) actionScroll -= (int)(vertical * Math.max(14, DiplomacyHeader.scaled(29, pane)));
            else scroll -= (int)(vertical * 39);
            rebuildWidgets(); return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (InputSidebarMovement.consumes(minecraft, event)) return true;
        return super.keyPressed(event);
    }
    @Override public boolean keyReleased(KeyEvent event) { return InputSidebarMovement.consumes(minecraft, event) || super.keyReleased(event); }
    @Override public int unitHudLeft(){return pane;}
    @Override public boolean allowsMovement() { return true; }
    @Override public void removed() { assets.close(); InputSidebarMovement.release(minecraft); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean isInGameUi() { return true; }
    private float[] headerWidths(String[] values) {
        var widths = new float[values.length];
        for (int i = 0; i < values.length; i++) widths[i] = font.width(values[i]) * dev.hoi.client.ui.UiText.scale(font);
        return widths;
    }
    private void headerText(GuiGraphicsExtractor g, String value, float x, float center, float width, int align, int color) {
        var line = Component.literal(value).getVisualOrderText(); float scale = dev.hoi.client.ui.UiText.scale(font);
        dev.hoi.client.ui.UiText.marquee(g, font, line, x, dev.hoi.client.ui.UiText.centeredY(font, line, center - 10, 20, scale), width, scale, color, true, align);
    }
    private final class DiplomacyActionButton extends Button {
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { dev.hoi.client.audio.AudioUiSounds.play("ui.click"); }
        private final CountryView.Action definition;
        private final net.minecraft.client.gui.components.Tooltip detailTooltip, predictionTooltip;
        private boolean predicted;
        private final float ax, ay, aw, ah;
        DiplomacyActionButton(CountryView.Action definition, float x, float y, float w, float h, Runnable action) {
            super((int)Math.floor(x), (int)Math.floor(y), (int)Math.ceil(x + w) - (int)Math.floor(x), (int)Math.ceil(y + h) - (int)Math.floor(y), Component.literal(definition.name()), b -> action.run(), DEFAULT_NARRATION);
            this.definition = definition;
            ax = x; ay = y; aw = w; ah = h;
            detailTooltip = definition.detail().isEmpty() ? null : dev.hoi.client.ui.tooltip.Tooltips.createExact(definition.detail());
            predictionTooltip = definition.prediction().isEmpty() ? null : dev.hoi.client.ui.tooltip.Tooltips.createExact(definition.prediction());
            setTooltip(detailTooltip);
        }
        private float iconX() { return ax + 202 * pane / 550f; }
        private float iconY() { return ay + 4 * pane / 550f; }
        boolean predictionAt(double x, double y) {
            float s = pane / 550f;
            return DiplomacyConfirmation.answered(definition) && x >= iconX() && x < iconX() + 24 * s && y >= iconY() && y < iconY() + 21 * s;
        }
        @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
            boolean prediction = predictionTooltip != null && predictionAt(mx, my);
            if (prediction != predicted) { predicted = prediction; setTooltip(prediction ? predictionTooltip : detailTooltip); }
            float s = pane / 550f;
            g.pose().pushMatrix();
            g.pose().translate(ax - getX(), ay - getY());
            int x = getX(), y = getY(), h = Math.round(ah);
            UiAssets.drawExact(g, "diplomacy/" + (active ? "action" : "action_disabled"), x, y, aw, ah);
            int right = x + Math.round(223 * s);
            if (DiplomacyConfirmation.answered(definition)) {
                UiAssets.drawExact(g, "commander/commands/accept_decline_icon/frame_" + DiplomacyConfirmation.answer(definition), x + 202 * s, y + 4 * s, 24 * s, 21 * s);
                right = Math.min(right, x + (int)Math.floor(202 * s) - 1);
            }
            var row = new UiMenuStyle.Frame(x, y, s);
            double end = Math.min(222, (right - x) / (double)s), left = end;
            for (var cost : definition.costs().reversed()) {
                String icon = cost.icon().equals("command_power") ? "hud/command_power" : "politics/choice/political_power/frame_0";
                int[] size = UiAssets.imageSize(icon);
                left = UiMenuStyle.number(g, font, row, cost.amount(), end, 14, 0xFF000000 | (cost.lacking() ? dev.hoi.client.ui.tooltip.Tooltips.BAD : dev.hoi.client.ui.tooltip.Tooltips.GOLD)) - 9 - size[0];
                row.art(g, icon, left, (28 - size[1]) / 2.0);
                end = left - 9;
            }
            int textLeft = x + Math.round(6 * s), textRight = definition.costs().isEmpty() ? right : (int)Math.floor(row.x(left)) - 2;
            dev.hoi.client.ui.UiText.scrollingCell(g, font, getMessage(), textLeft, y, Math.max(1, textRight - textLeft), h, 0xFFFFFFFF, false);
            g.pose().popMatrix();
        }
    }

}
