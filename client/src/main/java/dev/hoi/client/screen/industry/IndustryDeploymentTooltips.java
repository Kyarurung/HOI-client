package dev.hoi.client.screen.industry;

import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.protocol.ProtocolNumberBounds;
import dev.hoi.protocol.industry.IndustryView;
import java.util.ArrayList;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

final class IndustryDeploymentTooltips {
    private IndustryDeploymentTooltips() {}
    static String equipment(IndustryView.Template template, IndustryView.Recruit recruit, UnaryOperator<String> name) {
        var lines = new ArrayList<String>();
        lines.add(UiCommandLabels.text("DEPLOYMENT_EQUIPMENT", "장비: $VALUE|%Y0$").replace("$VALUE|%Y0$", percent(IndustryScreen.fillRatio(template.equipment(), recruit.equipment()))));
        lines.add(row(UiCommandLabels.text("MANPOWER", "£manpower_texticon 인력"), recruit.manpower(), template.manpower()));
        template.equipment().forEach((id, needed) -> lines.add(row(name.apply(id), recruit.equipment().getOrDefault(id, 0L), needed)));
        return String.join("\n", lines);
    }
    static String training(IndustryView.Template template, IndustryView.Recruit recruit) {
        boolean trained = recruit.progress() >= 1;
        double limit = Math.min(IndustryScreen.manpowerRatio(template, recruit), IndustryScreen.fillRatio(template.equipment(), recruit.equipment()));
        String recruitLevel = UiCommandLabels.text("UNIT_LEVEL_0", "풋내기"), trainedLevel = UiCommandLabels.text("UNIT_LEVEL_1", "훈련병");
        String maximum = trained ? "" : UiCommandLabels.text("DEPLOYMENT_TRAINING_MAXVALUE_DESC", "/ $VALUE|H%0$ (배치 병력의 최대 경험치는 장비의 양에 따라 달라집니다.)").replace("$VALUE|H%0$", percent(Math.min(1, limit)));
        return UiCommandLabels.text("DEPLOYMENT_TRAINING", "훈련: $VALUE|%Y0$ $MAXVALUE|$").replace("$VALUE|%Y0$", percent(recruit.progress())).replace("$MAXVALUE|$", maximum).stripTrailing()
                + "\n" + UiCommandLabels.text("DEPLOYMENT_CURRENT_LEVEL", "현재 병력 배치의 수준은 $NUMBER$입니다($LEVEL|%Y0$)").replace("$NUMBER$", trained ? "2" : "1").replace("$LEVEL|%Y0$", yellow(trained ? trainedLevel : recruitLevel))
                + "\n" + UiCommandLabels.text("DEPLOYMENT_MANPOWER_DESC", "인력: $VALUE|Y0$ (최대 $MAX|Y0$)").replace("$VALUE|Y0$", yellow(number(recruit.manpower()))).replace("$MAX|Y0$", yellow(number(template.manpower())))
                + UiCommandLabels.text("DEPLOYMENT_EXPERIENCE_DESC", "\n훈련이 완료되면 이 부대는 $NUMBER$단계로 배치될 수 있는 경험치를 획득하며($MAXLEVEL|%Y0$), 전투 변동치 $EFFECT|+=%0$를 얻습니다.")
                        .replace("$NUMBER$", "2").replace("$MAXLEVEL|%Y0$", yellow(trainedLevel)).replace("$EFFECT|+=%0$", yellow("0%"));
    }
    static String requirements(Map<String, Long> amounts, UnaryOperator<String> name) {
        return amounts.entrySet().stream().map(e -> UiCommandLabels.text("DEPLOYMENT_REQUIREMENT", "$NAME$: $AMOUNT$")
                .replace("$NAME$", name.apply(e.getKey())).replace("$AMOUNT$", e.getValue().toString())).collect(Collectors.joining("\n"));
    }
    private static String row(String name, long value, long maximum) {
        boolean full = value >= maximum;
        String code = full ? "§G" : "§Y", format = full ? "|G0$" : "|Y0$";
        return UiCommandLabels.text(full ? "DEPLOYMENT_EQUIPMENT_FULL_DESC" : "DEPLOYMENT_EQUIPMENT_DESC", "$NAME$: $VALUE" + format + "/$MAX" + format)
                .replace("$NAME$", name).replace("$VALUE" + format, code + number(value) + "§!").replace("$MAX" + format, code + number(maximum) + "§!");
    }
    private static String percent(double ratio) { return yellow(ProtocolNumberBounds.percent(ratio, 0)); }
    private static String yellow(String text) { return "§Y" + text + "§!"; }
    private static String number(long value) { return IndustryScreen.integer(value); }
}
