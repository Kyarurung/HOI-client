package dev.hoi.client.screen.decision;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.country.*;
import dev.hoi.protocol.decision.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Style;

public final class DecisionScreenInteractionTest {
    private DecisionScreenInteractionTest() {}
    public static void run(ClientGameTestContext context,CountryHud hud) {
        var sounds=new ArrayList<String>();
        net.minecraft.client.sounds.SoundEventListener listener=(sound,event,range)->{
            if(sound.getIdentifier().getPath().startsWith("ui.decision."))sounds.add(sound.getIdentifier().getPath());
        };
        context.runOnClient(client->client.getSoundManager().addListener(listener));
        try {
            var sent=new ArrayList<DecisionPayloads.Request>();
            String session=UUID.randomUUID().toString();
            var rows=List.of(
                    new DecisionPayloads.Row("ready","decisions","코로나19 대응","","집중관리병원 추가증설","병상과 음압시설을 확충하고 생활치료센터를 추가 설치하여 의료 대응 역량을 강화합니다.","",50,0,"실행 가능",true,"50","","READY",null),
                    new DecisionPayloads.Row("cooldown","decisions","코로나19 대응","","국내 제약회사 지원 확대","SK바이오사이언스, 셀트리온, GC녹십자, 삼성바이오로직스 등 국내 제약, 바이오 기업에 대한 연구개발과 생산시설 투자를 확대하여 백신과 치료제의 국산화를 추진합니다.","",50,24,"재사용 대기",false,"50","","COOLDOWN",48L));
            var categories=List.of(new DecisionPayloads.Category("empty","국군 혁신","시간이 얼마 없습니다. 얼마 남지 않는 시간안에 우리는 적들에 대항하고 오히려 반격할 수 있을 역량을 확보해야만 합니다.\n\n§9모든 것은 대한의 존속을 위하여!§!","","","",true),
                    new DecisionPayloads.Category("decisions","코로나19 대응","","","","",false));
            var initial=new DecisionPayloads.View("KOR",session,1,"",0,2,hud,rows,categories,1);
            int scale=context.computeOnClient(client->client.options.guiScale().get());
            context.getInput().resizeWindow(2560,1440);context.runOnClient(client->client.options.guiScale().set(2));
            context.setScreen(()->new DecisionScreen(initial,sent::add));context.waitTicks(3);
            context.runOnClient(client->{
                var screen=(DecisionScreen)client.gui.screen();
                if(button(screen,"국군 혁신")==null)throw new AssertionError("Independent empty category is required");
                var text=new DecisionText();
                var lines=text.rows("§Y첫 줄\n둘째 줄§!\n---\n수량: 0.00\n£unregistered_decision_fixture");
                var colors=new ArrayList<Integer>();
                lines.get(1).visit((style,part)->{if(!part.isEmpty())colors.add(style.getColor()==null?-1:style.getColor().getValue());return Optional.empty();},Style.EMPTY);
                if(colors.isEmpty() || colors.stream().anyMatch(color->color!=Tooltips.GOLD))throw new AssertionError("Source color must survive a newline");
                if(!lines.get(2).getString().isEmpty() || !lines.get(3).getString().equals("수량: 0.00")
                        || !lines.get(4).getString().isEmpty())throw new AssertionError("Source separators and precision must survive while unknown icons stay hidden");
                screen.update(DecisionPayloads.Response.of(screen.token(),new DecisionPayloads.View("KOR",session,2,"",0,2,hud,List.of(),categories,2)));
                if(screen.rowCount()!=2 || button(screen,"집중관리병원 추가증설").active || sent.size()!=1 || sent.getFirst().page()!=1)
                    throw new AssertionError("A partial snapshot must retain old rows and lock actions");
                screen.update(DecisionPayloads.Response.of(screen.token(),new DecisionPayloads.View("KOR",session,2,"",1,2,hud,rows,List.of(),2)));
                if(!button(screen,"집중관리병원 추가증설").active)throw new AssertionError("The complete snapshot must unlock actions");
            });
            var point=context.computeOnClient(client->{var button=button((DecisionScreen)client.gui.screen(),"집중관리병원 추가증설");return new int[]{button.getX()+button.getWidth()/2,button.getY()+button.getHeight()/2};});
            context.getInput().setCursorPos(point[0]*2,point[1]*2);context.waitTicks(2);context.takeScreenshot("hoi-decisions-authoritative-pages-gui2");
            context.runOnClient(client->{
                var screen=(DecisionScreen)client.gui.screen();
                screen.mouseClicked(click(point,InputConstants.MOUSE_BUTTON_RIGHT),false);
                if(sent.size()!=1)throw new AssertionError("Right click must not take a decision");
                screen.mouseClicked(click(point,InputConstants.MOUSE_BUTTON_LEFT),false);
                screen.mouseClicked(click(point,InputConstants.MOUSE_BUTTON_LEFT),true);
                if(sent.size()!=2 || !sent.getLast().id().equals("ready") || sent.getLast().revision()!=2 || !screen.pending()
                        || sounds.stream().filter(id->id.equals("ui.decision.take")).count()!=1)
                    throw new AssertionError("Repeated clicks must issue one authoritative TAKE");
                screen.update(DecisionPayloads.Response.of(screen.token(),new DecisionPayloads.View("KOR",session,2,"",0,2,hud,rows,categories,1)));
                if(!screen.pending() || button(screen,"집중관리병원 추가증설").active)throw new AssertionError("Equal revision must not unlock a pending action");
                screen.update(DecisionPayloads.Response.of(screen.token(),new DecisionPayloads.View("KOR",session,3,"",0,2,hud,rows,categories,1)));
                if(screen.pending() || !button(screen,"집중관리병원 추가증설").active || button(screen,"국내 제약회사 지원 확대").active
                        || sounds.size()!=1)
                    throw new AssertionError("Only authoritative available rows may be taken");
            });
            context.getInput().resizeWindow(1280,720);context.waitTicks(3);context.takeScreenshot("hoi-decisions-authoritative-pages-compact-gui2");
            context.runOnClient(client->{
                var screen=(DecisionScreen)client.gui.screen();
                for(var child:screen.children())if(child instanceof Button button && (button.getX()<0 || button.getY()<0 || button.getRight()>screen.width || button.getBottom()>screen.height))
                    throw new AssertionError("Decision controls must stay in the viewport");
                screen.onClose();client.options.guiScale().set(scale);
            });
            context.getInput().resizeWindow(1600,1000);context.waitTicks(2);
            legacy(context,hud);
        } finally {context.runOnClient(client->client.getSoundManager().removeListener(listener));}
    }
    private static void legacy(ClientGameTestContext context,CountryHud hud) {
        var sent=new ArrayList<DecisionPayloads.Request>();
        String session=UUID.randomUUID().toString();
        var row=new DecisionPayloads.Row("legacy","legacy_category","외교부","","한미연합훈련 실시","","",25,0,"실행 가능",true);
        context.setScreen(()->new DecisionScreen(null,sent::add));context.waitTicks(2);
        context.runOnClient(client->{
            var screen=(DecisionScreen)client.gui.screen();
            screen.update(legacyPacket(screen.token(),new DecisionPayloads.View("KOR",session,7,"",0,49,hud,List.of(row))));
            var next=button(screen,"→");
            String oldToken=screen.token();
            screen.mouseClicked(click(new int[]{next.getX()+next.getWidth()/2,next.getY()+next.getHeight()/2},InputConstants.MOUSE_BUTTON_LEFT),false);
            if(sent.size()!=1 || sent.getLast().page()!=1 || oldToken.equals(screen.token()))throw new AssertionError("Legacy pages require a fresh response token");
            screen.update(new DecisionPayloads.Response(oldToken,""));
            if(client.gui.screen()!=screen)throw new AssertionError("A delayed legacy token must not revoke the current page");
            screen.update(legacyPacket(screen.token(),new DecisionPayloads.View("KOR",session,8,"",1,49,hud,List.of(row))));
            var take=button(screen,"한미연합훈련 실시");
            oldToken=screen.token();
            screen.mouseClicked(click(new int[]{take.getX()+take.getWidth()/2,take.getY()+take.getHeight()/2},InputConstants.MOUSE_BUTTON_LEFT),false);
            if(sent.size()!=2 || !screen.pending() || oldToken.equals(screen.token()))throw new AssertionError("Legacy TAKE must rotate its response token");
            screen.update(legacyPacket(screen.token(),new DecisionPayloads.View("KOR",UUID.randomUUID().toString(),0,"",0,1,hud,List.of(row))));
            if(screen.pending() || screen.rowCount()!=1 || !button(screen,"한미연합훈련 실시").active)throw new AssertionError("A correlated legacy TAKE reply may reset its session");
            screen.update(new DecisionPayloads.Response(oldToken,""));
            if(client.gui.screen()!=screen)throw new AssertionError("Previous legacy action replies must stay rejected");
            screen.onClose();
        });
    }
    private static DecisionPayloads.Response legacyPacket(String token,DecisionPayloads.View view) {
        var json=com.google.gson.JsonParser.parseString(DecisionPayloads.Response.of(token,view).json()).getAsJsonObject();
        json.remove("pageCount");json.remove("categories");
        return new DecisionPayloads.Response(token,json.toString());
    }
    private static MouseButtonEvent click(int[] point,int button) {
        return new MouseButtonEvent(point[0],point[1],new MouseButtonInfo(button,0));
    }
    private static Button button(DecisionScreen screen,String name) {
        return screen.children().stream().filter(child->child instanceof Button button && button.getMessage().getString().equals(name))
                .map(child->(Button)child).findFirst().orElseThrow();
    }
}
