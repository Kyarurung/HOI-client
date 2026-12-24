package dev.hoi.client.screen.peace;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PeaceLabelsTest {
    private static final Map<String, String> LABELS = Map.of("GIVE", "£flag_$TAG$$COUNTRY|Y$ 측에게 지역 이양", "THREAT", "세계 긴장도: $VALUE|-$%",
            "TOTAL", "$SUMMED|Y%$ ($VALUE|-%$)", "RATIO", "$RATIO|Y0%$의 전쟁 기여도", "COST", "(£victory_points£ $COST$)", "PRICE", "$PRICE|R$ $UNKNOWN$ $ 50");
    @Test void valuesTakeTheColorOfTheirFlagsAndUnknownTokensStay() {
        assertEquals("£flag_JAP§e일본§r 측에게 지역 이양", PeaceLabels.fill(LABELS, "GIVE", "TAG", "JAP", "COUNTRY", "일본"));
        assertEquals("세계 긴장도: §c0.09§r%", PeaceLabels.fill(LABELS, "THREAT", "VALUE", "0.09"));
        assertEquals("세계 긴장도: §a-0.25§r%", PeaceLabels.fill(LABELS, "THREAT", "VALUE", "-0.25"));
        assertEquals("세계 긴장도: 0.00%", PeaceLabels.fill(LABELS, "THREAT", "VALUE", "0.00"));
        assertEquals("§e45.59%§r (§c0.09%§r)", PeaceLabels.fill(LABELS, "TOTAL", "SUMMED", "45.59%", "VALUE", "0.09%"));
        assertEquals("§e92%§r의 전쟁 기여도", PeaceLabels.fill(LABELS, "RATIO", "RATIO", "92%"));
        assertEquals("(£victory_points£ 68)", PeaceLabels.fill(LABELS, "COST", "COST", 68));
        assertEquals("§c30§r $UNKNOWN$ $ 50", PeaceLabels.fill(LABELS, "PRICE", "PRICE", 30L));
        assertEquals("", PeaceLabels.fill(LABELS, "MISSING"));
    }
    @Test void displayedNumbersTruncateWhileBreakdownsRound() {
        assertEquals("0.09", PeaceLabels.number(.0999, 2));
        assertEquals("2.67", PeaceLabels.number(2.675, 2));
        assertEquals("-1.23", PeaceLabels.number(-1.239, 2));
        assertEquals("29", PeaceLabels.number(.29 * 100, 0));
        assertEquals("45.50", PeaceLabels.number(45.5, 2));
        assertEquals("1.3", PeaceLabels.rounded(1.25, 1));
        assertEquals("60", PeaceLabels.rounded(60.0, 1));
        assertEquals("0.72", PeaceLabels.rounded(.72, 2));
    }
}
