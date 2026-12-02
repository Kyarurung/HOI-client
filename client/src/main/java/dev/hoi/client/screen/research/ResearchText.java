package dev.hoi.client.screen.research;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

final class ResearchText {
    private static final Pattern VALUE = Pattern.compile("^(.*?)([+-]?\\d+(?:\\.\\d+)?)(%|kn|km/h|km)?$");
    private static final Pattern KEYWORDS = Pattern.compile("해군 조선소|군수공장|민간공장|조선소|발전소|정유시설");
    private static final List<String> LOWER_IS_BETTER = List.of("비용", "유지비", "사용량", "소비", "가시성", "취약도", "불이익", "훈련 시간",
            "사고 확률", "치명타 입을 확률", "치명타 지속 효과", "상륙 준비 시간", "발각 확률", "손실",
            "보급품 고갈", "수송선 필요량", "적의 공중 지원", "대공 폭격 피해 감소");
    private ResearchText() {}
    static MutableComponent white(String text) { return dev.hoi.client.ui.tooltip.Tooltips.officerText(text).copy().withStyle(ChatFormatting.WHITE); }
    static MutableComponent gold(String text) { return dev.hoi.client.ui.tooltip.Tooltips.officerText(text).copy().withStyle(ChatFormatting.GOLD); }
    static Component keywords(String text) {
        var result = white(""); var matcher = KEYWORDS.matcher(text); int end = 0;
        while (matcher.find()) {
            result.append(white(text.substring(end, matcher.start()))).append(gold(matcher.group()));
            end = matcher.end();
        }
        return result.append(white(text.substring(end)));
    }
    static Component decorateEffect(Component text) {
        var value = VALUE.matcher(text.getString());
        if (!value.matches() || !value.group(1).stripTrailing().endsWith(":")
                && !value.group(2).startsWith("+") && !value.group(2).startsWith("-")) return text;
        return dev.hoi.client.ui.tooltip.TooltipKeywordIcons.decorateLines(text);
    }
    static boolean zeroEffect(String text) {
        var match = VALUE.matcher(text);
        return match.matches() && match.group(1).stripTrailing().endsWith(":")
                && new BigDecimal(match.group(2)).signum() == 0;
    }
    static Component effect(String text) {
        var match = VALUE.matcher(text);
        if (!match.matches()) return keywords(text);
        String label = match.group(1), raw = match.group(2), unit = match.group(3);
        var value = new BigDecimal(raw);
        boolean signed = raw.startsWith("+") || raw.startsWith("-");
        if (label.contains("기갑 비율") && unit == null) {
            value = value.multiply(BigDecimal.valueOf(100));
            unit = "%";
            signed = true;
        }
        int sign = value.signum();
        value = value.setScale(!signed && label.contains("생산 비용") ? 0 : 1, java.math.RoundingMode.DOWN);
        boolean lowerIsBetter = LOWER_IS_BETTER.stream().anyMatch(label::contains);
        String number = (signed && sign > 0 ? "+" : sign < 0 && value.signum() == 0 ? "-" : "") + value.stripTrailingZeros().toPlainString();
        var color = signed && sign != 0 ? ((sign > 0) != lowerIsBetter ? ChatFormatting.GREEN : ChatFormatting.DARK_RED)
                : label.matches(".*(?:인력|조직력|훈련 시간)[: ]*") ? ChatFormatting.WHITE : ChatFormatting.GOLD;
        var result = white("").append(keywords(label)).append(Component.literal(number + ("%".equals(unit) ? "%" : "")).withStyle(color));
        if (unit != null && !unit.equals("%")) result.append(white(unit));
        return result;
    }
}
