package dev.hoi.client.screen.agency;

import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.UiGlow;
import dev.hoi.client.ui.UiHoverRegion;
import dev.hoi.client.ui.UiMenuButton;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.country.CountryFlags;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.agency.AgencyView;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class AgencyOperationRow {
    static final int BUTTON_X = 395, BUTTON_Y = 45, BUTTON_WIDTH = 106, BUTTON_HEIGHT = 38;
    static final int COUNTDOWN_X = 370, COUNTDOWN_Y = 5, COUNTDOWN_WIDTH = 26, COUNTDOWN_HEIGHT = 28;
    static final int STRIPE_WIDTH = 31, STRIPE_HEIGHT = 28, STRIPE_LOOP = 20000;
    private static final int TEXT = 0xFFE0E3DD, GOLD = 0xFFFFAA00;
    private static final float WARNING_WIDTH = 23 / 3f, WARNING_MIDDLE = 13, WARNING_GAP = 5;
    private static final String PICTURES = "agency/operations/", BUTTON = PICTURES + "gfx_launch_operation_button_anim/";
    private static final Identifier STRIPES = Identifier.parse("hoi:textures/gui/" + BUTTON + "scroll.png");
    private static final Identifier ALERTS = Identifier.parse("hoi:textures/gui/" + PICTURES + "gfx_alerts_category/atlas.png");
    private final UiMenuStyle.Frame frame;
    private final AgencyView.Item item;
    private final AgencyView.Operation operation;
    private final AgencyView.OperationOffer offer;
    AgencyOperationRow(AgencyView view, AgencyView.Item item, int x, int y, float scale) {
        this.item = item;
        frame = new UiMenuStyle.Frame(x, y, scale);
        operation = view.operations().stream().filter(value -> value.item().equals(item.id())).findFirst().orElse(null);
        offer = view.offers().stream().filter(value -> value.item().equals(item.id())).findFirst().orElse(null);
    }
    static String buttonFrame(String stage) { return BUTTON + "frame_" + (stage.isEmpty() || stage.equals("COLLECTING") ? 0 : 1); }
    static boolean moving(String stage) { return stage.equals("COLLECTING") || stage.equals("RUNNING"); }
    static String caption(String stage) {
        return switch (stage) {
            case "COLLECTING" -> UiCommandLabels.text("OPERATION_VIEW_COLLECTING", "준비 중...");
            case "PREPARED" -> UiCommandLabels.text("PREPARED", "준비됨");
            case "RUNNING" -> UiCommandLabels.text("OPERATION_VIEW_PROGRESS", "작전 중...");
            case "COMPLETED" -> UiCommandLabels.text("OPERATION_VIEW_COMPLETED", "완료");
            default -> UiCommandLabels.text("PREPARE", "준비하기");
        };
    }
    private String stage() { return operation == null ? "" : operation.stage(); }
    boolean completed() { return stage().equals("COMPLETED"); }
    private int left() { return (int)Math.floor(frame.x(BUTTON_X)); }
    private int top() { return (int)Math.floor(frame.y(BUTTON_Y)); }
    private int right() { return (int)Math.ceil(frame.x(BUTTON_X + BUTTON_WIDTH)); }
    private int bottom() { return (int)Math.ceil(frame.y(BUTTON_Y + BUTTON_HEIGHT)); }
    boolean overButton(double x, double y) { return x >= left() && x < right() && y >= top() && y < bottom(); }
    UiMenuButton completeButton(Runnable action) {
        var button = new UiMenuButton(item.button(), left(), top(), right() - left(), bottom() - top(), action).caption("").background("none");
        button.setTooltip(Tooltips.create(Component.literal(item.detail())));
        return button;
    }
    private Component countdown() {
        return Tooltips.officerText(UiCommandLabels.text("ABILITY_DUR_DAYS", "§Y$num|H$일§!").replace("$num|H$", "§H" + operation.expires() + "§!"));
    }
    UiHoverRegion countdownRegion(Font font) {
        if (operation == null || operation.expires() == 0) return null;
        int x = frame.ix(COUNTDOWN_X), y = frame.iy(COUNTDOWN_Y);
        var text = UiCommandLabels.text("PREPARED_OPERATION_REFUND_TOOLTIP", "작전 자금은 $DAYS|R$ 일 후 다시 조달될 것임").replace("$DAYS|R$", "§R" + operation.expires() + "§!");
        var region = new UiHoverRegion(text, x, y, frame.ix(COUNTDOWN_X + COUNTDOWN_WIDTH) + (int)Math.ceil(font.width(countdown()) * UiText.scale(font)) - x, frame.iy(COUNTDOWN_Y + COUNTDOWN_HEIGHT) - y);
        region.setTooltip(Tooltips.createOfficer(text));
        return region;
    }
    void draw(GuiGraphicsExtractor g, Font font, boolean pending) {
        boolean offered = offer == null || offer.enabled(), known = offer != null || operation != null;
        var tokens = operation != null ? operation.tokens() : offer != null ? offer.tokens() : List.<AgencyView.Token>of();
        float scale = UiText.scale(font), middle = frame.y(BUTTON_Y + BUTTON_HEIGHT / 2.0);
        int textX = frame.ix(96) + 5, flagX = frame.ix(519) - 26;
        frame.art(g, "agency/ui/operation_row0", 0, 0, offered);
        var title = Tooltips.officerText(item.title());
        boolean countdown = operation != null && operation.expires() > 0;
        float titleWidth = (countdown ? frame.ix(COUNTDOWN_X) - 3 : flagX - 6) - textX - tokens.stream().filter(token -> !token.required()).count() * 15;
        UiText.marquee(g, font, title, textX, frame.y() + 7, titleWidth, scale, TEXT, true, -1);
        float tokenX = textX + Math.min(titleWidth, Math.round(font.width(title) * scale)) + 6;
        for (var token : tokens) if (!token.required()) { AgencyOperation.token(g, token, tokenX, frame.y() + 5); tokenX += 15; }
        if (countdown) {
            frame.art(g, PICTURES + "gfx_operation_ready_countdown_icon/frame_0", COUNTDOWN_X, COUNTDOWN_Y);
            UiText.marquee(g, font, countdown(), frame.x(COUNTDOWN_X + COUNTDOWN_WIDTH), UiText.middleY(frame.y(COUNTDOWN_Y + COUNTDOWN_HEIGHT / 2.0), scale), flagX - 3 - frame.x(COUNTDOWN_X + COUNTDOWN_WIDTH), scale, TEXT, true, -1);
        }
        String target = operation != null ? operation.country() : item.parameters().isEmpty() ? "" : item.parameters().getFirst().choices().stream().findFirst().map(AgencyView.Choice::value).orElse("");
        if (!target.isEmpty()) CountryFlags.draw(g, "country/" + target.toLowerCase(Locale.ROOT) + "/flag", "small", flagX + 3, Math.round(frame.y()) + 8, 10, 8.5f);
        frame.art(g, AgencyOperation.texture(item.texture()), 10, 1, offered);
        if (completed()) {
            frame.art(g, PICTURES + "gfx_operation_complete_list/frame_" + (operation.risked() ? 1 : 0), 10, 2.2, 408 * .94, 87 * .94);
        }
        if (known) requirements(g, font);
        tokenX = frame.x(215);
        for (var token : tokens) if (token.required()) { AgencyOperation.token(g, token, tokenX, frame.y(50)); tokenX += 17; }
        float textY = UiText.middleY(middle, scale), dateRight = frame.x(BUTTON_X - 5), dateLeft = known ? Math.max(frame.x(230), tokenX) : textX;
        String date = !known ? item.value() : completed() ? operation.completes() : (operation != null ? operation.total() - operation.days() : offer.days()) + "일";
        var shown = Tooltips.officerText(date);
        if (completed() && operation.risked()) {
            var ink = UiNativeFont.ink(font, shown.getVisualOrderText());
            dateLeft += frame.size(WARNING_WIDTH + WARNING_GAP);
            warning(g, Math.max(dateLeft, dateRight - ink.advance() + ink.left()) - frame.size(WARNING_WIDTH + WARNING_GAP), textY + UiNativeFont.MIDDLE);
        }
        UiText.marquee(g, font, shown, dateLeft, textY, dateRight - dateLeft, scale, GOLD, true, known ? 1 : -1);
        frame.art(g, buttonFrame(stage()), BUTTON_X, BUTTON_Y, offered && !(completed() && (pending || !item.enabled())));
        if (moving(stage())) stripes(g);
        UiText.marqueeCell(g, font, Component.literal(completed() ? item.button() : caption(stage())), frame.x(BUTTON_X + 5), frame.y(BUTTON_Y), frame.size(BUTTON_WIDTH - 10), frame.size(BUTTON_HEIGHT),
                UiMenuStyle.BUTTON, true, 0);
    }
    private void requirements(GuiGraphicsExtractor g, Font font) {
        int required = operation != null ? operation.required() : offer.required();
        double network = operation != null ? operation.network() : offer.network();
        boolean staffed = offer == null || item.parameters().size() < 2 || item.parameters().get(1).choices().size() >= required;
        frame.art(g, "agency/ui/required", 98, 50, staffed);
        frame.art(g, "agency/ui/network", 145, 50, offer == null || offer.currentNetwork() >= network);
        int y = Math.round(frame.y()) + 28;
        UiText.text(g, font, Integer.toString(required), Math.round(frame.x()) + 67, y, TEXT);
        UiText.text(g, font, BigDecimal.valueOf(network).stripTrailingZeros().toPlainString() + "%", Math.round(frame.x()) + 91, y, TEXT);
    }
    private void warning(GuiGraphicsExtractor g, float left, float middle) {
        g.pose().pushMatrix();
        g.pose().translate(UiText.pixel(left), UiText.pixel(middle - frame.size(WARNING_MIDDLE)));
        g.pose().scale(frame.scale() / 3);
        g.blit(ALERTS, 0, 0, 32, 75, 2 / 3f, 1, 0, 1);
        g.pose().popMatrix();
    }
    private void stripes(GuiGraphicsExtractor g) {
        float shift = UiGlow.clock() % STRIPE_LOOP / (float)STRIPE_LOOP;
        int width = BUTTON_WIDTH - 10, height = STRIPE_HEIGHT - 2;
        g.pose().pushMatrix();
        g.pose().translate(frame.x(BUTTON_X + 5), frame.y(BUTTON_Y + 6));
        g.pose().scale(frame.scale());
        g.blit(STRIPES, 0, 0, width, height, -shift, width / (float)STRIPE_WIDTH - shift, 1f / STRIPE_HEIGHT, (STRIPE_HEIGHT - 1f) / STRIPE_HEIGHT);
        g.pose().popMatrix();
    }
}
