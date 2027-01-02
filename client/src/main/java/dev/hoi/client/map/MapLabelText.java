package dev.hoi.client.map;

import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

public final class MapLabelText {
    public static final FontDescription FONT = new FontDescription.Resource(Identifier.parse("hoi:map_labels"));
    private MapLabelText() {}
    public static Component original(Component text) {
        var result = Component.empty();
        text.visit((style, part) -> {
            boolean words = FontDescription.DEFAULT.equals(style.getFont()), outline = words && style.getColor() != null && style.getColor().getValue() == 0;
            if (!outline) result.append(Component.literal(part).setStyle(words ? style.withFont(FONT).withoutShadow() : style));
            return Optional.empty();
        }, Style.EMPTY);
        return result;
    }
}
