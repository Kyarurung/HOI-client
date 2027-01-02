package dev.hoi.client.screen.dialog;

import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiImageButton;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.dialog.DialogView;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class DialogCompletion extends DialogScreen {
    private static final int WIDTH = 500, HEIGHT = 260, TITLE = 44;
    private final java.util.function.BiConsumer<DialogView, String> send;
    private net.minecraft.client.gui.screens.Screen backdrop;
    private UiMenuStyle.Frame frame = new UiMenuStyle.Frame(0, 0, .5f);
    @Override public net.minecraft.client.gui.screens.Screen backdrop() { return backdrop; }
    void dismiss() {
        if (stacked) { DialogCoordinator.close(view().token()); return; }
        var parent = backdrop; backdrop = null;
        minecraft.gui.setScreen(parent);
    }
    @Override public void tick() { if (backdrop != null) backdrop.tick(); }
    @Override public void removed() {
        super.removed();
        if (backdrop != null && !DialogCoordinator.suspending()) { backdrop.removed(); backdrop = null; }
    }
    public DialogCompletion(DialogView view, java.util.function.BiConsumer<DialogView, String> send) {
        super(view); this.send = send;
    }
    @Override public int panelTop() { return frame.iy(0); }
    @Override public int panelHeight() { return frame.len(HEIGHT); }
    @Override public int panelLeft() { return frame.ix(0); }
    @Override public int panelWidth() { return frame.len(WIDTH); }
    @Override protected void init() {
        frame = new UiMenuStyle.Frame(Math.clamp(Math.round(width / 2f - 112.5f), 0, Math.max(0, width - WIDTH / 2)), Math.clamp(height / 2 - 80, 0, Math.max(0, height - HEIGHT / 2)), .5f);
        button("세부 사항", 40, "details", view().choices().stream().anyMatch(c -> c.id().equals("details")));
        button("확인", 340, "ack", true);
    }
    private void button(String label, int x, String choice, boolean offered) {
        var button = addRenderableWidget(new UiImageButton(label, label, "completion/button", frame.x(x), frame.y(203), () -> respond(choice)).offered(offered));
        button.sound("");
        button.active = offered;
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        HudVisibility.behind(g, this, mx, my, delta);
        var view = view();
        boolean research = view.presentation().equals("research_complete"), agency = view.presentation().equals("agency_upgrade_complete"), focus = !research && !agency;
        frame.tile(g, "commander/commands/tiled_bg/frame_0", 0, 0, WIDTH, HEIGHT, 64, UiMenuStyle.TILE);
        if (agency) frame.art(g, "completion/research", 13, 75);
        else if (focus) frame.art(g, "completion/focus", 15, 72);
        frame.art(g, "completion/header", 1, 8);
        UiText.marqueeCell(g, UiNativeFont.HOI_24HEADER.font(), Tooltips.officerText(research ? "연구 완료!" : agency ? "첩보기관 개선 완료!" : "국가중점 완료", true), frame.x(focus ? 98 : 72), frame.y(TITLE) - font.lineHeight / 2f, frame.size(focus ? 300 : 350), font.lineHeight, UiMenuStyle.TEXT, true, 0);
        symbol(g, research && UiAssets.imageSize(view.image())[0] == 0 ? "menu/research" : view.image(), 250);
        if (research) view.tiles().stream().filter(tile -> tile.section().equals("design_team") && !tile.icon().isEmpty()).findFirst().ifPresent(team -> symbol(g, team.icon(), 400));
        g.nextStratum();
        UiText.marquee(g, font, Tooltips.officerText(view.title()).getVisualOrderText(), frame.x(70), frame.y(focus ? 172 : 177) - font.lineHeight / 2f, frame.size(360), 1, 0xFFFFBD00, false, 0);
        frame.art(g, "completion/bottom", 3, 189);
        for (var child : children()) if (child instanceof net.minecraft.client.gui.components.Renderable widget)
            widget.extractRenderState(g, mx, my, delta);
    }
    private void symbol(GuiGraphicsExtractor g, String image, int center) {
        int[] size = UiAssets.imageSize(image);
        frame.art(g, image, center - size[0] / 2.0, 130 - size[1] / 2.0);
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) { return covers(x, y); }
    private void respond(String choice) {
        dev.hoi.client.audio.AudioUiSounds.play(choice.equals("ack") ? "ui.confirm" : "ui.click");
        send.accept(view(), choice);
    }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean twice) {
        return event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || super.mouseClicked(event, twice);
    }
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        return event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || super.mouseReleased(event);
    }
    @Override public void onClose() { send.accept(view(), ""); dismiss(); }
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) {
            respond("ack"); return true;
        }
        return super.keyPressed(event);
    }
}
