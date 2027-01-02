package dev.hoi.client.screen.politics;

import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.UiMenuButton;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiPanelLayout;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiImageButton;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.protocol.menu.MenuTab;
import dev.hoi.client.screen.dialog.DialogScreen;
import dev.hoi.client.ui.hud.HudVisibility;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PoliticsChoice extends DialogScreen implements dev.hoi.client.ui.UiPanelSlide.SlidePanel {
    public static final String VACANT = "hoi:politics/vacant";
    static final int COST_RIGHT = 221;
    private static final String APPLIED = "적용 중", WINDOW = "politics/choice/window/frame_0", UNAVAILABLE = "keywords/agency_trigger_no";
    private static final int COLUMN = 231, UNAVAILABLE_SPACE = 17, BLOCKED = 0xFFA0A0A0;
    private record Rows(int top, int margin, int x, int y, int pitch, int tail) {}
    private static final Rows SPIRITS = new Rows(112, 8, 7, 121, 74, 16), STAFF = new Rows(104, 15, 10, 114, 74, 0), IDEAS = new Rows(46, 16, 10, 56, 75, 0);
    private final Screen parent;
    private final java.util.function.Consumer<dev.hoi.protocol.dialog.DialogPayloads.Action> sender;
    private final java.util.Map<net.minecraft.client.gui.components.AbstractWidget, String> officerTooltips = new java.util.IdentityHashMap<>();
    private String hoveredOfficer="";
    private dev.hoi.client.ui.tooltip.Tooltips.ScrolledTooltip tooltipBounds;
    public dev.hoi.client.ui.tooltip.Tooltips.ScrolledTooltip tooltipBounds() {return tooltipBounds;}
    private int tooltipScroll;
    private boolean pending;
    private int left, top, pane, bottom, scroll;
    private UiMenuStyle.Frame frame;
    private boolean dragging;
    public PoliticsChoice(DialogView view, Screen parent) { this(view,parent,null); }
    public PoliticsChoice(DialogView view, Screen parent,
            java.util.function.Consumer<dev.hoi.protocol.dialog.DialogPayloads.Action> sender) {
        super(view); this.parent=parent; this.sender=sender;
    }
    @Override public void update(DialogView next) {
        if(!view().token().equals(next.token()) || next.revision()<view().revision() || pending&&next.revision()==view().revision())return;
        pending=false; super.update(next);
    }
    private void submitPoliticsChoice(String id) {
        if(pending || view().token().isEmpty())return;
        if(sender==null && !net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.canSend(dev.hoi.protocol.dialog.DialogPayloads.Action.TYPE))return;
        pending=true;
        for(var child:children())if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;
        var action=new dev.hoi.protocol.dialog.DialogPayloads.Action(view().token(),view().revision(),id);
        if(sender!=null)sender.accept(action);
        else net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(action);
    }
    public void dismiss() { minecraft.gui.setScreen(parent); }
    private boolean advisor() { return view().image().startsWith("advisor/"); }
    private boolean minister() { return view().image().startsWith("minister/"); }
    public boolean spirit() { return view().image().startsWith("officer/"); }
    private boolean law() { return !advisor() && !minister() && !spirit(); }
    private Rows rows() { return spirit() ? SPIRITS : advisor() ? STAFF : IDEAS; }
    private UiMenuStyle.Frame row(int index) {
        int column = law() ? 0 : index % 2, line = law() ? index : index / 2;
        return new UiMenuStyle.Frame(frame.x(rows().x() + COLUMN * column), frame.y(rows().y() + rows().pitch() * line) - scroll, frame.scale());
    }
    private boolean selectable(String id) { return view().choices().stream().anyMatch(c -> c.id().equals(id)); }
    public static String cost(DialogView.Tile tile) { int cut = tile.value().indexOf('\n'); return cut < 0 ? tile.value() : tile.value().substring(0, cut); }
    public static java.util.List<String> traits(DialogView.Tile tile) {
        int cut = tile.value().indexOf('\n');
        if (cut < 0) return java.util.List.of();
        var lines = new java.util.ArrayList<String>();
        for (String line : tile.value().substring(cut + 1).split("\\R")) if (!line.isBlank()) lines.add(line.strip());
        if (lines.size() > 2) { String rest = String.join(" ", lines.subList(1, lines.size())); lines.subList(1, lines.size()).clear(); lines.add(rest); }
        return java.util.List.copyOf(lines);
    }
    UiScrollBar bar() {
        int from = frame.iy(rows().top()), to = bottom - frame.len(rows().margin()), lines = law() ? view().tiles().size() : (view().tiles().size() + 1) / 2;
        return new UiScrollBar(frame.ix(474), from, to, to - from, frame.len(rows().y() - rows().top() + rows().pitch() * lines + rows().tail()));
    }
    private void drawSpirits(GuiGraphicsExtractor g) {
        String branch = view().image().substring(8), name = view().title();
        int shift = switch (branch) { case "navy" -> 1; case "air" -> 2; default -> 0; }, height = Math.round((bottom - frame.y()) / frame.scale());
        frame.tile(g, "commander/commands/tiled_plain_bg/frame_0", 0, 0, 500, height, 64, UiMenuStyle.TILE);
        frame.tile(g, "officer/" + branch + "/spirit", 5 * shift - 20, 50, new int[]{520, 508, 500}[shift], 66, 228, 0);
        frame.art(g, "officer/medal/" + (name.contains("사관학교") ? "academy" : name.contains("사령부") ? "command" : branch), 201, 32, 109 * .75, 115 * .75);
        UiMenuStyle.title(g, UiNativeFont.VCR02_20.font(), frame, name, 36, 11.5, 410, 0, 0xFFFFFFFF);
        UiMenuStyle.text(g, font, frame, Tooltips.officerText(view().subtitle()), 36, 31, 410, 0, 0xFFFFFFFF);
        frame.tile(g, "diplomacy/dialog/panel_dark", 0, 108, 500, height - 112, 64, UiMenuStyle.TILE);
    }
    @Override protected void init() {
        officerTooltips.clear();tooltipBounds=null;
        if (parent != null && (parent.width != width || parent.height != height)) parent.resize(width, height);
        if (spirit()) {
            float unit = UiPanelLayout.width(MenuTab.OFFICER_CORPS, width) / 550f;
            frame = new UiMenuStyle.Frame(Math.min(540 * unit, width - 500 * unit), HudMenuBar.windowTop(width) + 2 * unit, unit);
            bottom = Math.min(frame.iy(658), height - 3);
        } else {
            left = 355;
            pane = Math.min(250, width - left - 6);
            if (pane < 170) { pane = Math.min(250, width - 12); left = width - pane - 6; }
            frame = new UiMenuStyle.Frame(left, 40, pane / 500f);
            bottom = Math.min(frame.iy(advisor() ? 590 : 600), height - 10);
        }
        left = frame.ix(0); top = frame.iy(0); pane = frame.len(500);
        addRenderableWidget(UiMenuStyle.close("menu/close", frame.x(spirit() ? 458 : 450), frame.y(spirit() ? 5 : advisor() ? 12 : 10), frame.size(32), frame.size(33), this::onClose));
        scroll = Math.clamp(scroll, 0, bar().maximum());
        var bar = bar();
        for (int i = 0; i < view().tiles().size(); i++) {
            var tile = view().tiles().get(i); var row = row(i);
            String choice = advisor() && current(tile) && selectable(VACANT) ? VACANT : tile.section();
            Runnable action = () -> submitPoliticsChoice(choice);
            var button = UiImageButton.clip(spirit() ? new PoliticsSpiritButton(tile, row, bar, "hud/" + view().image().substring(8) + "_experience", action)
                    : law() ? new UiMenuButton(tile.name(), row.ix(0), row.iy(0), row.ix(462) - row.ix(0), row.iy(74) - row.iy(0), action).caption("").background("none")
                    : new PoliticsPersonButton(tile, row, bar, minister(), action), bar.top(), bar.bottom());
            if (button.getHeight() == 0) continue;
            button.active = !pending && selectable(choice);
            if (!law()) officerTooltips.put(button, "§e" + tile.name() + "§r\n" + tile.detail());
            else button.setTooltip(tile.name().equals("공석") || tile.icon().equals("politics/vacant") ? null : choiceTooltip(tile.name(), tile.detail().stripTrailing()));
            addRenderableWidget(button);
        }
    }
    private static net.minecraft.client.gui.components.Tooltip choiceTooltip(String name, String detail) {
        var title = Component.literal(name).withColor(dev.hoi.client.ui.tooltip.Tooltips.GOLD);
        var full = Component.empty().append(title).append("\n" + dev.hoi.client.ui.tooltip.TooltipDelay.full(detail));
        return dev.hoi.client.ui.tooltip.TooltipDelay.delayed(detail) ? dev.hoi.client.ui.tooltip.Tooltips.delayed(Component.empty().append(title).append(("\n" + dev.hoi.client.ui.tooltip.TooltipDelay.summary(detail)).stripTrailing()), full) : dev.hoi.client.ui.tooltip.Tooltips.create(full);
    }
    private void drawWindow(GuiGraphicsExtractor g) {
        int height = Math.round((bottom - frame.y()) / frame.scale()), list = advisor() ? 98 : 42, shown = height - list - (advisor() ? 0 : 4);
        frame.tile(g, WINDOW, 0, 0, 500, height, 64, UiMenuStyle.TILE);
        frame.tile(g, WINDOW, 0, list, 500, shown, 64, UiMenuStyle.TILE);
        frame.tile(g, "politics/choice/overlay/frame_0", -1, list, 500, shown, 144, 0);
        UiMenuStyle.title(g, UiNativeFont.VCR02_20.font(), frame, view().title(), 50, advisor() ? 14 : 16, 400, 0, 0xFFFFFFFF);
        UiMenuStyle.text(g, font, frame, Tooltips.officerText(view().subtitle()), 50, 37, 400, 0, 0xFFFFFFFF);
        if (advisor()) frame.art(g, "politics/choice/header/frame_" + switch (view().image().substring(8)) { case "navy_chief" -> 1; case "air_chief" -> 2; case "high_command" -> 3; default -> 0; }, 1, 45);
        if (view().tiles().isEmpty()) UiMenuStyle.text(g, font, frame, Tooltips.officerText(view().body()), 12, rows().y() + 33, 476, -1, UiMenuStyle.MUTED);
    }
    private void drawLaws(GuiGraphicsExtractor g) {
        var bar = bar();
        g.enableScissor(left, bar.top(), bar.x(), bar.bottom());
        for (int i = 0; i < view().tiles().size(); i++) {
            var tile = view().tiles().get(i); var row = row(i);
            boolean current = current(tile);
            int costWidth = costWidth(tile);
            g.pose().pushMatrix();
            g.pose().translate(row.x(0), row.y(0));
            g.pose().scale(2 * row.scale());
            UiAssets.draw(g, "politics/choice/list_entry/frame_" + (current ? 1 : 0), 0, 0, 231, 37);
            if (grayscale(tile)) UiAssets.drawGrayscale(g, tile.icon(), 5, 2, 31, 34);
            else UiAssets.draw(g, tile.icon(), 5, 2, 31, 34);
            dev.hoi.client.ui.UiText.left(g, font, Component.literal(tile.name()).withStyle(s -> s.withBold(true)), 42, 3, current ? 185 : Math.max(1, 91 - costWidth / 2), 31, 0xFFFFFFFF);
            if (!current) drawCost(g, tile, 135 - costWidth / 2, 14);
            g.pose().popMatrix();
        }
        g.disableScissor();
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        HudVisibility.behind(g, this, mx, my, delta);
        if (spirit()) drawSpirits(g); else drawWindow(g);
        if (law()) drawLaws(g);
        superWidgets(g, mx, my, delta);
        bar().draw(g, scroll);
        if (!law()) {
            String text = officerTooltips.entrySet().stream().filter(entry -> dev.hoi.client.ui.tooltip.Tooltips.contains(entry.getKey(),mx,my))
                    .map(java.util.Map.Entry::getValue).findFirst().orElse("");
            if (!text.equals(hoveredOfficer)) {hoveredOfficer=text;tooltipScroll=0;}
            tooltipBounds=text.isEmpty()?null:dev.hoi.client.ui.tooltip.Tooltips.drawSourceScrollable(g,text,mx,my,width,height,tooltipScroll);
            if(tooltipBounds!=null)tooltipScroll=tooltipBounds.scroll();
        }
    }
    static boolean current(DialogView.Tile tile) { return cost(tile).equals(APPLIED); }
    static int costColor(DialogView.Tile tile) { return blocked(tile) ? BLOCKED : 0xFF000000 | (cost(tile).startsWith("§c") ? Tooltips.BAD : Tooltips.GOLD); }
    static String number(DialogView.Tile tile) { return cost(tile).replaceAll("§.", "").replace(" 정치력", ""); }
    static boolean blocked(DialogView.Tile tile) { return tile.overlay().equals("politics/choice/unavailable"); }
    static boolean grayscale(DialogView.Tile tile) { return blocked(tile) || tile.overlay().equals("politics/choice/locked"); }
    static double price(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, UiMenuStyle.Frame row, DialogView.Tile tile, String currency, double center, int gap) {
        double x = UiMenuStyle.number(g, font, row, number(tile), COST_RIGHT, center, costColor(tile)) - gap - UiAssets.imageSize(currency)[0];
        row.art(g, currency, x, center - UiAssets.visibleCenter(currency));
        if (!blocked(tile)) return x;
        row.art(g, UNAVAILABLE, x - UNAVAILABLE_SPACE, center - UiAssets.visibleCenter(UNAVAILABLE));
        return x - UNAVAILABLE_SPACE;
    }
    private int costWidth(DialogView.Tile tile) { return (blocked(tile) ? 10 : 0) + 12 + font.width(number(tile)); }
    private void drawCost(GuiGraphicsExtractor g, DialogView.Tile tile, int x, int y) {
        if (blocked(tile)) { UiAssets.draw(g,UNAVAILABLE,x,y,8,9); x += 10; }
        UiAssets.draw(g,"politics/choice/political_power/frame_0",x,y,10,10);
        dev.hoi.client.ui.UiText.leftSingleLine(g,font,Component.literal(number(tile)),x+12,y,font.width(number(tile)),10,costColor(tile));
    }
    private void superWidgets(GuiGraphicsExtractor g, int mx, int my, float delta) {
        for (var child : children()) if (child instanceof net.minecraft.client.gui.components.Renderable widget) widget.extractRenderState(g, mx, my, delta);
    }
    @Override public Screen backdrop() { return parent; }
    @Override public java.util.List<dev.hoi.client.ui.UiSlideWindow> slideWindows() {
        return frame == null ? java.util.List.of() : java.util.List.of(dev.hoi.client.ui.UiSlideWindow.at(dev.hoi.client.ui.UiSlideSource.POLITICAL_IDEAS, frame, left, top, pane, bottom));
    }
    @Override public boolean covers(double x, double y) { return x >= left && x < left + pane && y >= top && y < bottom; }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean twice) {
        if (parent != null && event.x() < left) {
            dismiss();
            return parent.mouseClicked(event, twice);
        }
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && bar().contains(event.x(), event.y())) {
            dragging = !bar().arrow(event.y());
            scroll = dragging ? bar().offset(event.y()) : bar().step(event.y(), scroll, frame.len(rows().pitch()));
            rebuildWidgets(); return true;
        }
        return super.mouseClicked(event, twice);
    }
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        scroll = bar().offset(event.y()); rebuildWidgets(); return true;
    }
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if (!dragging) return super.mouseReleased(event);
        dragging = false; return true;
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (officerTooltips.keySet().stream().anyMatch(widget->dev.hoi.client.ui.tooltip.Tooltips.contains(widget,x,y))
                && com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT)) {
            tooltipScroll-=(int)(vertical*30);return true;
        }
        if (x < left || x > left + pane) return false;
        scroll -= (int)(vertical * frame.len(37)); rebuildWidgets(); return true;
    }
    @Override public void choose(String choice) {submitPoliticsChoice(choice);}
    @Override public void onClose() {submitPoliticsChoice("");dismiss();}
}
