package dev.hoi.client.ui.politics;

import dev.hoi.protocol.menu.MenuView;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.tooltip.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;

public final class PoliticsTooltip {
    private PoliticsTooltip() {}
    private record PoliticsTooltipRow(net.minecraft.util.FormattedCharSequence text, String image, int height, boolean caption) {
        PoliticsTooltipRow(net.minecraft.util.FormattedCharSequence text,String image,int height) {this(text,image,height,false);}
    }
    public static int draw(GuiGraphicsExtractor g, Font font, MenuView.Entry entry,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        return draw(g, font, entry, "", "", mouseX, mouseY, viewportWidth, viewportHeight, scroll);
    }
    public static int drawEntry(GuiGraphicsExtractor g, Font font, MenuView.Entry entry, boolean spirit,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        if (entry.detail().contains("[image:")) return draw(g, font, entry, mouseX, mouseY, viewportWidth, viewportHeight, scroll);
        int width = Tooltips.width(viewportWidth);
        var lines = new ArrayList<net.minecraft.util.FormattedCharSequence>(font.split(Component.literal(entry.value().isBlank() ? entry.name() : entry.value()).withColor(Tooltips.GOLD), width));
        String detail = TooltipDelay.visible(entry.detail());
        if (!detail.isBlank()) lines.addAll(spirit ? Tooltips.tooltipLines(font, detail, viewportWidth) : Tooltips.lines(font, detail, width + 24));
        var shown = Tooltips.collapseBlankLines(lines);
        int count = Math.max(1, (viewportHeight - 48) / (font.lineHeight + 1)), first = Math.clamp(scroll, 0, Math.max(0, shown.size() - count));
        g.setTooltipForNextFrame(font, shown.subList(first, Math.min(shown.size(), first + count)), mouseX, mouseY);
        return first;
    }
    public static int drawLeader(GuiGraphicsExtractor g, Font font, MenuView.Entry entry, String country, String countryName,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        return draw(g, font, entry, "country/" + country.toLowerCase(java.util.Locale.ROOT) + "/flag", countryName,
                mouseX, mouseY, viewportWidth, viewportHeight, scroll);
    }
    public static int drawCountryDetail(GuiGraphicsExtractor g, Font font, MenuView.Entry entry, String country,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        return draw(g, font, entry, "country/" + country.toLowerCase(java.util.Locale.ROOT) + "/flag", "",
                mouseX, mouseY, viewportWidth, viewportHeight, scroll, true, false);
    }
    public static int drawDetail(GuiGraphicsExtractor g, Font font, String detail,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        return draw(g, font, new MenuView.Entry("", "", detail, -1, ""), "", "",
                mouseX, mouseY, viewportWidth, viewportHeight, scroll, true, true);
    }
    public static int drawTextDetail(GuiGraphicsExtractor g, Font font, String detail,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        return draw(g, font, new MenuView.Entry("", "", detail, -1, ""), "", "",
                mouseX, mouseY, viewportWidth, viewportHeight, scroll, true, false);
    }
    private static int draw(GuiGraphicsExtractor g, Font font, MenuView.Entry entry, String flag, String countryName,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll) {
        return draw(g, font, entry, flag, countryName, mouseX, mouseY, viewportWidth, viewportHeight, scroll, false, true);
    }
    private static int draw(GuiGraphicsExtractor g, Font font, MenuView.Entry entry, String flag, String countryName,
            int mouseX, int mouseY, int viewportWidth, int viewportHeight, int scroll, boolean compact, boolean icons) {
        entry = new MenuView.Entry(entry.name(), entry.value(), Tooltips.sentences(TooltipText.sourceSpacing(UiCommandLabels.withoutShortcuts(dev.hoi.client.ui.tooltip.TooltipDelay.visible(entry.detail())))), entry.progress(), entry.icon());
        int width = Tooltips.width(viewportWidth);
        if (compact) {
            int measured = 1;
            for (String line : entry.detail().split("\\R")) {
                if(line.startsWith("[caption:"))continue;
                var value = Tooltips.sentences(Component.literal(line));
                measured = Math.max(measured, line.startsWith("[image:") ? 170
                        : font.width(icons ? TooltipKeywordIcons.decorateLines(value) : value));
            }
            width = Math.min(width, measured + (flag.isEmpty() ? 0 : 15));
        }
        String detail = flag.isEmpty() ? entry.detail() : entry.detail().strip();
        var rows = new ArrayList<PoliticsTooltipRow>();
        if (!compact) for (var line : font.split(Tooltips.officerText(entry.value().isBlank() ? entry.name() : entry.value())
                .copy().withColor(Tooltips.GOLD), width)) rows.add(new PoliticsTooltipRow(line, "", font.lineHeight + 3));
        if (!flag.isEmpty() && compact) {
            var lines = Tooltips.wrap(font,Tooltips.styled(Component.literal(detail),false), width - 15);
            for (int i = 0; i < lines.size(); i++) rows.add(new PoliticsTooltipRow(lines.get(i), i == 0 ? flag : "", font.lineHeight + 1));
            detail = "";
        } else if (!flag.isEmpty()) {
            var role = Component.literal(countryName).withColor(Tooltips.GOLD)
                    .append(Component.literal("의 국가원수").withStyle(net.minecraft.ChatFormatting.WHITE));
            var roleLines = Tooltips.split(font,role, width - 15);
            for (int i = 0; i < roleLines.size(); i++) rows.add(new PoliticsTooltipRow(roleLines.get(i), i == 0 ? flag : "", font.lineHeight + 1));
            if (!detail.isEmpty()) rows.add(new PoliticsTooltipRow(Component.empty().getVisualOrderText(), "", font.lineHeight + 1));
        }
        for (String line : !flag.isEmpty() && detail.isEmpty() ? java.util.List.<String>of() : TooltipText.colorLines(detail)) {
            if(line.startsWith("[caption:")&&line.endsWith("]")&&!rows.isEmpty()&&rows.getLast().text()==null) {
                var previous=rows.removeLast();
                var caption=Tooltips.styled(Component.literal(line.substring(9,line.length()-1)),false).getVisualOrderText();
                rows.add(new PoliticsTooltipRow(caption,previous.image(),previous.height(),true));
            } else if (line.matches("\\[image:[a-z0-9_/]+\\]")) {
                String image = line.substring(7, line.length() - 1);
                int imageHeight = UiAssets.imageHeight(image, width);
                if (imageHeight > 0) rows.add(new PoliticsTooltipRow(null, image, imageHeight));
            } else if(TooltipText.blank(line))rows.add(new PoliticsTooltipRow(net.minecraft.util.FormattedCharSequence.EMPTY,"",font.lineHeight+1));
            else for (var text : Tooltips.formattedLines(font, line, width + 24, icons))
                rows.add(new PoliticsTooltipRow(text, "", font.lineHeight + 1));
        }
        rows=new ArrayList<>(Tooltips.collapseBlankLines(rows,row->row.image().isEmpty()&&row.text()!=null&&Tooltips.blank(row.text())));
        int imageWidth = width;
        width = Math.min(width, Math.max(1, rows.stream().mapToInt(row -> row.image().isEmpty() ? font.width(row.text())
                : row.text() != null && !row.caption() ? 15 + font.width(row.text()) : imageWidth).max().orElse(1)));
        int total = rows.stream().mapToInt(PoliticsTooltipRow::height).sum() - (rows.isEmpty() || !rows.getLast().image().isEmpty() ? 0 : 1);
        int height = Math.min(total, viewportHeight - 30);
        scroll = Math.clamp(scroll, 0, Math.max(0, (total - height + 9) / 10));
        var position = Tooltips.sidePosition(viewportWidth, viewportHeight, mouseX, mouseY, width, height);
        int x = position.x(), y = position.y();
        var source=entry;
        int offset=scroll;
        if(TooltipLayer.defer(g,()->draw(g,font,source,flag,countryName,mouseX,mouseY,viewportWidth,viewportHeight,offset,compact,icons)))return scroll;
        g.nextStratum();
        Tooltips.frame(g, x, y, width, height);
        g.enableScissor(x, y, x+width, y+height);
        int top = y - scroll * 10;
        for (var row : rows) {
            if (top + row.height() > y && top < y + height) {
                if (row.image().isEmpty()) g.text(font, row.text(), x, top, 0xFFE0E0E0);
                else if(row.caption()) {
                    UiAssets.draw(g,row.image(),x,top,width,row.height());
                    float nameplateLeft=x+width*11f/172f, nameplateRight=x+width*161f/172f;
                    float nameplateTop=top+row.height()*224f/258f, nameplateBottom=top+row.height()*247f/258f;
                    dev.hoi.client.ui.UiText.marquee(g,font,row.text(),nameplateLeft+4,(nameplateTop+nameplateBottom-font.lineHeight*1.4f)/2,nameplateRight-nameplateLeft-8,1.4f,0xFFFFFFFF,true,0);
                } else if (row.text() != null) {
                    UiAssets.draw(g, row.image(), x, top, 12, font.lineHeight);
                    g.text(font, row.text(), x + 15, top, 0xFFE0E0E0);
                } else UiAssets.draw(g, row.image(), x, top, width, row.height());
            }
            top += row.height();
        }
        g.disableScissor();
        return scroll;
    }
}
