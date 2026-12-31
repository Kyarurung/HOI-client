package dev.hoi.client.screen.focus;

import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.focus.FocusPayloads;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.ProtocolTooltip;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public final class FocusHoverTest {
    private FocusHoverTest() {}
    public static void run(ClientGameTestContext game) {
        var node=new FocusPayloads.Node("hover-test","북방 외교","신군부 출신의 '보통 사람' 노태우 대통령은 보수주의 정권임에도 불구하고 북방정책을 통해 공산권 국가들과의 국교 수립을 추진했습니다. 노태우는 1990년 한소수교를 맺으며 소비에트 연방의 마지막 지도자 미하일 고르바초프와 만났고, 1992년에는 한중수교와 함께 중화인민공화국 주석 양상쿤과 정상회담을 가졌습니다.\n\n한편 분단 이후 1971년 박정희 정부 시절 첫 남북 간 접촉 이래 대한민국과 조선민주주의인민공화국 정부는 여러 차례 만나왔습니다. 특히 문재인 정부는 2018년 3번의 남북정상회담과 2019년 미합중국의 도널드 트럼프 대통령까지 함께한 남북미정상회동 등 다른 정부들과 비교해도 특히 김정은과 많이 만났습니다.\n\n대한민국 국군에 있어서 북한은 주적이고, 중국은 주적을 도운 또 하나의 적이지만, 대한민국 정부에 있어 북한은 대화의 상대이고, 중국은 외교의 상대입니다. 우리는 그들과 더욱 더 많은 대화를 나눌 것입니다.","GFX_KOR_northern_diplomacy",0,0,List.of(),List.of(),"선택 가능",0,true);
        var requirement=new FocusPayloads.DetailLine("§R다음이 모두 참이어야 함§!",0,FocusPayloads.Assessment.UNMET,"test/requirement",true);
        var reward=new FocusPayloads.DetailLine("정치력 획득: §G+50§!.",0,FocusPayloads.Assessment.MET,"test/reward",true);
        var requirements=List.of(requirement,new FocusPayloads.DetailLine("§G침략 전쟁 중이 아님§!",1,FocusPayloads.Assessment.MET,"test/met",true),new FocusPayloads.DetailLine("강대국과 전쟁 중이 아님",0,FocusPayloads.Assessment.NOT_EVALUATED,"test/info",true));
        var detail=new FocusPayloads.Detail(node.id(),node.name(),node.description(),504,0,0,0,0,"test/hover",1,requirements,List.of(reward),true,"",false);
        var view=new FocusPayloads.View("KOR","대한민국","test-tree",UUID.randomUUID().toString(),1,"",CountryHud.UNKNOWN,List.of(node),false,detail,null);
        for(int width:new int[]{2560,1280}) {
            game.getInput().resizeWindow(width,width*9/16);game.runOnClient(c->c.options.guiScale().set(2));
            var requests=new ArrayList<FocusPayloads.Request>();
            var screen=game.computeOnClient(c->new FocusScreen(view,requests::add));game.setScreen(()->screen);
            game.runOnClient(c->{
                screen.update(FocusPayloads.Response.of(screen.token(),view));
                assertTooltip(screen,node,"완료 시간: §H21§!일",c.font);
            });
            int[] point=game.computeOnClient(c->screen.nodeBounds(node.id()));
            game.getInput().setCursorPos(0,0);game.waitTicks(2);
            game.getInput().setCursorPos((point[0]+point[2]/2)*2,(point[1]+point[3]/2)*2);game.waitTicks(1);
            long shown=net.minecraft.util.Util.getMillis();game.waitTicks(2);
            game.runOnClient(c->{if(!screen.hoverText().equals(TooltipDelay.summary(screen.hoverTooltip(node)))||screen.hoverText().contains("클릭"))throw new AssertionError("The first focus hover shows only the source summary without the separator or click lines: "+screen.hoverText());});
            game.takeScreenshot("hoi-focus-hover-source-before-"+width+"-gui2");
            game.waitFor(c->screen.hoverText().contains("클릭"));
            long delayed=net.minecraft.util.Util.getMillis()-shown;
            if(delayed<TooltipDelay.DELAY-120||delayed>TooltipDelay.DELAY+1500)throw new AssertionError("The separator and click line follow NGraphics.TOOLTIP_DELAYED_DELAY: "+delayed+"ms");
            game.runOnClient(c->{if(!screen.hoverText().equals(TooltipDelay.full(screen.hoverTooltip(node)))||screen.hoverText().contains("Ctrl"))throw new AssertionError("After the delay the hover adds only the separator and CLICK_DETAILS_CLICK: "+screen.hoverText());});
            game.takeScreenshot("hoi-focus-hover-source-delayed-"+width+"-gui2");
            var active=new FocusPayloads.Node(node.id(),node.name(),node.description(),node.icon(),node.x(),node.y(),node.parents(),node.exclusive(),"진행 중",240,node.enabled());
            var activeDetail=new FocusPayloads.Detail(detail.id(),detail.name(),detail.description(),504,264,0,0,0,detail.source(),detail.line(),detail.requirements(),detail.rewards(),false,"",false);
            var activeView=new FocusPayloads.View(view.country(),view.name(),view.tree(),view.session(),2,"",view.hud(),List.of(active),false,activeDetail,null);
            game.runOnClient(c->{screen.update(FocusPayloads.Response.of(screen.token(),activeView));assertTooltip(screen,active,"완료 시간: §H21§!일 (§H10§!일 남음)",c.font);});
            if(!FocusDetail.daysLeft(228).equals("10")||!FocusDetail.days(516).equals("22")||!FocusDetail.daysLeft(0).equals("0"))throw new AssertionError("Focus day counts are shown as whole days");
            game.waitTicks(3);game.takeScreenshot("hoi-focus-hover-source-inprogress-"+width+"-gui2");
            var completeNode=new FocusPayloads.Node(node.id(),node.name(),node.description(),node.icon(),node.x(),node.y(),node.parents(),node.exclusive(),"완료",240,false);
            var completeView=new FocusPayloads.View(view.country(),view.name(),view.tree(),view.session(),3,"",view.hud(),List.of(completeNode),false,detail,null);
            game.runOnClient(c->{screen.update(FocusPayloads.Response.of(screen.token(),completeView));assertTooltip(screen,completeNode,"§G완료됨§!",c.font);});
            var completeDetail=new FocusPayloads.Detail(detail.id(),detail.name(),detail.description(),504,504,0,0,0,detail.source(),detail.line(),detail.requirements(),detail.rewards(),false,"",true);
            var detailCompleteView=new FocusPayloads.View(view.country(),view.name(),view.tree(),view.session(),4,"",view.hud(),List.of(active),false,completeDetail,null);
            game.runOnClient(c->{screen.update(FocusPayloads.Response.of(screen.token(),detailCompleteView));assertTooltip(screen,active,"완료 시간: §H21§!일 (§H10§!일 남음)",c.font);});
            var zeroDetail=new FocusPayloads.Detail(detail.id(),detail.name(),detail.description(),0,0,0,0,0,detail.source(),detail.line(),detail.requirements(),detail.rewards(),true,"",false);
            var zeroView=new FocusPayloads.View(view.country(),view.name(),view.tree(),view.session(),5,"",view.hud(),List.of(node),false,zeroDetail,null);
            game.runOnClient(c->{screen.update(FocusPayloads.Response.of(screen.token(),zeroView));assertTooltip(screen,node,"완료 시간: §H0§!일",c.font);});
            game.runOnClient(c->{
                var next=new FocusPayloads.View(view.country(),view.name(),view.tree(),view.session(),6,"",view.hud(),List.of(active),false);
                screen.update(FocusPayloads.Response.of(screen.token(),next));
                String expected=ProtocolTooltip.delayed("§Y"+active.name()+"§!","\n§!--------------\n","§G클릭§!하여 세부 사항 보기");
                if(!screen.hoverTooltip(active).equals(expected))throw new AssertionError("A new revision must remove all cached status, requirements and rewards until authoritative details arrive");
            });
            game.waitTicks(23);
            if(requests.stream().noneMatch(r->r.action()==FocusPayloads.Action.REFRESH&&r.id().equals(node.id())&&r.revision()==6))throw new AssertionError("Hover must request authoritative details at the current revision without selecting the node");
            game.runOnClient(c->{if(!screen.selectedId().isEmpty())throw new AssertionError("Hover must not open the detail window");});
            game.runOnClient(c->{
                int[] b=screen.nodeBounds(node.id());
                var event=new net.minecraft.client.input.MouseButtonEvent(b[0]+b[2]/2.,b[1]+b[3]/2.,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));
                screen.mouseClicked(event,false);screen.mouseReleased(event);
                if(!screen.selectedId().equals(node.id()))throw new AssertionError("Clicking the focus opens its detail window");
                String open=screen.hoverTooltip(active);
                if(!open.endsWith("\n§G클릭§!하여 세부 사항 보기\n§GCtrl+클릭§!하여 다른 창을 열어 놓은 채로 세부 사항 보기")||TooltipDelay.summary(open).contains("Ctrl"))throw new AssertionError("With a focus detail window open the delayed part adds CLICK_DETAILS_CTRL after CLICK_DETAILS_CLICK: "+open);
                if(!screen.refreshTarget().equals(node.id()))throw new AssertionError("The periodic refresh keeps the open detail's focus");
                screen.update(FocusPayloads.Response.of(screen.token(),new FocusPayloads.View(view.country(),view.name(),view.tree(),view.session(),7,"",view.hud(),List.of(active),false,activeDetail,null)));
            });
            boolean covered=game.computeOnClient(c->{int[] panel=screen.detailBounds();int mx=point[0]+point[2]/2,my=point[1]+point[3]/2;return mx>=panel[0]&&my>=panel[1]&&mx<panel[0]+panel[2]&&my<panel[1]+panel[3];});
            if(covered)game.waitTicks(3);else game.waitFor(c->screen.hoverText().contains("Ctrl"));
            game.runOnClient(c->{
                String expected=covered?"":TooltipDelay.full(screen.hoverTooltip(active));
                if(!screen.hoverText().equals(expected)||!covered&&!screen.hoverText().contains("완료 시간"))throw new AssertionError("With the detail window open the hover keeps its status and effects, then the separator, click and Ctrl lines (covered="+covered+"): "+screen.hoverText());
            });
            game.takeScreenshot("hoi-focus-hover-detail-open-"+width+"-gui2");
            game.runOnClient(c->{
                var close=new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE,0,0);screen.keyPressed(close);
                if(!screen.selectedId().isEmpty())throw new AssertionError("Escape closes the detail window");
            });
            game.waitTicks(2);
            game.runOnClient(c->{if(!screen.refreshTarget().equals(node.id()))throw new AssertionError("Without a detail window the periodic refresh asks for the hovered focus so its tooltip details are not dropped: "+screen.refreshTarget());});
            game.getInput().setCursorPos(0,0);game.waitTicks(2);
            game.runOnClient(c->{if(!screen.refreshTarget().isEmpty()||!screen.hoverText().isEmpty())throw new AssertionError("Leaving the focus clears the hover refresh target");});
        }
    }
    private static void assertTooltip(FocusScreen screen,FocusPayloads.Node node,String status,net.minecraft.client.gui.Font font) {
        if(!UiCommandLabels.text("SEPARATION_LINE", "--------------\n").equals("--------------\n"))throw new AssertionError("The source label must retain exactly fourteen dashes and its trailing newline");
        String summary="§Y"+node.name()+"§!\n\n"+status+"\n\n§R다음이 모두 참이어야 함§!\n  §G침략 전쟁 중이 아님§!\n강대국과 전쟁 중이 아님\n\n§H효과§!:\n정치력 획득: §G+50§!.";
        String expected=ProtocolTooltip.delayed(summary,"\n§!--------------\n","§G클릭§!하여 세부 사항 보기");
        String actual=screen.hoverTooltip(node);
        if(!actual.equals(expected)||!TooltipDelay.summary(actual).equals(summary))throw new AssertionError("Focus hover must retain the exact source status, paragraphs and effect header first, then delay the separator and click instructions: "+actual);
        var rows=Tooltips.tooltipLines(font,TooltipDelay.full(actual),screen.width);
        var visible=rows.stream().map(FocusHoverTest::visible).toList();
        int reward=visible.indexOf("정치력 획득: +50."),header=visible.indexOf("효과:");
        if(reward<1||!visible.get(reward+1).isEmpty()||!visible.get(reward+2).startsWith("클릭하여")||visible.contains("--------------"))throw new AssertionError("The source separator line renders as one blank line between the last reward and the click instructions");
        rows.get(header).accept((i,s,c)->{int color=s.getColor()==null?0xFFFFFF:s.getColor().getValue();if(color!=(c==':'?0xFFFFFF:Tooltips.GOLD))throw new AssertionError("Only the source effect label is highlighted; its colon is white");return true;});
    }
    private static String visible(net.minecraft.util.FormattedCharSequence row) {
        var text=new StringBuilder();row.accept((i,s,c)->{text.appendCodePoint(c);return true;});return text.toString();
    }
}
