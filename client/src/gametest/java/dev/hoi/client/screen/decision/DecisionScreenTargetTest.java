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
        var country=new DecisionPayloads.Target("country","VIN","베트남 사회주의 공화국","VIN_communist");
        var state=new DecisionPayloads.Target("state","1409","부산","");
        var expansion=new DecisionPayloads.Target("state","1041","경기도","");
        var rows=List.of(row("synthetic@c:VIN",country,true,0),row("synthetic@s:1409",state,true,0),
                row("active@s:1041",expansion,false,48));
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
                String mapped=UiStoryAssets.flag("VIN",country.flag());
                if(!mapped.startsWith("story/flags/vin/") || UiAssets.imageHeight(mapped,20)<=0)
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
                if(sent.size()!=1 || !sent.getFirst().id().equals("synthetic@c:VIN") || sounds.size()!=1)
                    throw new AssertionError("Country TAKE must preserve the full row ID and lock duplicate input/sound: requests="+sent+", sounds="+sounds+", pending="+screen.pending());
                screen.update(DecisionPayloads.Response.of(screen.token(),view(session,1,hud,rows)));
                if(!screen.pending())throw new AssertionError("An equal revision must retain the action lock");
                screen.update(DecisionPayloads.Response.of(screen.token(),view(session,2,hud,rows.subList(1,3))));
                if(screen.pending() || screen.rowCount()!=2)throw new AssertionError("Removed targets must disappear after an authoritative revision");
                screen.mouseClicked(click(point(button(screen,rows.get(1))),InputConstants.MOUSE_BUTTON_LEFT),false);
                if(sent.size()!=2 || !sent.getLast().id().equals("synthetic@s:1409") || sent.getLast().revision()!=2)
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
        String[] source=switch(id) {
            case "synthetic@c:VIN" -> new String[]{"KOR_asian_cold_war_category","아시아의 균형자","§OPDTO§!: §Y베트남 사회주의 공화국§!에 영향력 지원","","20","GFX_decision_KOR_pdto_icon"};
            case "synthetic@s:1409" -> new String[]{"KOR_korea_lee_delete","남아 있는 과업들","현대로템-미쓰비시 협력사업","","50","GFX_decision_generic_plant_tank"};
            default -> new String[]{"KOR_foreign_office_category","외교부","평택 캠프험프리스 확장","경기도 평택시 팽성읍 일대에 위치한 주한미군의 육군 기지입니다. 20세기의 용산기지로부터 주한미군 총본산 포지션을 이어받았으며, 한미동맹의 증진을 위해 우리는 이 시설을 확장 할 것입니다.","60","GFX_decision_icon_KOR_foreign_office_usa_icon"};
        };
        return new DecisionPayloads.Row(id,source[0],source[1],"",source[2],source[3],source[5],Double.valueOf(source[4]),hours,
                enabled?"":"진행 중",enabled,source[4],"",enabled?"READY":"ACTIVE",hours==0?null:336L,target,
                target.kind().equals("state")?List.of(Integer.valueOf(target.id())):List.of());
    }
    private static DecisionPayloads.View view(String session,long revision,CountryHud hud,List<DecisionPayloads.Row> rows) {
        return new DecisionPayloads.View("KOR",session,revision,"",0,rows.size(),hud,rows);
    }
    private static Button button(DecisionScreen screen,DecisionPayloads.Row row) {
        String label=new DecisionText().component(DecisionScreen.rowName(row)).getString();
        return (Button)screen.children().stream().filter(child->child instanceof Button button && button.getMessage().getString().equals(label)).findFirst().orElseThrow();
    }
    private static int[] point(Button button) { return new int[]{button.getX()+button.getWidth()/2,button.getY()+button.getHeight()/2}; }
    private static MouseButtonEvent click(int[] point,int button) { return new MouseButtonEvent(point[0],point[1],new MouseButtonInfo(button,0)); }
}
