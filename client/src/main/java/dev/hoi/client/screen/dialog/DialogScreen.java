package dev.hoi.client.screen.dialog;

import dev.hoi.client.ui.UiMenuButton;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.client.screen.decision.DecisionText;
import dev.hoi.client.ui.hud.HudVisibility;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;

public class DialogScreen extends Screen implements HudVisibility.HudWindow {
    static final float EVENT_TITLE_SCALE = 1.5f;
    private DialogView view;
    private final java.util.function.BiConsumer<DialogView, String> send;
    private boolean pending, textAssets;
    boolean stacked;
    Runnable minimize;
    private final Map<UiMenuButton, DialogView.Choice> choiceTooltips = new LinkedHashMap<>();
    private final DecisionText tooltipText = new DecisionText();
    private dev.hoi.client.ui.tooltip.Tooltips.ScrolledTooltip tooltipBounds;
    private String hoveredChoice = "";
    private int tooltipScroll;
    private int left, top, pane, panelHeight, bodyTop, bodyBottom, scroll, total, choicePage;
    private double frameScale;
    private int bodyLeft, bodyWidth, bottomTop, middleHeight, newsShift;
    private int[] eventPicture = new int[4], eventHeading = new int[4];
    private boolean draggingBody;
    private List<String> displayedEventChoices = List.of();
    public DialogScreen(DialogView view) { this(view, DialogCoordinator::choose); }
    public DialogScreen(DialogView view, java.util.function.BiConsumer<DialogView, String> send) { super(Component.literal(dev.hoi.client.ui.tooltip.TooltipText.uncolored(view.title()))); this.view = view; this.send = send; }
    public DialogView view() { return view; }
    private boolean paper() { return view.kind() == DialogView.Kind.EVENT || view.kind() == DialogView.Kind.GLOBAL_EVENT; }
    private String blackOnPaper(String text) { return paper() ? dev.hoi.client.ui.tooltip.TooltipText.uncolored(text) : text; }
    String titleSource() { return blackOnPaper(view.title()); }
    private String bodySource() { return blackOnPaper(view.body()); }
    boolean minimizable() { return !view.choices().isEmpty() && paper(); }
    public dev.hoi.client.ui.tooltip.Tooltips.ScrolledTooltip tooltipBounds() { return tooltipBounds; }
    void resetChoiceTooltips() {
        choiceTooltips.clear(); tooltipBounds = null; tooltipText.clear();
        if (!textAssets && minecraft != null) { tooltipText.load(minecraft.getResourceManager()); textAssets = true; }
    }
    void choiceTooltip(UiMenuButton button, DialogView.Choice choice) {
        button.setTooltip(null);
        button.active = button.active && !pending;
        choiceTooltips.put(button, choice);
    }
    UiMenuButton choiceButton(String label, int x, int y, int width, int height, boolean wide, Runnable press) {
        var button = new UiMenuButton(label, x, y, width, height, press).background(wide ? "events/frame/spacebar" : "events/leader/choice").textShadow(false).bold().sourceColors();
        if (!wide) button.wrapLabel();
        button.textScale(textScale());
        button.sound(wide ? "ui.confirm" : "ui.click");
        return addRenderableWidget(button);
    }
    void pageButton(int x, int y, int width, int height, boolean wide, int page, int pages, boolean enabled, java.util.function.IntConsumer turn) {
        boolean last = page + 1 == pages;
        choiceButton(last ? "처음 선택지" : "다음 선택지", x, y, width, height, wide, () -> { turn.accept(last ? 0 : page + 1); rebuildWidgets(); }).active = enabled;
    }
    static int pageCapacity(int rows, int choices, int most) {
        int alone = Math.clamp(rows, 1, most);
        return choices <= alone ? alone : Math.clamp(rows - 1, 1, most);
    }
    void lockChoices() {
        for (var child : children()) if (child instanceof UiMenuButton button && !button.getMessage().getString().equals("최소화")) button.active = false;
    }
    void minimizeButton(int x, int y, int size) {
        if (!minimizable()) return;
        var button = new UiMenuButton("최소화", x, y, size, size, this::onClose).caption("").background("events/leader/minimize");
        button.setTooltip(dev.hoi.client.ui.tooltip.Tooltips.createOfficer("§G클릭§!하여 최소화합니다. 사건은 §H사건과 결정§! 아래 사건 목록에 배치됩니다."));
        addRenderableWidget(button);
    }
    void renderChoiceTooltip(GuiGraphicsExtractor g, int mx, int my) {
        String id = "", text = "";
        for (var entry : choiceTooltips.entrySet()) {
            var button = entry.getKey();
            if (!dev.hoi.client.ui.tooltip.Tooltips.contains(button, mx, my)) continue;
            var choice = entry.getValue();
            id = choice.id(); text = choice.tooltip();
            float scale = Math.max(dev.hoi.client.ui.UiText.scale(font), textScale() + 1f / font.lineHeight);
            if (text.isEmpty() && font.width(choice.label()) * scale > button.getWidth() - 6
                    && dev.hoi.client.ui.UiMenuButton.labelHeight(font, choice.label(), button.getWidth(), textScale(), true) > button.getHeight()) text = choice.label();
            break;
        }
        if (!id.equals(hoveredChoice)) { hoveredChoice = id; tooltipScroll = 0; }
        tooltipBounds = text.isEmpty() ? null : tooltipText.tooltip(g, font, text, mx, my, width, height, tooltipScroll);
    }
    boolean scrollChoiceTooltip(double x, double y, double vertical) {
        if (tooltipBounds == null || tooltipBounds.maxScroll() == 0) return false;
        boolean over = tooltipBounds.contains(x, y);
        if (!over && choiceTooltips.keySet().stream().noneMatch(b -> dev.hoi.client.ui.tooltip.Tooltips.contains(b, x, y))) return false;
        tooltipScroll = Math.clamp(tooltipScroll - (int)(vertical * (font.lineHeight + 1) * 3), 0, tooltipBounds.maxScroll());
        return true;
    }
    public int panelTop() { return top; }
    public int panelLeft() { return left; }
    public int panelWidth() { return pane; }
    public int panelHeight() { return panelHeight; }
    @Override public Screen backdrop() { return null; }
    @Override public boolean covers(double x, double y) { return x >= panelLeft() && x < panelLeft() + panelWidth() && y >= panelTop() && y < panelTop() + panelHeight(); }
    int bodyViewportHeight() { return bodyBottom - bodyTop; }
    public int scrollOffset() { return scroll; }
    public int bodyContentHeight() { return total; }
    record BodyRow(net.minecraft.util.FormattedCharSequence line, String image, int width, int height) {
        int rowHeight() { return image == null ? 12 : (height + 11) / 12 * 12; }
    }
    private static final java.util.regex.Pattern IMAGE_ROW = java.util.regex.Pattern.compile("(?:§.)*\\h*£(?:GFX_)?([A-Za-z0-9_]+)£?\\h*(?:§.)*");
    private static final int TWO_ROWS_IN_SOURCE_PIXELS = 48;
    List<BodyRow> bodyRows() {
        int wrap = Math.max(1, (int)(bodyWidth / textScale()));
        var rows = new ArrayList<BodyRow>(); var text = new ArrayList<String>();
        for (String line : bodySource().split("\\R", -1)) {
            var match = IMAGE_ROW.matcher(line);
            String image = match.matches() ? "keywords/source/" + match.group(1).toLowerCase(java.util.Locale.ROOT) : null;
            int[] size = image == null ? new int[2] : UiAssets.imageSize(image);
            if (size[1] <= TWO_ROWS_IN_SOURCE_PIXELS) { text.add(line); continue; }
            addBodyText(rows, text, wrap);
            if (!rows.isEmpty()) rows.add(new BodyRow(net.minecraft.util.FormattedCharSequence.EMPTY, null, 0, 0));
            int width = Math.min(bodyWidth, units(size[0]));
            rows.add(new BodyRow(null, image, width, Math.max(1, Math.round(width * (float)size[1] / size[0]))));
        }
        addBodyText(rows, text, wrap);
        return rows;
    }
    private void addBodyText(List<BodyRow> rows, List<String> text, int wrap) {
        var lines = dev.hoi.client.ui.tooltip.Tooltips.split(font, tooltipText.component(String.join("\n", text)).copy().withStyle(net.minecraft.ChatFormatting.BOLD), wrap);
        text.clear();
        if (lines.isEmpty()) return;
        if (!rows.isEmpty() && rows.getLast().image() != null) rows.add(new BodyRow(net.minecraft.util.FormattedCharSequence.EMPTY, null, 0, 0));
        for (var line : lines) rows.add(new BodyRow(line, null, 0, 0));
    }
    public void update(DialogView next) {
        if (!view.token().equals(next.token()) || next.revision() < view.revision()) return;
        if (next.revision() > view.revision()) pending = false;
        view = next; rebuildWidgets();
    }
    private int units(double value) { return (int)Math.round(value * frameScale); }
    int[] eventPictureBounds() { return eventPicture.clone(); }
    int[] eventHeadingBounds() { return eventHeading.clone(); }
    int[] eventBodyBounds() { return new int[]{bodyLeft, bodyTop, bodyWidth, bodyBottom - bodyTop}; }
    double frameScale() { return frameScale; }
    List<String> displayedEventChoices() { return displayedEventChoices; }
    float textScale() { return dev.hoi.client.ui.UiText.scale(font); }
    float eventTitleRatio() { return EVENT_TITLE_SCALE; }
    float eventTitleScale() { return textScale() * eventTitleRatio(); }
    private int eventTitlePitch() { return (int)Math.ceil(font.lineHeight * eventTitleScale()); }
    List<net.minecraft.network.chat.FormattedText> eventTitleRows(int width) {
        var title = tooltipText.component(titleSource()).copy().withStyle(net.minecraft.ChatFormatting.BOLD);
        return font.getSplitter().splitLines(title, Math.max(1, (int)(width / eventTitleScale())), net.minecraft.network.chat.Style.EMPTY);
    }
    private float eventTitleBlock(int lines) { return (Math.max(1, lines) - 1) * eventTitlePitch() + font.lineHeight * eventTitleScale(); }
    int eventTitleLines(int width) { return Math.max(1, eventTitleRows(width).size()); }
    int eventTitleHeight(int width) { return (int)Math.ceil(eventTitleBlock(eventTitleLines(width))); }
    void eventTitle(GuiGraphicsExtractor g, int x, int y, int width, int height, int color, boolean shadow) {
        float scale = eventTitleScale();
        int pitch = eventTitlePitch(), available = Math.max(1, (int)(width / scale));
        var rows = new ArrayList<>(eventTitleRows(width));
        int fit = Math.max(1, 1 + (int)Math.floor((height - font.lineHeight * scale) / pitch));
        if (rows.size() > fit) {
            var rest = new ArrayList<net.minecraft.network.chat.FormattedText>();
            for (var row : rows.subList(fit - 1, rows.size())) { if (!rest.isEmpty()) rest.add(net.minecraft.network.chat.FormattedText.of(" ")); rest.add(row); }
            rows.subList(fit - 1, rows.size()).clear();
            rows.add(net.minecraft.network.chat.FormattedText.composite(rest));
        }
        int top = Math.round(y + (height - eventTitleBlock(rows.size())) / 2);
        for (int i = 0; i < rows.size(); i++) {
            var line = net.minecraft.locale.Language.getInstance().getVisualOrder(rows.get(i));
            if (font.width(line) > available) { dev.hoi.client.ui.UiText.marquee(g, font, line, x, top + i * pitch, width, scale, color, shadow, -1); continue; }
            g.pose().pushMatrix();
            g.pose().translate(Math.round(x + (width - font.width(line) * scale) / 2), top + i * pitch);
            g.pose().scale(scale);
            g.text(font, line, 0, 0, color, shadow);
            g.pose().popMatrix();
        }
    }
    public Component bodyText() { return tooltipText.component(bodySource()).copy().withStyle(net.minecraft.ChatFormatting.BOLD); }
    @Override protected void init() {
        resetChoiceTooltips();
        boolean news = view.kind() == DialogView.Kind.GLOBAL_EVENT;
        boolean wide = view.kind() == DialogView.Kind.SUPER_EVENT;
        int nativeWidth = wide ? 1001 : news ? 713 : 605;
        int nativeHeight = wide ? 639 : news ? 935 : 673;
        double screenScale = Math.min(width / 1280.0, height / 720.0);
        frameScale = Math.min(Math.min(width - 16, Math.max(wide ? 320 : 240, nativeWidth * .5 * screenScale)) / nativeWidth,
                (height - 16.0 - (wide || news ? 0 : 48)) / nativeHeight);
        frameScale = Math.max(.05, frameScale);
        pane = units(nativeWidth);
        int choiceWidth = units(wide ? 300 : 352);
        int choiceHeight = wide ? units(35) : Math.max(units(48), view.choices().stream()
                .mapToInt(c -> UiMenuButton.labelHeight(font, c.label(), choiceWidth, textScale(), true)).max().orElse(0));
        int slotHeight = Math.max(units(news ? 47 : 45), choiceHeight + (choiceHeight > units(48) ? 2 : 0));
        int capacity = wide ? 1 : news ? 3 : pageCapacity((height - 16 - units(123 + 250 + 70) - 24) / Math.max(1, slotHeight), view.choices().size(), 3);
        int pages = Math.max(1, (view.choices().size() + capacity - 1) / capacity);
        choicePage = Math.clamp(choicePage, 0, pages - 1);
        int shown = Math.min(capacity, Math.max(0, view.choices().size() - choicePage * capacity));
        displayedEventChoices = view.choices().stream().skip((long)choicePage * capacity).limit(shown).map(DialogView.Choice::id).toList();
        int rows = shown + (pages > 1 ? 1 : 0), optionsHeight = rows * slotHeight;
        int[] original = UiAssets.eventImageSize(view.image());
        double imageScale = original[0] > 0 && original[1] > 0 ? Math.min(1,
                Math.min((wide ? 1001.0 : news ? 400.0 : 526.0) / original[0], (wide ? 609.0 : news ? 150.0 : 300.0) / original[1])) : 0;
        int imageWidth = units(original[0] * imageScale), imageHeight = units(original[1] * imageScale);
        bodyWidth = units(wide ? 500 : news ? 560 : 526);
        total = bodyRows().stream().mapToInt(BodyRow::rowHeight).sum();
        int headingWidth = units(wide ? 490 : news ? 460 : 455), titleHeight = eventTitleHeight(headingWidth), oneLine = (int)Math.ceil(eventTitleBlock(1));
        int headingTop = units(wide ? 9 : news ? 106 : 70), headingHeight = Math.max(units(wide ? 55 : 32), titleHeight);
        if (wide && titleHeight > oneLine) { headingTop = units(5); headingHeight = units(60); }
        newsShift = news ? headingHeight - Math.max(units(32), oneLine) : 0;
        int optionTop;
        int imageTop;
        if (wide) {
            panelHeight = units(639);
            optionTop = units(585) - (rows - 1) * slotHeight;
            int quoteHeight = Math.max(12, total);
            bodyTop = Math.min(units(435), Math.min(units(570), optionTop) - quoteHeight);
            bodyBottom = bodyTop + quoteHeight;
            imageTop = units(30);
        } else if (news) {
            panelHeight = units(935);
            bodyTop = units(325) + newsShift;
            bodyBottom = bodyTop + Math.max(12, Math.min(total, Math.min(units(475), units(800) - optionsHeight - units(18) - bodyTop)) / 12 * 12);
            optionTop = bodyBottom + units(18);
            imageTop = units(164) + newsShift;
        } else {
            imageTop = Math.max(units(130), optionsHeight - units(15) + units(12));
            int bottomHeight = Math.max(units(450), imageTop + Math.max(imageHeight, units(250)) + units(70));
            bodyTop = headingTop + headingHeight + 12;
            int bodyHeight = Math.max(12, Math.min((Math.max(units(70), total) + 11) / 12 * 12,
                    (height - 16 - bodyTop - units(43) - bottomHeight) / 12 * 12));
            bodyBottom = bodyTop + bodyHeight;
            bottomTop = bodyBottom + units(43);
            middleHeight = bottomTop - units(123);
            optionTop = bottomTop - units(15);
            imageTop += bottomTop;
            panelHeight = bottomTop + bottomHeight;
        }
        int[] superOffset = wide ? UiAssets.eventSuperOffset(view.image()) : new int[2];
        left = Math.clamp(width / 2 + units(wide ? superOffset[0] : news ? -385 : -360), 8, Math.max(8, width - pane - 8));
        top = Math.clamp(wide ? height / 2 + units(superOffset[1]) : (height - panelHeight) / 2, 8, Math.max(8, height - panelHeight - 8));
        bodyLeft = left + units(wide ? 250 : news ? 75 : 40);
        bodyTop += top;
        bodyBottom += top;
        bottomTop += top;
        eventHeading = new int[]{left + units(wide ? 260 : news ? 120 : 70), top + headingTop, headingWidth, headingHeight};
        eventPicture = new int[]{left + units(wide ? 0 : news ? 150 : 49), top + imageTop, imageWidth, imageHeight};
        scroll = Math.clamp(scroll, 0, Math.max(0, total - bodyViewportHeight()));
        minimizeButton(left + units(news ? 45 : 35), top + units(news ? 20 : 45), units(33));
        int choiceLeft = left + units(wide ? 350 : news ? 180 : 115);
        for (int i = 0; i < shown; i++) {
            var choice = view.choices().get(choicePage * capacity + i);
            int widen = wide ? Math.max(0, (UiMenuButton.labelWidth(font, choice.label(), textScale(), true) + 2 * units(15) + 7 - choiceWidth) / 2) : 0;
            var button = choiceButton(choice.label(), choiceLeft - widen, top + optionTop + i * slotHeight, choiceWidth + 2 * widen, choiceHeight, wide, () -> choose(choice.id()));
            if (wide) button.setTooltip(null);
            else choiceTooltip(button, choice);
        }
        if (pages > 1) pageButton(choiceLeft, top + optionTop + shown * slotHeight, choiceWidth, choiceHeight, wide, choicePage, pages, !pending, next -> choicePage = next);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        HudVisibility.behind(g, this, mx, my, delta);
        boolean wide = view.kind() == DialogView.Kind.SUPER_EVENT;
        boolean news = view.kind() == DialogView.Kind.GLOBAL_EVENT;
        if (wide) {
            UiAssets.draw(g, view.image(), eventPicture[0], eventPicture[1], eventPicture[2], eventPicture[3]);
            superFrame(g);
        } else if (news) {
            UiAssets.draw(g, "events/frame/news", left, top, pane, panelHeight);
            UiAssets.draw(g, view.image(), eventPicture[0], eventPicture[1], eventPicture[2], eventPicture[3]);
            UiAssets.draw(g, "events/frame/news_overlay", left + units(143), top + units(160) + newsShift, units(415), units(155));
        } else {
            UiAssets.draw(g, "events/leader/top", left, top, pane, units(123));
            tileEventMiddle(g);
            UiAssets.nineSlice(g, "events/frame/national_bottom", left, bottomTop, pane, panelHeight - bottomTop + top, 16, frameScale);
            UiAssets.draw(g, view.image(), eventPicture[0], eventPicture[1], eventPicture[2], eventPicture[3]);
        }
        eventTitle(g, eventHeading[0], eventHeading[1], eventHeading[2], eventHeading[3], wide ? UiMenuStyle.TEXT : 0xff000000, false);
        g.enableScissor(bodyLeft, bodyTop, bodyLeft + bodyWidth, bodyBottom);
        int y = bodyTop - scroll;
        for (var row : bodyRows()) {
            if (row.image() != null) UiAssets.draw(g, row.image(), bodyLeft + (bodyWidth - row.width()) / 2, y, row.width(), row.height());
            else dev.hoi.client.ui.UiText.text(g, font, row.line(), wide ? bodyLeft + (bodyWidth - (int)(font.width(row.line()) * textScale())) / 2 : bodyLeft,
                    y, wide ? UiMenuStyle.TEXT : 0xff000000, false);
            y += row.rowHeight();
        }
        g.disableScissor();
        bodyBar().drawText(g, scroll);
        for (var child : children()) if (child instanceof UiMenuButton button) button.extractRenderState(g, mx, my, delta);
        if (!wide) renderChoiceTooltip(g, mx, my);
    }
    private void superFrame(GuiGraphicsExtractor g) {
        int raise = top + units(435) - bodyTop;
        if (raise <= 0) { UiAssets.draw(g, "events/frame/super", left, top, pane, panelHeight); return; }
        int from = units(136), to = units(866), shade = units(110), box = units(398), edge = units(440), fade = units(530);
        superFramePart(g, 0, from, 0, panelHeight, 0, panelHeight);
        superFramePart(g, to, pane, 0, panelHeight, 0, panelHeight);
        superFramePart(g, from, to, 0, shade, 0, shade);
        superFramePart(g, from, to, shade, box - raise, shade, box);
        superFramePart(g, from, to, box - raise, edge - raise, box, edge);
        superFramePart(g, from, to, edge - raise, fade, edge, fade);
        superFramePart(g, from, to, fade, panelHeight, fade, panelHeight);
    }
    private void superFramePart(GuiGraphicsExtractor g, int x, int right, int y, int bottom, int sourceTop, int sourceBottom) {
        g.blit(net.minecraft.resources.Identifier.parse("hoi:textures/gui/events/frame/super.png"), left + x, top + y, left + right, top + bottom,
                (float)x / pane, (float)right / pane, (float)sourceTop / panelHeight, (float)sourceBottom / panelHeight);
    }
    private void tileEventMiddle(GuiGraphicsExtractor g) {
        var id = net.minecraft.resources.Identifier.parse("hoi:textures/gui/events/leader/middle.png");
        int middleTop = top + units(123);
        int edge = Math.min(middleHeight / 2, units(16));
        g.blit(id, left, middleTop, left + pane, middleTop + edge, 0, 1, 0, .2f);
        int tile = Math.max(1, units(48));
        for (int offset = edge; offset < middleHeight - edge; offset += tile) {
            int part = Math.min(tile, middleHeight - edge - offset);
            g.blit(id, left, middleTop + offset, left + pane, middleTop + offset + part, 0, 1, .2f, .2f + .6f * part / tile);
        }
        g.blit(id, left, middleTop + middleHeight - edge, left + pane, middleTop + middleHeight, 0, 1, .8f, 1);
    }
    UiScrollBar bodyBar() { return new UiScrollBar(bodyLeft + bodyWidth, bodyTop, bodyBottom, bodyViewportHeight(), total); }
    void scrollTo(int value) { scroll = Math.round(value / 12f) * 12; }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean twice) {
        var bar = bodyBar();
        if (event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || !bar.contains(event.x(), event.y())) return super.mouseClicked(event, twice);
        draggingBody = !bar.arrow(event.y());
        scrollTo(draggingBody ? bar.offset(event.y()) : bar.step(event.y(), scrollOffset(), 12));
        return true;
    }
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        if (!draggingBody) return super.mouseDragged(event, dx, dy);
        scrollTo(bodyBar().offset(event.y()));
        return true;
    }
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        boolean dragged = draggingBody; draggingBody = false;
        return dragged || super.mouseReleased(event);
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (scrollChoiceTooltip(x, y, vertical)) return true;
        if (x < bodyLeft || x > bodyLeft + bodyWidth || y < bodyTop || y > bodyBottom) return false;
        scroll = Math.clamp(scroll - (int)Math.ceil(Math.abs(vertical) * 3) * (int)Math.signum(vertical) * 12, 0, Math.max(0, total - bodyViewportHeight()));
        return true;
    }
    protected void choose(String choice) {
        if (minimizable()) {
            if (pending || view.choices().stream().noneMatch(c -> c.id().equals(choice))) return;
            pending = true;
            lockChoices();
        }
        send.accept(view, choice);
    }
    @Override public void onClose() {
        if (minimizable()) { if (minimize != null) minimize.run(); else minecraft.gui.setScreen(null); return; }
        choose(""); if (stacked) DialogCoordinator.close(view.token()); else minecraft.gui.setScreen(null);
    }
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (total > bodyViewportHeight()) {
            int maximum = total - bodyViewportHeight();
            int next = switch (event.key()) {
                case com.mojang.blaze3d.platform.InputConstants.KEY_PAGEUP -> scroll - bodyViewportHeight();
                case com.mojang.blaze3d.platform.InputConstants.KEY_PAGEDOWN -> scroll + bodyViewportHeight();
                case com.mojang.blaze3d.platform.InputConstants.KEY_HOME -> 0;
                case com.mojang.blaze3d.platform.InputConstants.KEY_END -> maximum;
                default -> -1;
            };
            if (next != -1) { scroll = Math.clamp(next, 0, maximum); return true; }
        }
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) {
            if (view.choices().size() == 1) { choose(view.choices().getFirst().id()); return true; }
            if (view.choices().isEmpty()) { onClose(); return true; }
            if (getFocused() instanceof net.minecraft.client.gui.components.Button button && button.active)
                button.onPress(event);
            else onClose();
            return true;
        }
        return super.keyPressed(event);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean isInGameUi() { return true; }
}
