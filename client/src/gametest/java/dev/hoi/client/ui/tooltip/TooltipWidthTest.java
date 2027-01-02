package dev.hoi.client.ui.tooltip;

import dev.hoi.client.screen.decision.DecisionText;
import dev.hoi.client.ui.UiMenuButton;
import dev.hoi.client.ui.politics.PoliticsTooltip;
import dev.hoi.protocol.menu.MenuView;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class TooltipWidthTest extends Screen {
    private static final String LONG = "§e원수 남영신§r\n\n£offence_modifier_texticon  공격: §a+7.50%§r\n\n동아대학교 교육학과를 졸업한 남영신은 제3보병사단장과 육군특수전사령관을 거친 야전 및 특수전 전문가입니다. 비육사 출신으로는 처음 육군특수전사령관에 올랐으며, 국군기무사령부 해편 뒤 출범한 군사안보지원사령부의 초대 사령관을 맡아 조직 재편을 이끌었습니다. ".repeat(2);
    private final String mode;
    private final DecisionText decision = new DecisionText();
    private Tooltips.ScrolledTooltip bounds;
    private TooltipWidthTest(String mode) { super(Component.literal("Synthetic tooltip width regression")); this.mode = mode; }
    @Override protected void init() {
        if (mode.startsWith("widget")) {
            var button = new UiMenuButton("연구", width - 180, height - 80, 160, 60, () -> {}).background("none");
            button.setTooltip(Tooltips.createExact(mode.equals("widget-short") ? "§e연구§r" : LONG));
            addRenderableWidget(button);
        }
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0xFF24212A);
        switch (mode) {
            case "scroll" -> bounds = Tooltips.drawSourceScrollable(g, LONG.repeat(12), mx, my, width, height, 30);
            case "decision" -> bounds = decision.tooltip(g, LONG.replace("§e", "§Y").replace("§a", "§G").replace("§r", "§!"), mx, my, width, height, 0);
            case "politics" -> PoliticsTooltip.drawCountryDetail(g, new MenuView.Entry("", "", LONG, -1, ""), "KOR", mx, my, width, height, 0);
            case "image" -> PoliticsTooltip.drawTextDetail(g, "[image:country/kor/flag]\n\n" + LONG.substring(0, LONG.length() / 2), mx, my, width, height, 0);
            default -> super.extractRenderState(g, mx, my, delta);
        }
    }
    private static void balancedTail(net.minecraft.client.gui.Font font) {
        var text = Component.literal("공수 작전 준비 완료까지 앞으로 남은 날짜를 표시합니다 요");boolean changed = false;
        for (int step = 60; step <= 200; step += 3) {
            int width = step;var plain = font.split(text, width);var balanced = Tooltips.balanced(font, text, width);
            if (balanced.size() != plain.size() || balanced.stream().anyMatch(line -> font.width(line) > width)) throw new AssertionError("Balanced wrapping keeps the line count and width: " + width);
            if (font.width(balanced.getLast()) < font.width(plain.getLast())) throw new AssertionError("Balanced wrapping never shortens the last line: " + width);
            changed |= font.width(balanced.getLast()) > font.width(plain.getLast());
        }
        if (!changed) throw new AssertionError("A short last line must take words from the line above");
    }
    public static java.awt.image.BufferedImage image(java.nio.file.Path capture) {
        try { return javax.imageio.ImageIO.read(capture.toFile()); } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
    }
    public static int[] padding(java.awt.image.BufferedImage image, String mode, int unit) {
        int[] leftRing = new int[image.getWidth()], rightRing = new int[image.getWidth()], ringRows = new int[image.getHeight()];
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            int color = image.getRGB(x, y) & 0xFFFFFF, red = color >> 16, green = color >> 8 & 255, blue = color & 255;
            if (color == 0x7F4D9F) leftRing[x]++;
            if (color == 0xDE47A3) rightRing[x]++;
            if (red >= 0x7F && red <= 0xDE && green >= 71 && green <= 77 && blue >= 159 && blue <= 163) ringRows[y]++;
        }
        int left = 0, right = image.getWidth() - 1, top = 0, bottom = image.getHeight() - 1;
        while (left < image.getWidth() && leftRing[left] < 8) left++;
        while (right >= 0 && rightRing[right] < 8) right--;
        while (top < image.getHeight() && ringRows[top] < 16) top++;
        while (bottom >= 0 && ringRows[bottom] < 16) bottom--;
        if (left >= right || top >= bottom) throw new AssertionError("Original tooltip tile ring missing from the framebuffer: " + mode);
        int inkLeft = right, inkRight = left, inkTop = bottom, inkBottom = top;
        for (int y = top + unit; y <= bottom - unit; y++) for (int x = left + unit; x <= right - unit; x++) {
            int color = image.getRGB(x, y);
            if (Math.max(color >> 16 & 255, Math.max(color >> 8 & 255, color & 255)) < 0x80) continue;
            inkLeft = Math.min(inkLeft, x); inkRight = Math.max(inkRight, x); inkTop = Math.min(inkTop, y); inkBottom = Math.max(inkBottom, y);
        }
        int border = unit * Tooltips.PADDING, glyph = unit + 1;
        int[] gaps = {inkLeft - (left - 2 * unit), inkTop - (top - 2 * unit), right + 2 * unit - inkRight, bottom + 2 * unit - inkBottom};
        boolean scroll = mode.equals("scroll");
        if (gaps[0] < border || gaps[0] > border + glyph || gaps[1] < border || gaps[3] < border || !scroll && (gaps[2] < border || gaps[1] > border + glyph || gaps[3] > border + glyph))
            throw new AssertionError("Tooltip must keep the original " + border + " px border on all four sides: " + mode + " " + java.util.Arrays.toString(gaps));
        return new int[]{right - left + 1, bottom - top + 1};
    }
    public static void run(ClientGameTestContext context) {
        var scale = context.computeOnClient(client -> client.options.guiScale().get());
        try {
            context.runOnClient(client -> client.options.guiScale().set(2));
            for (int width : new int[]{2560, 1280}) {
                context.getInput().resizeWindow(width, width * 9 / 16);
                for (String mode : List.of("widget-long", "widget-short", "scroll", "decision", "politics", "image")) {
                    context.setScreen(() -> new TooltipWidthTest(mode));
                    context.getInput().setCursorPos(width - 80, width * 9 / 16 - 80); context.waitTicks(15);
                    context.runOnClient(client -> {
                        var screen = (TooltipWidthTest)client.gui.screen();
                        if (screen.bounds != null) {
                            var b = screen.bounds;
                            if (b.width() + 2 * Tooltips.PADDING > Tooltips.MAX_WIDTH || b.x() < Tooltips.MARGIN || b.y() < Tooltips.MARGIN || b.x() + b.width() + Tooltips.MARGIN > screen.width || b.y() + b.height() + Tooltips.MARGIN > screen.height)
                                throw new AssertionError("Tooltip exceeds source width or viewport: " + mode + " " + b);
                            if (mode.equals("scroll") && (b.maxScroll() <= 0 || b.scroll() != Math.min(30, b.maxScroll()))) throw new AssertionError("Width wrapping lost scrolling: " + b);
                        }
                        var nativeLines = Tooltip.splitTooltip(client, Tooltips.officerText(LONG));
                        if (nativeLines.stream().anyMatch(line -> dev.hoi.client.ui.UiNativeFont.TOOLTIP.font().width(line) + 2 * Tooltips.PADDING > Tooltips.MAX_WIDTH)) throw new AssertionError("Native widget tooltip bypasses common width");
                        if (Tooltips.tooltipLines("타이중 - 3개 공수사단 - 9 군 - 수송기 50기", screen.width).size() != 1) throw new AssertionError("A one-line label must not leave its tail on a second line");
                        balancedTail(dev.hoi.client.ui.UiNativeFont.TOOLTIP.font());
                        if (Tooltips.tooltipLines("§e연구§r", screen.width).stream().mapToInt(dev.hoi.client.ui.UiNativeFont.TOOLTIP.font()::width).max().orElseThrow() != dev.hoi.client.ui.UiNativeFont.TOOLTIP.font().width("연구"))
                            throw new AssertionError("Short tooltip lost content fitting");
                    });
                    padding(image(context.takeScreenshot("hoi-tooltip-width-" + mode + "-synthetic-" + width + "-gui2")), mode, 2);
                }
            }
        } finally { context.setScreen(() -> null); context.runOnClient(client -> client.options.guiScale().set(scale)); }
    }
}
