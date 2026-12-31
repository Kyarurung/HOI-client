package dev.hoi.client.ui;

import dev.hoi.client.screen.decision.DecisionText;
import dev.hoi.client.ui.tooltip.TooltipText;
import dev.hoi.client.ui.tooltip.Tooltips;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiMenuButtonTest {
    private static final Map<String, Integer> CHOICES = Map.ofEntries(
            Map.entry("Letsinger has been with us since the start, the §tProgressives§! will lead.", 0xFF4C4D),
            Map.entry("St. John understands Cascadia's problems, the §3Conservatives§! will lead.", 0x518FDC),
            Map.entry("§d윤버지가 당신을 지켜보고 있다.§!", 0xA2231D),
            Map.entry("§A오라 달콤한 죽음이여§!", 0xCD3737),
            Map.entry("§0군자의 복수는 10년 뒤라도 늦지 않았다.§!", 0xD700F5),
            Map.entry("§d국가의 의무가 당신을 부른다.§!", 0xA2231D),
            Map.entry("\"국민 여러분께 §A영원한§! 안정을 약속드립니다.\"", 0xCD3737),
            Map.entry("§d영원히.§!", 0xA2231D),
            Map.entry("§s노동자도 농민들도 빼앗긴 자. 그 누구도... 학생도!§!", 0xFF0A66),
            Map.entry("§0난 절대로 멈추지 않을 것이다.§!", 0xD700F5));
    private static List<String> letters(Component text) {
        var letters = new ArrayList<String>();
        text.visit((style, part) -> {
            part.codePoints().forEach(letter -> letters.add(Character.toString(letter) + (style.getColor() == null ? "" : style.getColor().getValue())));
            return Optional.empty();
        }, Style.EMPTY);
        return letters;
    }
    @Test void eventChoicesUseTheSourceColoursOfTheTitleAndBody() {
        CHOICES.forEach((label, colour) -> {
            var shown = Tooltips.officerText(DecisionText.exactColors(label), true);
            assertEquals(TooltipText.uncolored(label), shown.getString());
            int start = label.indexOf('§'), end = label.indexOf("§!") - 2;
            var expected = new ArrayList<String>();
            for (int index = 0; index < shown.getString().length(); index++)
                expected.add(shown.getString().charAt(index) + (index >= start && index < end ? colour.toString() : ""));
            assertEquals(expected, letters(shown), label);
            assertEquals(letters(new DecisionText().component(label)), letters(shown), label);
            shown.visit((style, part) -> { assertTrue(style.isBold(), part); return Optional.empty(); }, Style.EMPTY);
        });
    }
    @Test void nestedColoursReturnToTheOuterColourLikeTheBody() {
        String label = "§R다음 §Y해상 지배§! 부족§! 끝";
        assertEquals(letters(new DecisionText().component(label)), letters(Tooltips.officerText(DecisionText.exactColors(label), true)));
    }
    @Test void labelsWithoutSourceColoursStayTheSame() {
        for (String label : List.of("확인", "£GFX_dx 비용 100", "§#12ab34색§! 끝", "50% §", "")) assertEquals(label, DecisionText.exactColors(label));
        assertEquals("윤버지가 당신을", TooltipText.uncolored("§d윤버지가§! §#A2231D당신을"));
    }
}
