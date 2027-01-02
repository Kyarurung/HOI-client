package dev.hoi.client.screen.diplomacy;

import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.country.CountryView;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;

final class DiplomacyVolunteerRecall extends DiplomacyConfirmation {
    DiplomacyVolunteerRecall(DiplomacyCountryScreen parent, CountryView.Action action) { super(parent, action, new Layout("background", 315, 306, 0, 60)); }
    @Override String cancelLabel() { return "BACK"; }
    @Override UiNativeFont title() { return UiNativeFont.HOI_24HEADER; }
    @Override UiNativeFont caption() { return UiNativeFont.HOI_16MBS; }
    List<FormattedCharSequence> description() { return Tooltips.sourceLines(UiNativeFont.HOI_18MBS.font(), action.confirmation().replace("§T", "§W"), frame.len(470) + 24); }
    @Override void content(GuiGraphicsExtractor g, int mx, int my) {
        var lines = description();
        var tops = lineTops(UiNativeFont.HOI_18MBS.font(), lines, frame.len(162));
        for (int index = 0; index < lines.size(); index++)
            UiText.marquee(g, UiNativeFont.HOI_18MBS.font(), lines.get(index), frame.x(28), frame.y(85) + tops[index], frame.size(470), 1, 0xFFFFFFFF, true, 0);
        if (action.question() == null) return;
        frame.art(g, "diplomacy/volunteers/time/frame_0", 210, 250);
        UiText.marqueeCell(g, UiNativeFont.HOI_18MBS.font(), Tooltips.officerText(action.question().duration()), frame.x(250), frame.y(261), frame.size(100), frame.size(24), 0xFFFFFFFF, true, -1);
    }
}
