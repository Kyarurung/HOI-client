package dev.hoi.client.screen.decision;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiStoryAssets;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.decision.DecisionPayloads;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class DecisionScreenTargetTest {
    private DecisionScreenTargetTest() {}
    public static void run(ClientGameTestContext context, CountryHud hud) {
        var sent=new ArrayList<DecisionPayloads.Request>();
        String session=UUID.randomUUID().toString();
        var country=new DecisionPayloads.Target("country","KOR","대한민국","KOR_chousen_tag_communism");
        var state=new DecisionPayloads.Target("state","1","수도권","");
        var rows=List.of(row("synthetic@c:KOR",country,true,0),row("synthetic@s:1",state,true,0),
                row("active@s:1",state,false,48));
        int scale=context.computeOnClient(client->client.options.guiScale().get());
        var sounds=new ArrayList<String>();
        net.minecraft.client.sounds.SoundEventListener listener=(sound,event,range)->{
            if(sound.getIdentifier().getPath().equals("ui.decision.take"))sounds.add("take");
        };
        context.runOnClient(client->client.getSoundManager().addListener(listener));
        try {
            context.getInput().resizeWindow(2560,1440);
            context.runOnClient(client->client.options.guiScale().set(2));
            context.setScreen(()->new DecisionScreen(view(session,1,hud,rows),sent::add));
            context.waitTicks(3);
            context.runOnClient(client->{
                String mapped=UiStoryAssets.flag("KOR",country.flag());
                if(!mapped.startsWith("story/flags/kor/") || UiAssets.imageHeight(mapped,20)<=0)
                    throw new AssertionError("Exact server cosmetic flag must resolve to the external original asset");
                if(!UiStoryAssets.flag("KOR","unregistered").equals("country/kor/flag"))
                    throw new AssertionError("Missing flags must retain the country's default flag");
                var screen=(DecisionScreen)client.gui.screen();
                if(button(screen,rows.get(2)).active)throw new AssertionError("An active target mission must stay disabled");
            });
            context.takeScreenshot("hoi-decisions-targets-synthetic-gui2");
            int[] point=context.computeOnClient(client->point(button((DecisionScreen)client.gui.screen(),rows.getFirst())));
            context.getInput().setCursorPos(point[0]*2,point[1]*2);
            context.waitTicks(2);
            context.takeScreenshot("hoi-decisions-targets-synthetic-tooltip-gui2");
            context.getInput().resizeWindow(1280,720);context.waitTicks(3);
            context.takeScreenshot("hoi-decisions-targets-synthetic-compact-gui2");
            context.getInput().resizeWindow(2560,1440);context.waitTicks(3);
            context.runOnClient(client->{
                var screen=(DecisionScreen)client.gui.screen();
                screen.mouseClicked(click(point,InputConstants.MOUSE_BUTTON_RIGHT),false);
                screen.mouseDragged(click(point,InputConstants.MOUSE_BUTTON_LEFT),4,4);
                if(!sent.isEmpty())throw new AssertionError("Right click and dragging must not execute a target decision");
                screen.mouseClicked(click(point,InputConstants.MOUSE_BUTTON_LEFT),false);
                screen.mouseClicked(click(point,InputConstants.MOUSE_BUTTON_LEFT),true);
                if(sent.size()!=1 || !sent.getFirst().id().equals("synthetic@c:KOR") || sounds.size()!=1)
                    throw new AssertionError("Country TAKE must preserve the full row ID and lock duplicate input/sound: requests="+sent+", sounds="+sounds+", pending="+screen.pending());
                screen.update(DecisionPayloads.Response.of(screen.token(),view(session,1,hud,rows)));
                if(!screen.pending())throw new AssertionError("An equal revision must retain the action lock");
                screen.update(DecisionPayloads.Response.of(screen.token(),view(session,2,hud,rows.subList(1,3))));
                if(screen.pending() || screen.rowCount()!=2)throw new AssertionError("Removed targets must disappear after an authoritative revision");
                screen.mouseClicked(click(point(button(screen,rows.get(1))),InputConstants.MOUSE_BUTTON_LEFT),false);
                if(sent.size()!=2 || !sent.getLast().id().equals("synthetic@s:1") || sent.getLast().revision()!=2)
                    throw new AssertionError("State TAKE must preserve the full row ID and current revision");
                screen.update(DecisionPayloads.Response.of(screen.token(),view(session,3,hud,List.of(rows.get(2)))));
                if(screen.pending() || button(screen,rows.get(2)).active)throw new AssertionError("An active mission must remain authoritative");
            });
            context.getInput().resizeWindow(1280,720);context.waitTicks(3);
            context.takeScreenshot("hoi-decisions-targets-synthetic-active-compact-gui2");
            context.runOnClient(client->{
                var screen=(DecisionScreen)client.gui.screen();
                for(var child:screen.children())if(child instanceof Button button && (button.getX()<0 || button.getY()<0 || button.getRight()>screen.width || button.getBottom()>screen.height))
                    throw new AssertionError("Target controls must stay in the viewport");
                screen.update(DecisionPayloads.Response.of(screen.token(),view(session,4,hud,List.of())));
                if(screen.rowCount()!=0)throw new AssertionError("Expired targets must disappear");
                screen.update(DecisionPayloads.Response.of(UUID.randomUUID().toString(),view(session,5,hud,rows)));
                if(screen.rowCount()!=0)throw new AssertionError("Unrelated responses must not restore targets");
                screen.update(new DecisionPayloads.Response(screen.token(),""));
                if(client.gui.screen()!=null)throw new AssertionError("Revocation must close the private screen");
            });
        } finally {
            context.runOnClient(client->{client.getSoundManager().removeListener(listener);client.options.guiScale().set(scale);});
            context.getInput().resizeWindow(1600,1000);context.waitTicks(3);
        }
    }
    private static DecisionPayloads.Row row(String id,DecisionPayloads.Target target,boolean enabled,long hours) {
        return new DecisionPayloads.Row(id,"targets","외교부","",id.startsWith("active")?"평택 캠프험프리스 확장":"한미연합훈련 실시","미국과 함께 한미연합훈련을 실시할 것입니다. 북한이 이를 불쾌하게 여기겠지만, 언제 우리가 그런 걸 신경 썼습니까?","",50.0,hours,
                enabled?"":"진행 중",enabled,"50","",enabled?"READY":"ACTIVE",hours==0?null:48L,target,List.of(1));
    }
    private static DecisionPayloads.View view(String session,long revision,CountryHud hud,List<DecisionPayloads.Row> rows) {
        return new DecisionPayloads.View("KOR",session,revision,"",0,rows.size(),hud,rows);
    }
    private static Button button(DecisionScreen screen,DecisionPayloads.Row row) {
        return (Button)screen.children().stream().filter(child->child instanceof Button button && button.getMessage().getString().equals(DecisionScreen.rowName(row))).findFirst().orElseThrow();
    }
    private static int[] point(Button button) { return new int[]{button.getX()+button.getWidth()/2,button.getY()+button.getHeight()/2}; }
    private static MouseButtonEvent click(int[] point,int button) { return new MouseButtonEvent(point[0],point[1],new MouseButtonInfo(button,0)); }
}
