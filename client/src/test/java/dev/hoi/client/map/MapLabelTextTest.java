package dev.hoi.client.map;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapLabelTextTest {
    private static final FontDescription ICONS = new FontDescription.Resource(Identifier.parse("hoi:resource_icons"));
    private static List<Style> styles(Component text) {
        var found = new ArrayList<Style>();
        text.visit((style, part) -> { found.add(style); return Optional.empty(); }, Style.EMPTY);
        return found;
    }
    @Test void wordsUseTheOriginalFaceAndIconsKeepTheirOwn() {
        var text = MapLabelText.original(Component.empty().append(Component.literal("\uf001").withStyle(style -> style.withFont(ICONS))).append(Component.literal(" 12").withColor(0xffd240)));
        assertEquals("\uf001 12", text.getString());
        var styles = styles(text);
        assertEquals(List.of(ICONS, MapLabelText.FONT), styles.stream().map(Style::getFont).toList());
        assertNull(styles.getFirst().getShadowColor());
        assertEquals(0, styles.getLast().getShadowColor());
        assertEquals(0xffd240, styles.getLast().getColor().getValue());
    }
    @Test void theAddedBlackCopiesOfACapitalNameAreNotDrawn() {
        assertEquals("", MapLabelText.original(Component.literal("서울").withColor(0)).getString());
        assertEquals("서울", MapLabelText.original(Component.literal("서울").withColor(0xffffff)).getString());
    }
}
