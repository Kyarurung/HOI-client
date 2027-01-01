package dev.hoi.client.screen.decision;

import dev.hoi.protocol.country.*;
import dev.hoi.protocol.decision.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import java.util.*;

public final class DecisionScreenChecks {
    private static final List<String> CATEGORIES=List.of("국군 혁신","코로나19 대응","외교부","무역망 다각화");
    private static final List<String> NAMES=List.of("신형 6.8mm 소총 개발","워리어 플랫폼 도입","군단급 과학화 훈련 도입","K-2 전차 대량양산","드론 작전사령부 설치","전자전 능력 개선",
            "국내 제약회사 지원 확대","일본과 백신공동연구","전국 휴교령 한 달 연장","5인 이상 집합금지 연장","감염자 자택격리","집중관리병원 추가증설",
            "이북 식량 지원","평택 캠프험프리스 확장","한미연합훈련 실시","한일관계 개선 시도","NOJAPAN 운동 종료","한중관계 개선 시도",
            "일본 무역망 확대","호주 무역망 확대","인도 무역망 확대","동남아 무역망 확대","남미 무역망 확대","중동 무역망 확대");
    public static void run(ClientGameTestContext context, CountryHud hud) {
        var sent = new ArrayList<DecisionPayloads.Request>();
        var rows = new ArrayList<DecisionPayloads.Row>();
        for(int i=0;i<24;i++) rows.add(new DecisionPayloads.Row("fixture_"+i,"category_"+(i/6),CATEGORIES.get(i/6),
                "GFX_decision_icon_KOR_lee_army_innovation_icon",NAMES.get(i),
                i<6?"§Y군대개혁§! 변동치에 다음 효과가 추가됩니다:\n 사단 공격: §G+2.0%§!\n 사단 방어: §G+2.0%§!\n 돌파: §G+2.0%§!":"",
                "GFX_decision_icon_KOR_lee_army_descion_iocn_5_icon",50,i==1?720:0,i==1?"진행 중":"실행 가능",i!=1));
        var view = new DecisionPayloads.View("KOR",UUID.randomUUID().toString(),1,"",0,rows.size(),hud,rows);
        context.setScreen(() -> new DecisionScreen(view,sent::add));context.waitTicks(3);
        context.runOnClient(c -> {
            for(String path:List.of("decision/category","decision/row","decision/timer","decision/select","decision/icon/gfx_decision_icon_kor_lee_army_descion_iocn_5_icon"))
                if(c.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+path+".png")).isEmpty())throw new AssertionError("Missing decision art: "+path);
            var screen=(DecisionScreen)c.gui.screen();
            if(button(screen,"워리어 플랫폼 도입").active)throw new AssertionError("An active decision must not be clickable again");
            button(screen,"신형 6.8mm 소총 개발").onPress(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN,0,0));
            if(sent.size()!=1||sent.getFirst().action()!=DecisionPayloads.Action.TAKE||!sent.getFirst().id().equals("fixture_0"))throw new AssertionError("Decision must issue exactly one action");
            if(button(screen,"신형 6.8mm 소총 개발").active)throw new AssertionError("Pending action must lock repeated clicks");
            screen.update(DecisionPayloads.Response.of(screen.token(),new DecisionPayloads.View("KOR",view.session(),2,"결정 실행",0,rows.size(),hud,rows)));
        });
        context.getInput().setCursorPos(100,260);context.waitTicks(2);
        context.takeScreenshot("hoi-decisions-original-assets");
        dev.hoi.client.ResearchScreenTest.gui2Screenshot(context,"hoi-decisions-gui2");
        context.runOnClient(c -> {
            var screen=(DecisionScreen)c.gui.screen();
            button(screen,"국군 혁신").onPress(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN,0,0));
            screen.mouseScrolled(20,screen.height/2,0,-4);int scroll=screen.scrollOffset();
            screen.update(DecisionPayloads.Response.of(screen.token(),new DecisionPayloads.View("KOR",view.session(),3,"",0,rows.size(),hud,rows)));
            if(!screen.collapsed("category_0")||scroll!=screen.scrollOffset()||scroll==0)throw new AssertionError("Refresh must preserve fold and scroll");
        });
        context.getInput().resizeWindow(854,480);context.waitTicks(3);context.takeScreenshot("hoi-decisions-compact");
        context.runOnClient(c -> {
            var screen=(DecisionScreen)c.gui.screen();
            for(var child:screen.children())if(child instanceof Button b && (b.getX()<0||b.getY()<0||b.getRight()>screen.width||b.getBottom()>screen.height))throw new AssertionError("Decision control overflow");
            screen.update(new DecisionPayloads.Response(UUID.randomUUID().toString(),""));
            if(c.gui.screen()!=screen)throw new AssertionError("Unrelated response must not close the screen");
            screen.update(new DecisionPayloads.Response(screen.token(),""));
            if(c.gui.screen()!=null)throw new AssertionError("Revoked decisions must close");
        });
        context.getInput().resizeWindow(1600,1000);context.waitTicks(3);
        DecisionScreenInteractionTest.run(context,hud);
        DecisionPanelTest.run(context,hud);
        DecisionPanelWindowsTest.run(context,hud);
        DecisionScreenTargetTest.run(context,hud);
        DecisionScreenStateTest.run(context,hud);
        DecisionRowAlignmentTest.run(context,hud);
        DecisionPicturedCategoryTest.run(context,hud);
        DecisionScreenSourceTest.run(context);
        DecisionNamelessTest.run(context);
        DecisionFinalNukesTest.run(context);
        DecisionMarketNamesTest.run(context);
    }
    private static Button button(DecisionScreen screen,String name) {
        return (Button)screen.children().stream().filter(c -> c instanceof Button b && b.getMessage().getString().equals(name)).findFirst().orElseThrow();
    }
}
