package dev.hoi.client.ui.tooltip;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TooltipsTest {
    private static final int P = Tooltips.PADDING, M = Tooltips.MARGIN;
    @Test void paddingIsTheOriginalEighteenPixelBorderAtGuiScaleTwo() {
        assertEquals(18, P * 2);
        assertEquals(1, M - P);
    }
    @Test void wrapWidthKeepsThePaddedFrameInsideTheCommonCap() {
        assertEquals(282, Tooltips.width(1280));
        assertEquals(282, Tooltips.width(640));
        assertEquals(Tooltips.MAX_WIDTH, Tooltips.width(640) + 2 * P);
        assertEquals(200 - 10, Tooltips.width(200) + 2 * P);
        assertEquals(1, Tooltips.width(0));
        assertEquals(Tooltips.MAX_WIDTH, Tooltips.wideWidth(1280));
        assertEquals(320 - 10, Tooltips.wideWidth(320) + 2 * P);
        assertEquals(1, Tooltips.wideWidth(0));
    }
    @Test void textHeightEndsAtTheLastLineOfTheFont() {
        assertEquals(0, Tooltips.textHeight(0, 9));
        assertEquals(9, Tooltips.textHeight(1, 9));
        assertEquals(199, Tooltips.textHeight(20, 9));
        for (int lines = 1; lines <= 40; lines++) assertEquals(Tooltips.textHeight(lines, 9), Tooltips.vanillaHeight(lines * 10 - 2));
    }
    @Test void frameCornerKeepsItsDistanceFromTheCursor() {
        var below = Tooltips.position(1280, 720, 100, 200, 120, 59);
        assertEquals(100 + 4 + P, below.x());
        assertEquals(200 + 7 + P, below.y());
        var beside = Tooltips.sidePosition(1280, 720, 100, 200, 120, 59);
        assertEquals(100 + 8 + P, beside.x());
        assertEquals(200 - 16 + P, beside.y());
        var moved = Tooltips.position(1280, 720, 106, 206, 120, 59);
        assertEquals(6, moved.x() - below.x());
        assertEquals(6, moved.y() - below.y());
    }
    @Test void paddedFrameLeavesOneUnitAtEveryViewportEdge() {
        int[][] viewports = {{1280, 720}, {640, 360}, {960, 540}, {427, 240}};
        int[][] sizes = {{1, 9}, {120, 59}, {282, 199}};
        for (int[] viewport : viewports) for (int[] size : sizes) for (int mouseX = -40; mouseX <= viewport[0] + 40; mouseX += 37) for (int mouseY = -40; mouseY <= viewport[1] + 40; mouseY += 31) {
            for (var origin : java.util.List.of(Tooltips.position(viewport[0], viewport[1], mouseX, mouseY, size[0], size[1]), Tooltips.sidePosition(viewport[0], viewport[1], mouseX, mouseY, size[0], size[1]), Tooltips.inside(viewport[0], viewport[1], mouseX, mouseY, size[0], size[1]))) {
                String at = viewport[0] + "x" + viewport[1] + " " + size[0] + "x" + size[1] + " @" + mouseX + "," + mouseY;
                assertTrue(origin.x() - P >= 1 && origin.y() - P >= 1, at);
                assertTrue(origin.x() + size[0] + P <= viewport[0] - 1, at);
                assertTrue(origin.y() + size[1] + P <= viewport[1] - 1, at);
            }
        }
        var corner = Tooltips.position(1280, 720, 1279, 719, 120, 59);
        assertFalse(new Tooltips.ScrolledTooltip(corner.x(), corner.y(), 120, 59, 0, 0).contains(1279, 719));
        var oversized = Tooltips.position(200, 100, 50, 50, 400, 300);
        assertEquals(M, oversized.x());
        assertEquals(M, oversized.y());
    }
    @Test void sentencesStartOnTheirOwnLines() {
        assertEquals("정치력은 국가 지도자의 통치 능력을 나타냅니다.\n정치력을 소모하여 법률을 바꾸고, 외교적 행동을 취할 수 있습니다.", Tooltips.sentences("정치력은 국가 지도자의 통치 능력을 나타냅니다. 정치력을 소모하여 법률을 바꾸고, 외교적 행동을 취할 수 있습니다."));
        assertEquals("첫 문장.\n두 번째 문장!\n\n다음 구역: +1.25%.\n유지됩니다.", Tooltips.sentences("첫 문장. 두 번째 문장!\n\n다음 구역: +1.25%. 유지됩니다."));
        assertEquals("정말입니까?\n그렇습니다.\n끝", Tooltips.sentences("정말입니까?   그렇습니다.\t끝"));
        assertEquals("The fire services are stretched.\nWe must halt the fire.", Tooltips.sentences("The fire services are stretched. We must halt the fire."));
        assertEquals("\"보존\" 혹은 \"파괴\".\n목록은 길었다.", Tooltips.sentences("\"보존\" 혹은 \"파괴\". 목록은 길었다."));
    }
    @Test void sentenceBreaksKeepColourCodesWithTheirSentence() {
        assertEquals("§Y안정도§!가 오릅니다.§!\n§G다음§! 문장입니다.", Tooltips.sentences("§Y안정도§!가 오릅니다.§! §G다음§! 문장입니다."));
        assertEquals("§#3659D9더불어민주당§r.\n§e끝§r", Tooltips.sentences("§#3659D9더불어민주당§r. §e끝§r"));
        for (String text : java.util.List.of("§Y이름§! 다음", "§R주의§! 표시", "문장 끝. §!", "문장 끝.§! ", "§e집권 정당: §#3659D9더불어민주당§r")) assertEquals(text, Tooltips.sentences(text), text);
    }
    @Test void anInnerColourEndReturnsToTheOuterColourLikeTheSource() {
        assertEquals("\n§R다음 지역에서 £GFX_naval_dominance_texticon£§Y해상 지배§R 부족:§!\n", TooltipText.outerColors("\n§R다음 지역에서 £GFX_naval_dominance_texticon£§Y해상 지배§! 부족:§!\n"));
        assertEquals("§G가 §#3659D9나§G 다§!", TooltipText.outerColors("§G가 §#3659D9나§! 다§!"));
        for (String text : java.util.List.of("§Ra §Yb§! c", "§Y안정도§!가 오릅니다.§! §G다음§! 문장", "§H세계 긴장도\n§! 현재 값: §e12.0%§!", "색 없음")) assertEquals(text, TooltipText.outerColors(text), text);
        assertEquals("§L가 §Y나§L 다§!", TooltipText.outerColors("§L가 §Y나§! 다§!"));
        var colours = new java.util.LinkedHashMap<String, net.minecraft.network.chat.TextColor>();
        Tooltips.officerText("§R다음 §Y해상 지배§! 부족:§! 끝").visit((style, part) -> { colours.put(part.strip(), style.getColor()); return java.util.Optional.empty(); }, Style.EMPTY);
        assertEquals(colours.get("다음"), colours.get("부족:"));
        assertNotEquals(colours.get("다음"), colours.get("해상 지배"));
        assertNotEquals(colours.get("다음"), colours.get("끝"));
    }
    @Test void sourceGreysKeepTheirValuesInEveryTooltipPath() {
        for (var text : java.util.List.of(Tooltips.officerText("§g회색§! §L설명 §Y강조§! 이어짐§! 끝"), Tooltips.styled(net.minecraft.network.chat.Component.literal("§g회색§r §L설명 §e강조§L 이어짐§r 끝"), false))) {
            var colours = new java.util.LinkedHashMap<String, String>();
            text.visit((style, part) -> { if (!part.isBlank()) colours.put(part.strip(), (style.getColor() == null ? "" : style.getColor().serialize()) + style.isBold()); return java.util.Optional.empty(); }, Style.EMPTY);
            assertEquals(java.util.Map.of("회색", "#B0B0B0false", "설명", "#A2B9CFfalse", "강조", "#FFBD00false", "이어짐", "#A2B9CFfalse", "끝", "false"), colours);
        }
        assertEquals(java.util.List.of("§#A2B9CF첫 줄", "§#A2B9CF둘째 줄§r"), TooltipText.colorLines("§L첫 줄\n둘째 줄§r"));
    }
    @Test void numbersInitialsAndEllipsesDoNotEndASentence() {
        for (String text : java.util.List.of("1. 마음을 진정시키는 의식", "2020. 1. 14. 발표", "Ⅰ. 계획의 성격과 기본목표", "Mk. II 전차", "No. 5 공장", "리암 J. 콜린스", "워싱턴 D.C. 정부", "어쨌든... 우리는 모두 미국인이다", "잠깐… 다시", "안정도: +0.30%", "'프랑스의 NATO 탈퇴!' 사건 발생", "(최대 5회.) 그리고", "문장 끝.", "문장 끝. ", "첫 줄.\n둘째 줄.", "첫 줄. \n둘째 줄.", ". 앞이 빈 마침표")) assertEquals(text, Tooltips.sentences(text), text);
    }
    @Test void sentenceBreaksAreStableWhenAppliedTwice() {
        for (String text : java.util.List.of("첫 문장. 두 번째 문장! 세 번째?", "§Y안정도§!가 오릅니다.§! §G다음§! 문장입니다.", "1. 항목입니다. 2. 다음 항목입니다.", "It's raining. . Without")) assertEquals(Tooltips.sentences(text), Tooltips.sentences(Tooltips.sentences(text)), text);
        assertEquals("1. 항목입니다.\n2. 다음 항목입니다.", Tooltips.sentences("1. 항목입니다. 2. 다음 항목입니다."));
    }
    @Test void aParentheticalRemarkStaysWithItsSentence() {
        for (String text : java.util.List.of("완료 시간: 1일. (1일 남음)", "§Y완료됨§!. （참고）", "조건을 충족했습니다. [선택 가능]")) assertEquals(text, Tooltips.sentences(text), text);
        assertEquals("첫 문장입니다. (참고) 두 번째입니다.\n세 번째입니다.", Tooltips.sentences("첫 문장입니다. (참고) 두 번째입니다. 세 번째입니다."));
    }
    @Test void scrolledTooltipHitAreaIsThePaddedFrame() {
        var tip = new Tooltips.ScrolledTooltip(50, 60, 100, 40, 0, 0);
        assertTrue(tip.contains(50 - P, 60 - P));
        assertTrue(tip.contains(149 + P, 99 + P));
        assertTrue(tip.contains(100, 80));
        assertFalse(tip.contains(50 - P - 1, 80));
        assertFalse(tip.contains(100, 60 - P - 1));
        assertFalse(tip.contains(150 + P, 80));
        assertFalse(tip.contains(100, 100 + P));
    }
    @Test void operationWordsAreTheTooltipGreen() {
        assertEquals("[9f03]클릭[-]하여 군수 현황 보기", colours("클릭하여 군수 현황 보기"));
        assertEquals("[9f03]클릭[-]하여 펼치기", colours("§a클릭§r하여 펼치기"));
        assertEquals("[ff3232]이 대기열을 지우려면 [9f03]Shift + 우클릭[ff3232]하십시오", colours("§c이 대기열을 지우려면 Shift + 우클릭하십시오§r"));
        assertEquals("[9f03]Shift + 클릭[-]하면 [ffbd00]10[-]개 추가", colours("§eShift§r + §e클릭§r하면 §e10§r개 추가"));
        assertEquals("[9f03]좌클릭[-]: 배치\n[9f03]Ctrl+우클릭[-]: 취소\n[9f03]드래그[-]하여 옮기고 [9f03]더블 클릭[-]하여 닫기", colours("좌클릭: 배치\nCtrl+우클릭: 취소\n드래그하여 옮기고 더블 클릭하여 닫기"));
        assertEquals("[9f03]Shift를 길게 누르며 클릭[-]하십시오", colours("Shift를 길게 누르며 클릭하십시오"));
        assertEquals("[9f03]Shift[-]를 누르고 해군 훈련을 [9f03]클릭[-]하면", colours("Shift를 누르고 해군 훈련을 클릭하면"));
        for (String text : java.util.List.of("그는 링크를 클릭했다", "데드 드롭", "알렉산드롭스키", "조선소 작업을 추가합니다.")) assertEquals("[-]" + text, colours(text));
        assertEquals("[-]클릭하여 열기", colours(Tooltips.officerText("클릭하여 열기")));
    }
    private static String colours(String text) {
        return colours(Tooltips.styled(Component.literal(text), false));
    }
    private static String colours(Component text) {
        var result = new StringBuilder();
        var previous = new String[1];
        text.visit((style, part) -> {
            String color = style.getColor() == null ? "-" : Integer.toHexString(style.getColor().getValue());
            if (!color.equals(previous[0])) result.append('[').append(color).append(']');
            previous[0] = color;
            result.append(part);
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return result.toString();
    }
}
