package dev.hoi.client.ui.politics;

import dev.hoi.protocol.menu.MenuView;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.tooltip.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;

public final class PoliticsTooltip {
    private PoliticsTooltip() {}
    private record PoliticsTooltipRow(net.minecraft.util.FormattedCharSequence text, String image, float height, boolean caption) {
        PoliticsTooltipRow(net.minecraft.util.FormattedCharSequence text,String image,float height) {this(text,image,height,false);}
    }
    public static int draw(GuiGraphicsExtractor g, MenuView.Entry entry,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        return draw(g, entry, "", "", mouseX, mouseY, viewportWidth, viewportHeight, scroll);
    }
    public static int drawEntry(GuiGraphicsExtractor g, MenuView.Entry entry, boolean spirit,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        if (entry.detail().contains("[image:")) return draw(g, entry, mouseX, mouseY, viewportWidth, viewportHeight, scroll);
        var font = UiNativeFont.VCR02_14.font();
        int width = Tooltips.width(viewportWidth);
        var lines = new ArrayList<net.minecraft.util.FormattedCharSequence>(font.split(Component.literal(entry.value().isBlank() ? entry.name() : entry.value()).withColor(Tooltips.GOLD), width));
        String detail = TooltipDelay.visible(entry.detail());
        if (!detail.isBlank()) lines.addAll(spirit ? Tooltips.tooltipLines(detail, viewportWidth) : Tooltips.lines(font, detail, width + 24));
        var shown = Tooltips.collapseBlankLines(lines);
        int count = Math.max(1, (int) ((viewportHeight - 48) / UiNativeFont.line(font))), first = Math.clamp(scroll, 0, Math.max(0, shown.size() - count));
        g.setTooltipForNextFrame(font, shown.subList(first, Math.min(shown.size(), first + count)), mouseX, mouseY);
        return first;
    }
    public static int drawLeader(GuiGraphicsExtractor g, MenuView.Entry entry, String country, String countryName,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        return draw(g, entry, "country/" + country.toLowerCase(java.util.Locale.ROOT) + "/flag", countryName,
                mouseX, mouseY, viewportWidth, viewportHeight, scroll);
    }
    public static int drawCountryDetail(GuiGraphicsExtractor g, MenuView.Entry entry, String country,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        return draw(g, entry, "country/" + country.toLowerCase(java.util.Locale.ROOT) + "/flag", "",
                mouseX, mouseY, viewportWidth, viewportHeight, scroll, true, false);
    }
    public static int drawDetail(GuiGraphicsExtractor g, String detail,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        return draw(g, new MenuView.Entry("", "", detail, -1, ""), "", "",
                mouseX, mouseY, viewportWidth, viewportHeight, scroll, true, true);
    }
    public static int drawTextDetail(GuiGraphicsExtractor g, String detail,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        return draw(g, new MenuView.Entry("", "", detail, -1, ""), "", "",
                mouseX, mouseY, viewportWidth, viewportHeight, scroll, true, false);
    }
    private static float imageWidth(String image, int limit) { return Math.min(limit, UiAssets.imageSize(image)[0] / 2f); }
    private static int draw(GuiGraphicsExtractor g, MenuView.Entry entry, String flag, String countryName,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        return draw(g, entry, flag, countryName, mouseX, mouseY, viewportWidth, viewportHeight, scroll, false, true);
    }
    private static int draw(GuiGraphicsExtractor g, MenuView.Entry entry, String flag, String countryName,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll, boolean compact, boolean icons) {
        entry = new MenuView.Entry(entry.name(), entry.value(), Tooltips.sentences(TooltipText.sourceSpacing(UiCommandLabels.withoutShortcuts(dev.hoi.client.ui.tooltip.TooltipDelay.visible(entry.detail())))), entry.progress(), entry.icon());
        var font = UiNativeFont.TOOLTIP.font();
        float line = UiNativeFont.TOOLTIP.line();
        int width = Tooltips.width(viewportWidth);
        if (compact) {
            int measured = 1;
            for (String source : entry.detail().split("\\R")) {
                if(source.startsWith("[caption:"))continue;
                var value = Tooltips.sentences(Component.literal(source));
                measured = Math.max(measured, source.startsWith("[image:") ? (int)Math.ceil(imageWidth(source.substring(7, source.length() - 1), width))
                        : font.width(icons ? TooltipKeywordIcons.decorateLines(value) : value));
            }
            width = Math.min(width, measured + (flag.isEmpty() ? 0 : 15));
        }
        String detail = flag.isEmpty() ? entry.detail() : entry.detail().strip();
        var rows = new ArrayList<PoliticsTooltipRow>();
        if (!compact) for (var title : font.split(Tooltips.officerText(entry.value().isBlank() ? entry.name() : entry.value())
                .copy().withColor(Tooltips.GOLD), width)) rows.add(new PoliticsTooltipRow(title, "", line));
        if (!flag.isEmpty() && compact) {
            var lines = Tooltips.wrap(font,Tooltips.styled(Component.literal(detail),false), width - 15);
            for (int i = 0; i < lines.size(); i++) rows.add(new PoliticsTooltipRow(lines.get(i), i == 0 ? flag : "", line));
            detail = "";
        } else if (!flag.isEmpty()) {
            var role = Component.literal(countryName).withColor(Tooltips.GOLD)
                    .append(Component.literal("의 국가원수").withStyle(net.minecraft.ChatFormatting.WHITE));
            var roleLines = Tooltips.split(font,role, width - 15);
            for (int i = 0; i < roleLines.size(); i++) rows.add(new PoliticsTooltipRow(roleLines.get(i), i == 0 ? flag : "", line));
            if (!detail.isEmpty()) rows.add(new PoliticsTooltipRow(Component.empty().getVisualOrderText(), "", line));
        }
        for (String source : !flag.isEmpty() && detail.isEmpty() ? java.util.List.<String>of() : TooltipText.colorLines(detail)) {
            if(source.startsWith("[caption:")&&source.endsWith("]")&&!rows.isEmpty()&&rows.getLast().text()==null) {
                var previous=rows.removeLast();
                var caption=Tooltips.styled(Component.literal(source.substring(9,source.length()-1)),false).getVisualOrderText();
                rows.add(new PoliticsTooltipRow(caption,previous.image(),previous.height(),true));
            } else if (source.matches("\\[image:[a-z0-9_/]+\\]")) {
                String image = source.substring(7, source.length() - 1);
                int[] size = UiAssets.imageSize(image);
                if (size[0] > 0) rows.add(new PoliticsTooltipRow(null, image, imageWidth(image, width) * size[1] / size[0]));
            } else if(TooltipText.blank(source))rows.add(new PoliticsTooltipRow(net.minecraft.util.FormattedCharSequence.EMPTY,"",line));
            else for (var text : Tooltips.formattedLines(font, source, width + 24, icons))
                rows.add(new PoliticsTooltipRow(text, "", line));
        }
        rows=new ArrayList<>(Tooltips.collapseBlankLines(rows,row->row.image().isEmpty()&&row.text()!=null&&Tooltips.blank(row.text())));
        int limit = width;
        width = Math.min(width, Math.max(1, rows.stream().mapToInt(row -> row.image().isEmpty() ? font.width(row.text())
                : row.text() != null && !row.caption() ? 15 + font.width(row.text()) : (int)Math.ceil(imageWidth(row.image(), limit))).max().orElse(1)));
        int total = (int)Math.ceil(rows.stream().mapToDouble(PoliticsTooltipRow::height).sum());
        int height = Math.min(total, viewportHeight - 30);
        scroll = Math.clamp(scroll, 0, Math.max(0, (total - height + 9) / 10));
        var position = Tooltips.sidePosition(viewportWidth, viewportHeight, mouseX, mouseY, width, height);
        int x = position.x(), y = position.y();
        var source=entry;
        int offset=scroll;
        if(TooltipLayer.defer(g,()->draw(g,source,flag,countryName,mouseX,mouseY,viewportWidth,viewportHeight,offset,compact,icons)))return scroll;
        g.nextStratum();
        Tooltips.frame(g, x, y, width, height);
        g.enableScissor(x, y, x+width, y+height);
        float top = y - scroll * 10;
        for (var row : rows) {
            if (top + row.height() > y && top < y + height) {
                if (row.image().isEmpty()) UiText.text(g, font, row.text(), x, UiNativeFont.TOOLTIP.cursor(top), 0xFFE0E0E0, false);
                else if(row.caption()) {
                    float shown=imageWidth(row.image(),limit);
                    UiAssets.drawExact(g,row.image(),x,top,shown,row.height());
                    float nameplateLeft=x+shown*11f/172f, nameplateRight=x+shown*161f/172f;
                    float nameplateTop=top+row.height()*224f/258f, nameplateBottom=top+row.height()*247f/258f;
                    UiText.marquee(g,font,row.text(),nameplateLeft+1,UiText.middleY((nameplateTop+nameplateBottom)/2,1),nameplateRight-nameplateLeft-2,1,0xFFFFFFFF,true,0);
                } else if (row.text() != null) {
                    UiAssets.drawExact(g, row.image(), x, top, 12, line);
                    UiText.text(g, font, row.text(), x + 15, UiNativeFont.TOOLTIP.cursor(top), 0xFFE0E0E0, false);
                } else UiAssets.drawExact(g, row.image(), x, top, imageWidth(row.image(), limit), row.height());
            }
            top += row.height();
        }
        g.disableScissor();
        return scroll;
    }
}
