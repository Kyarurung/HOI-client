package dev.hoi.client.ui.tooltip;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TooltipWrapTest {
    private static String wrap(String line) {
        return wrap(line, 282);
    }
    private static String wrap(String line, float limit) {
        float[] advance = new float[line.length()];
        for (int i = 0; i < advance.length; i++) {
            char value = line.charAt(i);
            advance[i] = value == ' ' ? 4 : ".,!:;'".indexOf(value) >= 0 ? 2 : value < 128 ? 6 : 8;
        }
        return TooltipWrap.wrap(line, advance, limit);
    }
    @Test void linesThatFitAreLeftAlone() {
        assertEquals("안정도는 현 정부에 대한 지지도를 나타냅니다.", wrap("안정도는 현 정부에 대한 지지도를 나타냅니다."));
        assertEquals("  £pol_power 매일 정치력 획득: +0.08", wrap("  £pol_power 매일 정치력 획득: +0.08"));
        assertEquals("", wrap(""));
        assertEquals("   ", wrap("   "));
        assertEquals("가".repeat(60), wrap("가".repeat(60)));
    }
    @Test void clauseCommasEndALineEvenWhenMoreWordsWouldFit() {
        assertEquals("임기 안에 끝낼 수 있는 사업에는 속도가 붙지만,\n다음 정부에서 뒤집힐 수 있는 정책은 결재선 위에 머무는\n시간이 길어졌습니다.",
                wrap("임기 안에 끝낼 수 있는 사업에는 속도가 붙지만, 다음 정부에서 뒤집힐 수 있는 정책은 결재선 위에 머무는 시간이 길어졌습니다."));
        assertEquals("인력은 국가와 점령지의 모병 가능 인구에서 나오며,\n군대에 동원할 수 있는 남녀의 수를 나타냅니다.",
                wrap("인력은 국가와 점령지의 모병 가능 인구에서 나오며, 군대에 동원할 수 있는 남녀의 수를 나타냅니다."));
        assertEquals("수송선은 해외에서 자원을 해상 수입할 때,\n자국 내에서 생산된 자원을 이송할 때,\n그리고 식민지에 주둔한 육군 부대에 보급품을 전달할 때 사용됩니다.",
                wrap("수송선은 해외에서 자원을 해상 수입할 때, 자국 내에서 생산된 자원을 이송할 때, 그리고 식민지에 주둔한 육군 부대에 보급품을 전달할 때 사용됩니다."));
    }
    @Test void severalClausesShareALineWhileTheyFit() {
        assertEquals("정치력을 소모하여 법률을 바꾸고, 정치 고문과 군사 참모를 임명하고,\n연구와 생산을 감독하고, 결정을 내리고, 외교적 행동을 취할 수 있습니다.",
                wrap("정치력을 소모하여 법률을 바꾸고, 정치 고문과 군사 참모를 임명하고, 연구와 생산을 감독하고, 결정을 내리고, 외교적 행동을 취할 수 있습니다."));
    }
    @Test void connectiveEndingsBreakBeforeCommasInsideAList() {
        assertEquals("연료는 전차/기계화 부대, 함선, 비행기에 소비되며\n보급선을 통해 운송됩니다.",
                wrap("연료는 전차/기계화 부대, 함선, 비행기에 소비되며 보급선을 통해 운송됩니다."));
        assertEquals("국가가 여러 법률을 제정하고 전쟁을 시작할 준비를 마치려면\n전쟁 지지도가 높아야 합니다.",
                wrap("국가가 여러 법률을 제정하고 전쟁을 시작할 준비를 마치려면 전쟁 지지도가 높아야 합니다."));
        assertEquals("이는 사업 가치, 개인 가치, 사회 지출, 군사 지출, 수출을 모두 합한 후\n수입을 차감하여 계산됩니다.",
                wrap("이는 사업 가치, 개인 가치, 사회 지출, 군사 지출, 수출을 모두 합한 후 수입을 차감하여 계산됩니다."));
    }
    @Test void boundWordsStayOnOneLine() {
        assertEquals("지휘력의 상승률과 수용량은 다양한 교리와 국민정신으로\n증가할 수 있습니다.",
                wrap("지휘력의 상승률과 수용량은 다양한 교리와 국민정신으로 증가할 수 있습니다."));
        assertEquals("이들 기업은 우리 군대에 최신식 장비를\n공급할 수 있는 능력을 갖추고 있습니다.",
                wrap("이들 기업은 우리 군대에 최신식 장비를 공급할 수 있는 능력을 갖추고 있습니다."));
        assertEquals("보고받은 바에 따르면\n그는 아나톨리아 난민들에게 환심을 사려 노력하고 있던데,\n어쩌면 공직에 출마할 준비를 하고 있는 걸지도 모릅니다.",
                wrap("보고받은 바에 따르면 그는 아나톨리아 난민들에게 환심을 사려 노력하고 있던데, 어쩌면 공직에 출마할 준비를 하고 있는 걸지도 모릅니다."));
        assertEquals("육군 경험치는 사단 편제를 생성 및 편집할 때,\n교리를 잠금 해제할 때 필요합니다.",
                wrap("육군 경험치는 사단 편제를 생성 및 편집할 때, 교리를 잠금 해제할 때 필요합니다."));
    }
    @Test void aShortOpeningPhraseDoesNotGetItsOwnLine() {
        assertEquals("또한, 이 법안은 의회의 승인 없이도 대통령이 군대를 해외에\n파병할 수 있는 권한을 부여하는 내용을 담고 있습니다.",
                wrap("또한, 이 법안은 의회의 승인 없이도 대통령이 군대를 해외에 파병할 수 있는 권한을 부여하는 내용을 담고 있습니다."));
    }
    @Test void indentationStaysOnTheFirstLineAndGapsCollapseAtABreak() {
        assertEquals("  이는 비행단이 직접 교전하거나 전쟁 중인 동맹국에 장비를 무기대여하면\n공군 경험치를 얻을 수 있다는 뜻입니다.",
                wrap("  이는 비행단이 직접 교전하거나 전쟁 중인 동맹국에 장비를 무기대여하면   공군 경험치를 얻을 수 있다는 뜻입니다.  "));
    }
    @Test void everyLineFitsAndNoWordIsLost() {
        String line = "부채 관리가 중요한 이유는 부채 대비 GDP 비율이 부채 대비 GDP 기준치를 초과할 경우, 투자자 신뢰 저하로 인해 불이익를 겪게 되기 때문입니다.";
        for (int limit = 60; limit <= 400; limit += 17) {
            String wrapped = wrap(line, limit);
            assertEquals(line, wrapped.replace('\n', ' '));
            for (String row : wrapped.split("\n")) {
                float width = 0;
                for (int i = 0; i < row.length(); i++) width += row.charAt(i) == ' ' ? 4 : ".,!:;'".indexOf(row.charAt(i)) >= 0 ? 2 : row.charAt(i) < 128 ? 6 : 8;
                assertTrue(width <= limit || row.indexOf(' ') < 0, limit + ": " + row);
            }
        }
    }
    @Test void breakPointsAreRankedFromClauseCommaToBoundWords() {
        assertEquals(0, TooltipWrap.cost("붙지만,", "다음"));
        assertEquals(0, TooltipWrap.cost("경우,", "투자자"));
        assertEquals(0, TooltipWrap.cost("끝났다;", "이제"));
        assertEquals(1, TooltipWrap.cost("소비되며", "보급선을"));
        assertEquals(1, TooltipWrap.cost("시작했고", "곧"));
        assertEquals(1, TooltipWrap.cost("성공했다", "그러나"));
        assertEquals(2, TooltipWrap.cost("함선,", "비행기에"));
        assertEquals(2, TooltipWrap.cost("위해", "군대를"));
        assertEquals(2, TooltipWrap.cost("참고:", "이"));
        assertEquals(2, TooltipWrap.cost("장비", "(보병"));
        assertEquals(3, TooltipWrap.cost("국민정신으로", "증가할"));
        assertEquals(3, TooltipWrap.cost("최고", "사령관"));
        assertEquals(4, TooltipWrap.cost("증가할", "수"));
        assertEquals(4, TooltipWrap.cost("수", "있습니다."));
        assertEquals(4, TooltipWrap.cost("노력하고", "있던데,"));
        assertEquals(4, TooltipWrap.cost("국가의", "미래"));
        assertEquals(4, TooltipWrap.cost("그리고", "다시"));
        assertEquals(4, TooltipWrap.cost("생성", "및"));
        assertEquals(4, TooltipWrap.cost("GDP", "기준치를"));
    }
    @Test void modifiersStayWithTheirNounsAndLabelsWithTheirValues() {
        assertEquals(4, TooltipWrap.cost("남은", "일수:"));
        assertEquals(4, TooltipWrap.cost("일수:", "34"));
        assertEquals(4, TooltipWrap.cost("획득:", "+60."));
        assertEquals(4, TooltipWrap.cost("받는", "피해"));
        assertEquals(4, TooltipWrap.cost("새로운", "정부"));
        assertEquals(4, TooltipWrap.cost("있다는", "것을"));
        assertEquals(4, TooltipWrap.cost("다음", "윤핵관을"));
        assertEquals(4, TooltipWrap.cost("정책에", "대한"));
        assertEquals(4, TooltipWrap.cost("모여", "있는"));
        assertEquals(4, TooltipWrap.cost("생각해", "보는"));
        assertEquals(4, TooltipWrap.cost("남아있지", "않습니다"));
        assertEquals(3, TooltipWrap.cost("베트남은", "동남아시아"));
        assertEquals(3, TooltipWrap.cost("우리는", "이번"));
        assertEquals(3, TooltipWrap.cost("정부는", "새로운"));
        assertEquals(3, TooltipWrap.cost("러시아", "본토에"));
        assertEquals(2, TooltipWrap.cost("효과:", "아래"));
        for (int limit = 120; limit <= 200; limit += 4) {
            for (String line : new String[] {"다음 윤핵관을 임명할 수 있을 때까지 남은 일수: 34", "대기시간이 남아있지 않습니다 (현재 남은 일수: 0)"}) {
                String wrapped = wrap(line, limit);
                assertFalse(wrapped.contains("남은\n") || wrapped.contains("일수:\n"), limit + ": " + wrapped);
            }
        }
        assertEquals("대기시간이 남아있지 않습니다\n(현재 남은 일수: 0)", wrap("대기시간이 남아있지 않습니다 (현재 남은 일수: 0)", 150));
    }
}
