package dev.hoi.client.ui.hud;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HudTabTextTest {
    private static final Style GLYPHS = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.parse("hoi:tablist")));
    @Test void namesAreSplitFromTheTableGlyphs() {
        var line = FormattedCharSequence.composite(FormattedCharSequence.forward("\uf460\uf510", GLYPHS), FormattedCharSequence.forward("Play", Style.EMPTY),
                FormattedCharSequence.forward("er", Style.EMPTY.withColor(0xffffff)), FormattedCharSequence.forward("\uf403", GLYPHS));
        var runs = HudTabText.runs(line);
        assertEquals(List.of(false, true, false), runs.stream().map(HudTabText.Run::words).toList());
        var name = new StringBuilder();
        runs.get(1).text().accept((index, style, code) -> { name.appendCodePoint(code); return true; });
        assertEquals("Player", name.toString());
    }
    @Test void onlyTheCampaignTabListChanges() {
        assertTrue(HudTabText.campaign(Component.empty().append("name").append(Component.literal("\uf460").setStyle(GLYPHS))));
        assertFalse(HudTabText.campaign(Component.literal("other server")));
        assertFalse(HudTabText.campaign(null));
    }
}
