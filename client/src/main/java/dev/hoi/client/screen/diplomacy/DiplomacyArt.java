package dev.hoi.client.screen.diplomacy;

import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.politics.PoliticsLayout;
import dev.hoi.client.ui.tooltip.TooltipKeywordIcons;
import dev.hoi.client.ui.tooltip.TooltipText;
import dev.hoi.client.ui.tooltip.TooltipWrap;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.country.CountryView;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;

public final class DiplomacyArt {
    record Row(FormattedCharSequence text, String image, int imageX, FormattedCharSequence caption) {}
    static final int PORTRAIT_WIDTH = 86, PORTRAIT_HEIGHT = 129;
    private static final Pattern PORTRAIT = Pattern.compile("£GFX_(?:PRK_(?:cabinet_premier_(?:kim_jae_ryong|kim_tok_hun|pak_tae_song)|eternal_leader_(?:kim_il_sung|kim_jong_il))|KOR_hog_(?:kim_moon_soo|im_jong_seok|kim_bu_gyeom|ha_tae_kyung|nam_yeong_shin|vacant))");
    private CountryView.Art hovered;
    private long enteredAt;
    private int scroll;
    static float[] bounds(CountryView.Art art, int pane, int top) {
        var size = UiAssets.imageSize(art.icon());
        return new float[]{(art.x() - 5) * pane / 550f, DiplomacyHeader.politicsTop(top) + (art.y() - 111) * pane / 550f, size[0] * pane / 1100f, size[1] * pane / 1100f};
    }
    public static float[] politics(CountryView.Art art, PoliticsLayout layout) {
        var size = UiAssets.imageSize(art.icon());
        float scale = (float)layout.scale() / 2;
        return new float[]{layout.x(art.x() + 1), layout.y(art.y() + 1), size[0] * scale, size[1] * scale};
    }
    static CountryView.Art at(CountryView view, int pane, int top, double mouseX, double mouseY) {
        return at(view.art(), art -> bounds(art, pane, top), mouseX, mouseY);
    }
    public static CountryView.Art at(List<CountryView.Art> shown, Function<CountryView.Art, float[]> bounds, double mouseX, double mouseY) {
        for (var art : shown) {
            var box = bounds.apply(art);
            if (mouseX >= box[0] && mouseX < box[0] + box[2] && mouseY >= box[1] && mouseY < box[1] + box[3]) return art;
        }
        return null;
    }
    void draw(GuiGraphicsExtractor g, CountryView view, int pane, int top) {
        draw(g, view.art(), art -> bounds(art, pane, top));
    }
    public void draw(GuiGraphicsExtractor g, List<CountryView.Art> shown, Function<CountryView.Art, float[]> bounds) {
        for (var art : shown) {
            var box = bounds.apply(art);
            var size = UiAssets.imageSize(art.icon());
            if (size[0] <= 0) continue;
            g.pose().pushMatrix();
            g.pose().translate(box[0], box[1]);
            g.pose().scale(box[2] / size[0]);
            UiAssets.draw(g, art.icon(), 0, 0, size[0], size[1]);
            g.pose().popMatrix();
        }
    }
    public void leave() {
        hovered = null;
        scroll = 0;
    }
    boolean scroll(CountryView view, int pane, int top, double x, double y, double amount) {
        return scroll(view.art(), art -> bounds(art, pane, top), x, y, amount);
    }
    public boolean scroll(List<CountryView.Art> shown, Function<CountryView.Art, float[]> bounds, double x, double y, double amount) {
        if (at(shown, bounds, x, y) == null) return false;
        scroll = Math.max(0, scroll - (int)(amount * 30));
        return true;
    }
    static String text(CountryView.Art art, boolean delayed) {
        String text = art.title() + (delayed ? "\n\n" + art.tooltip() : "");
        return text.replace("§A", "§#CD3737").replace("§L", "§#A2B9CF").replace("§H", "§e").replace("§!", "§r");
    }
    static List<Row> rows(Font font, String text, int width) {
        var rows = new ArrayList<Row>();
        for (String line : TooltipText.colorLines(text)) {
            String plain = line.replaceAll("§(?:#[0-9a-fA-F]{6}|.)", "");
            int portrait = rows.size() - 1;
            while (portrait >= 0 && blank(rows.get(portrait))) portrait--;
            if (PORTRAIT.matcher(plain.strip()).matches()) {
                rows.add(new Row(FormattedCharSequence.EMPTY, "diplomacy/tfrkp/" + plain.strip().substring(1).toLowerCase(java.util.Locale.ROOT), font.width(plain.substring(0, plain.indexOf('£'))), null));
            } else if (TooltipText.blank(line)) rows.add(new Row(FormattedCharSequence.EMPTY, "", 0, null));
            else if (portrait >= 0 && !rows.get(portrait).image().isEmpty() && rows.get(portrait).caption() == null && plain.startsWith(" ")) {
                var image = rows.get(portrait);
                rows.subList(portrait, rows.size()).clear();
                rows.add(new Row(FormattedCharSequence.EMPTY, image.image(), image.imageX(), styled(line.replaceFirst("^((?:§(?:#[0-9a-fA-F]{6}|.))*)\\s+", "$1")).getVisualOrderText()));
            } else for (var wrapped : TooltipWrap.split(font, styled(line), width)) rows.add(new Row(wrapped, "", 0, null));
        }
        return Tooltips.collapseBlankLines(rows, DiplomacyArt::blank);
    }
    static int width(Font font, List<Row> rows) {
        return Math.max(1, rows.stream().mapToInt(row -> row.image().isEmpty() ? font.width(row.text()) : row.imageX() + UiAssets.imageSize(row.image())[0] / 2).max().orElse(1));
    }
    static int height(List<Row> rows) {
        return (int)Math.ceil(rows.stream().mapToDouble(DiplomacyArt::height).sum());
    }
    static float height(Row row) {
        return row.image().isEmpty() ? UiNativeFont.TOOLTIP.line() : UiAssets.imageSize(row.image())[1] / 2;
    }
    static float captionY() {
        return UiText.middleY(PORTRAIT_HEIGHT * 235f / 258, 1);
    }
    private static boolean blank(Row row) {
        return row.image().isEmpty() && Tooltips.blank(row.text());
    }
    private static Component styled(String line) {
        return TooltipKeywordIcons.decorateLines(Tooltips.styled(Component.literal(line.replaceAll("(£[A-Za-z0-9_]+) ", "$1£")), false), false);
    }
    void tooltip(GuiGraphicsExtractor g, CountryView view, int pane, int top, int mx, int my) {
        tooltip(g, view.art(), art -> bounds(art, pane, top), mx, my);
    }
    public void tooltip(GuiGraphicsExtractor g, List<CountryView.Art> shown, Function<CountryView.Art, float[]> bounds, int mx, int my) {
        if(dev.hoi.client.ui.tooltip.TooltipLayer.defer(g,()->tooltip(g,shown,bounds,mx,my)))return;
        var art = at(shown, bounds, mx, my);
        if (!Objects.equals(hovered, art)) {
            hovered = art;
            enteredAt = Util.getMillis();
            scroll = 0;
        }
        if (art == null || Util.getMillis() - enteredAt < 50) return;
        var font = UiNativeFont.TOOLTIP.font();
        var rows = rows(font, Tooltips.sentences(text(art, Util.getMillis() - enteredAt >= 1000)), Tooltips.width(g.guiWidth()));
        int width = width(font, rows), total = height(rows), height = Math.min(total, g.guiHeight() - 20);
        scroll = Math.clamp(scroll, 0, total - height);
        var position = Tooltips.position(g.guiWidth(), g.guiHeight(), mx, my, width, height);
        int x = position.x(), y = position.y();
        float rowY = y - scroll;
        g.nextStratum();
        Tooltips.frame(g, x, y, width, height);
        g.enableScissor(x, y, x + width, y + height);
        for (var row : rows) {
            if (row.image().isEmpty()) UiText.text(g, font, row.text(), x, UiNativeFont.TOOLTIP.cursor(rowY), 0xFFE0E0E0, false);
            else {
                var size = UiAssets.imageSize(row.image());
                UiAssets.drawExact(g, row.image(), x + row.imageX(), rowY, size[0] / 2, size[1] / 2);
                if (row.caption() != null) UiText.text(g, font, row.caption(), x + row.imageX() + (PORTRAIT_WIDTH - font.width(row.caption())) / 2, rowY + captionY(), 0xFFFFFFFF, false);
            }
            rowY += height(row);
        }
        g.disableScissor();
    }
}
