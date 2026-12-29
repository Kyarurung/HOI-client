package dev.hoi.client.screen.industry;

import dev.hoi.client.ResearchScreenTest;
import dev.hoi.protocol.industry.*;
import dev.hoi.protocol.menu.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import java.util.*;

public final class IndustryNavalDeploymentTest {
    public static void run(ClientGameTestContext context) {
        try(var in=IndustryNavalDeploymentTest.class.getResourceAsStream("/industry-fixture.json")) {
            run(context,new IndustryPayloads.Response(new String(Objects.requireNonNull(in).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)).view());
        } catch(java.io.IOException e) {throw new java.io.UncheckedIOException(e);}
    }
    public static void run(ClientGameTestContext context,IndustryView fixture) {
        var gson=new com.google.gson.Gson();
        var json=gson.toJsonTree(fixture).getAsJsonObject();
        var ship=fixture.equipment().stream().filter(e->e.naval()&&!e.id().contains("convoy")).findFirst().orElseThrow();
        for(var item:json.getAsJsonArray("equipment"))if(item.getAsJsonObject().get("id").getAsString().equals(ship.id()))item.getAsJsonObject().addProperty("stockpile",2);
        var destinations=new TreeMap<String,String>();
        String navalLine="hoi:test/naval-production";
        json.getAsJsonArray("lines").add(gson.toJsonTree(new IndustryView.Line(navalLine,ship.id(),1,10,.5,0,1,0)));
        destinations.put(navalLine,"");
        json.add("navalDeployment",gson.toJsonTree(new IndustryView.NavalDeployment(List.of(
                new IndustryView.Choice("busan","부산",""),new IndustryView.Choice("jinhae","진해","")),Map.of(navalLine,"PRODUCTION_CAN_NOT_DEPLOY_MANPOWER"),destinations,List.of(new IndustryView.NavalTarget("fleet/test","대한민국 함대","busan",0,14,0x3f78c0),new IndustryView.NavalTarget("busan","부산","busan",5,null,null),new IndustryView.NavalTarget("jinhae","진해","jinhae",3,null,null)))));
        json.getAsJsonObject("economy").addProperty("manpower",99);
        json.getAsJsonObject("hud").getAsJsonObject("national").addProperty("manpower",99);
        var requests=new ArrayList<IndustryPayloads.Request>();
        context.setScreen(()->new IndustryScreen(MenuTab.PRODUCTION,fixture.session(),gson.fromJson(json,IndustryView.class),requests::add));
        context.runOnClient(client->{
            var screen=(IndustryScreen)client.gui.screen();
            if(screen.children().stream().anyMatch(w->w instanceof Button b&&b.getMessage().getString().contains("완성 함선")))throw new AssertionError("Completed ships stay on the production line");
            var view=gson.fromJson(json,IndustryView.class);
            var line=view.lines().stream().filter(l->l.id().equals(navalLine)).findFirst().orElseThrow();
            if(line.progress()!=1||line.daily()!=0)throw new AssertionError("Pending hull retains full gauge and suspends construction");
            String tip=IndustryProductionTooltips.navalWaiting(view,line);
            if(!tip.equals(dev.hoi.client.ui.industry.IndustryEquipmentDesigns.tooltip("PRODUCTION_CAN_NOT_DEPLOY")+"\n"+dev.hoi.client.ui.industry.IndustryEquipmentDesigns.tooltip("PRODUCTION_CAN_NOT_DEPLOY_MANPOWER"))||!tip.contains("인력 부족"))throw new AssertionError("Pending hull uses original tooltip data");
        });
        ResearchScreenTest.gui2Screenshot(context,"hoi-navy-production-manpower-wait");
        var point=context.computeOnClient(client->{var b=button((IndustryScreen)client.gui.screen(),ship.name()+" · 장비 교체");double scale=client.getWindow().getGuiScale();return new double[]{(b.getX()+b.getWidth()/2.0)*scale,(b.getY()+b.getHeight()/2.0)*scale};});
        context.getInput().setCursorPos(point[0],point[1]);context.waitTicks(12);context.takeScreenshot("hoi-navy-production-manpower-tooltip-gui2");
        String line=destinations.firstKey();press(context,"생산 배치 대상 · "+line);
        ResearchScreenTest.gui2Screenshot(context,"hoi-navy-production-port-picker");
        var portPoint=context.computeOnClient(client->{var b=button((IndustryScreen)client.gui.screen(),"부산");double scale=client.getWindow().getGuiScale();return new double[]{(b.getX()+b.getWidth()/2.0)*scale,(b.getY()+b.getHeight()/2.0)*scale};});
        context.getInput().setCursorPos(portPoint[0],portPoint[1]);context.waitTicks(12);context.takeScreenshot("hoi-navy-production-port-tooltip-gui2");
        context.runOnClient(client->{String tip=IndustryNavalDeployment.tooltip(new IndustryView.NavalTarget("busan","부산","busan",5,null,null));if(!tip.contains("항구에 배치: §e부산 (5)")||!tip.contains("우클릭")||dev.hoi.client.ui.tooltip.TooltipDelay.summary(tip).contains("우클릭"))throw new AssertionError("Port tooltip uses source text and actual level");});
        context.runOnClient(client->{
            var screen=(IndustryScreen)client.gui.screen();var b=button(screen,"부산");
            b.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(b.getX()+2,b.getY()+2,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT,0)),false);
            var locate=requests.getLast();
            if(locate.action()!=IndustryPayloads.Action.NAVAL_LOCATE||!locate.item().equals("busan"))throw new AssertionError("Right click locates the port without assigning it");
            if(!screen.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE,0,0))||client.gui.screen()!=screen)throw new AssertionError("Escape closes only the port picker");
            if(screen.children().stream().anyMatch(w->w instanceof Button port&&port.getMessage().getString().equals("부산")))throw new AssertionError("Escape removes the port rows");
        });
        context.setScreen(()->new IndustryScreen(MenuTab.PRODUCTION,fixture.session(),gson.fromJson(json,IndustryView.class),requests::add));
        context.runOnClient(client->{
            requests.clear();locate(button((IndustryScreen)client.gui.screen(),"생산 배치 대상 · "+line));
            if(requests.size()!=1||requests.getFirst().action()!=IndustryPayloads.Action.NAVAL_LOCATE||!requests.getFirst().item().equals("busan"))throw new AssertionError("Right click on the line's place shows the port that automatic deployment uses: "+requests);
            var deployment=gson.fromJson(json,IndustryView.class).navalDeployment();
            String automatic=IndustryNavalDeployment.lineTooltip(deployment,IndustryNavalDeployment.target(deployment,"")),fleet=IndustryNavalDeployment.lineTooltip(deployment,IndustryNavalDeployment.target(deployment,"fleet/test"));
            if(!dev.hoi.client.ui.tooltip.TooltipDelay.summary(automatic).equals("배치 대상 기지는 §e부산§r에 있음.")||!automatic.contains("우클릭"))throw new AssertionError("Automatic deployment names its port: "+automatic);
            if(!fleet.equals("§e부산§r의 기지에 위치한 §e대한민국 함대§r에 태스크 포스를 배치합니다."))throw new AssertionError("A fleet destination names the fleet and its base: "+fleet);
            String homeless=IndustryNavalDeployment.lineTooltip(deployment,new IndustryView.NavalTarget("fleet/lost","남은 함대","",0,3,0));
            if(!homeless.equals("배치 대상인 §e남은 함대§r(은)는 기지가 없음."))throw new AssertionError("A fleet without a base is reported: "+homeless);
            if(!IndustryNavalDeployment.lineTooltip(deployment,IndustryNavalDeployment.target(deployment,"lost")).equals("배치할 수 없음"))throw new AssertionError("A lost port cannot take ships");
        });
        context.setScreen(()->new IndustryScreen(MenuTab.PRODUCTION,fixture.session(),gson.fromJson(json,IndustryView.class),requests::add));
        press(context,"생산 배치 대상 · "+line);
        press(context,"부산");
        var request=requests.getLast();
        if(request.action()!=IndustryPayloads.Action.NAVAL_PORT||!request.item().equals(line)||!request.other().equals("busan"))throw new AssertionError("Production line sends its deployment destination");
        json.getAsJsonArray("lines").remove(json.getAsJsonArray("lines").size()-1);
        json.getAsJsonArray("lines").add(gson.toJsonTree(new IndustryView.Line(navalLine,ship.id(),1,10,.5,.025,.25,0).withEta("31 1월 2020")));
        json.getAsJsonObject("navalDeployment").add("waiting",new com.google.gson.JsonObject());
        context.setScreen(()->new IndustryScreen(MenuTab.PRODUCTION,fixture.session(),gson.fromJson(json,IndustryView.class),requests::add));
        context.getInput().setCursorPos(1500,900);
        ResearchScreenTest.gui2Screenshot(context,"hoi-navy-production-date-auto");
        String longName="대한민국 태평양 원정 함대의 아주 긴 배치 대상 이름";
        var target=json.getAsJsonObject("navalDeployment").getAsJsonArray("targets").get(0).getAsJsonObject();
        target.addProperty("name",longName);
        json.getAsJsonObject("navalDeployment").getAsJsonObject("destinations").addProperty(navalLine,"fleet/test");
        context.setScreen(()->new IndustryScreen(MenuTab.PRODUCTION,fixture.session(),gson.fromJson(json,IndustryView.class),requests::add));
        ResearchScreenTest.gui2Screenshot(context,"hoi-navy-production-long-destination");
        context.runOnClient(client->{
            requests.clear();locate(button((IndustryScreen)client.gui.screen(),"생산 배치 대상 · "+navalLine));
            if(!requests.isEmpty())throw new AssertionError("Only a port can be shown on the map: "+requests);
        });
        press(context,"생산 배치 대상 · "+navalLine);
        ResearchScreenTest.gui2Screenshot(context,"hoi-navy-production-long-picker");
        context.runOnClient(client->{
            if(!button((IndustryScreen)client.gui.screen(),longName).active)throw new AssertionError("A long destination keeps its full name and selection");
        });
        json.getAsJsonObject("navalDeployment").getAsJsonObject("destinations").addProperty(navalLine,"");
        for(int slots:new int[]{5,10}) {
            for(var item:json.getAsJsonArray("equipment"))if(item.getAsJsonObject().get("id").getAsString().equals(ship.id()))item.getAsJsonObject().addProperty("factoryLimit",slots);
            context.setScreen(()->new IndustryScreen(MenuTab.PRODUCTION,fixture.session(),gson.fromJson(json,IndustryView.class),requests::add));
            ResearchScreenTest.gui2Screenshot(context,"hoi-navy-production-"+slots+"-slots-aligned");
        }
        serverStart(context,gson,requests);
        context.setScreen(()->null);
    }
    private static void serverStart(ClientGameTestContext context,com.google.gson.Gson gson,List<IndustryPayloads.Request> requests) {
        String directory=System.getenv("HOI_COMMANDER_PREVIEW");
        if(directory==null)return;
        IndustryView view;
        try{view=gson.fromJson(java.nio.file.Files.readString(java.nio.file.Path.of(directory,"kor-industry-raid-priority.json")),IndustryView.class);}catch(java.io.IOException error){throw new java.io.UncheckedIOException(error);}
        var naval=view.equipment().stream().filter(IndustryView.Equipment::naval).map(IndustryView.Equipment::id).collect(java.util.stream.Collectors.toSet());
        var slow=view.lines().stream().filter(line->!naval.contains(line.equipment())&&line.daily()>0&&line.daily()<1).findFirst().orElseThrow(()->new AssertionError("The KOR start has a line below one unit a day"));
        if(!IndustryProductionIndicators.speed(slow,false).startsWith("매주 "))throw new AssertionError("A line below one unit a day uses the original weekly text: "+IndustryProductionIndicators.speed(slow,false));
        if(view.lines().stream().anyMatch(line->naval.contains(line.equipment())&&line.daily()>0&&line.eta()==null))throw new AssertionError("Server naval lines carry their completion date");
        context.setScreen(()->new IndustryScreen(MenuTab.PRODUCTION,view.session(),view,requests::add));
        context.getInput().setCursorPos(2550,1430);
        ResearchScreenTest.gui2Screenshot(context,"hoi-production-kor-start");
    }
    private static Button button(IndustryScreen screen,String name){return screen.children().stream().filter(w->w instanceof Button b&&b.getMessage().getString().equals(name)).map(w->(Button)w).findFirst().orElseThrow(()->new AssertionError("Missing "+name));}
    private static void locate(Button button) {
        button.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(button.getX()+2,button.getY()+2,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT,0)),false);
    }
    private static void press(ClientGameTestContext context,String name){context.runOnClient(client->{var b=button((IndustryScreen)client.gui.screen(),name);if(!b.active)throw new AssertionError("Disabled "+name);b.onPress(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN,0,0));});context.waitTicks(2);}
}
