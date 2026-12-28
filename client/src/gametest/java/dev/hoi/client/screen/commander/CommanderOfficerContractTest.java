package dev.hoi.client.screen.commander;

import dev.hoi.client.map.commander.CommanderShipHud;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.ui.*;
import dev.hoi.protocol.dialog.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.input.*;
import com.mojang.blaze3d.platform.InputConstants;

public final class CommanderOfficerContractTest {
    private static DialogView source(String name)throws java.io.IOException{return new DialogPayloads.Show(Files.readString(Path.of(System.getenv("HOI_COMMANDER_PREVIEW"),name+".json")),true).view().issued(UUID.randomUUID().toString(),7);}
    private static MouseButtonEvent click(AbstractWidget b,int button){return new MouseButtonEvent(b.getX()+b.getWidth()/2.,b.getY()+2,new MouseButtonInfo(button,0));}
    private static void details(ClientGameTestContext game,CommanderOfficerRoster screen,DialogView view,String branch,int[] size){
        boolean ship=branch.equals("ship-captain");String[] headers={"EXPERIENCE","TYPE","MEDALS","TOTAL_EXPERIENCE"};
        var opened=new ArrayList<String>();
        CommanderDivisionWindow.requestObserver=request->opened.add(request.action()+"/"+request.division());CommanderShipHud.requestObserver=request->opened.add(request.action()+"/"+request.target());
        try{
            var points=new ArrayList<int[]>();var units=new ArrayList<String>();
            game.runOnClient(c->{
                screen.children().stream().filter(w->w instanceof EditBox).map(w->(EditBox)w).findFirst().orElseThrow().setValue("");
                String first=UiCommandLabels.text("DIVISION_COMMANDER_EXPERIENCE_SORT","");UiSortHeaders.check(screen,first,1);
                for(String key:headers)if(!key.equals("EXPERIENCE")){String label=UiCommandLabels.text("DIVISION_COMMANDER_"+key+"_SORT","");UiSortHeaders.press(screen,label,1);UiSortHeaders.press(screen,label,2);}
                UiSortHeaders.press(screen,first,1);
                var shown=view.tiles().stream().filter(t->screen.choiceButton("details/"+t.section())!=null&&screen.choiceButton("details/"+t.section()).getHeight()>0).toList();
                int full=shown.stream().mapToInt(t->screen.choiceButton("details/"+t.section()).getHeight()).max().orElseThrow();
                for(boolean whole:List.of(true,false)){
                    var row=shown.stream().filter(t->screen.choiceButton("details/"+t.section()).getHeight()==full==whole).findFirst().orElseThrow(()->new AssertionError("A row cut by the list edge is required"));
                    var button=screen.choiceButton("details/"+row.section());units.add(row.section());points.add(new int[]{button.getX()+button.getWidth()/2,button.getY()+button.getHeight()/2});
                }
            });
            for(int row=0;row<2;row++){
                var point=points.get(row);String unit=units.get(row);boolean cut=row==1;
                game.getInput().setCursorPos(point[0]*2,point[1]*2);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);game.waitTicks(3);
                game.runOnClient(c->{
                    if(!opened.equals(List.of("OPEN/"+unit))||c.gui.screen()!=screen)throw new AssertionError("Officer details must open the unit window above the list: "+opened+" cut="+cut);
                    for(int x=0;x<screen.width;x+=4)for(int y=80;y<screen.height;y+=4)if((ship?CommanderShipHud.covers(x,y):CommanderDivisionHud.covers(x,y))&&screen.covers(x,y))throw new AssertionError("The opened unit window must keep its own input");
                });
                game.getInput().setCursorPos(size[0]-5,80);game.waitTicks(2);if(!cut)game.takeScreenshot("hoi-"+branch+"-details-"+size[0]+"-gui2");
                game.runOnClient(c->{CommanderDivisionHud.reset();CommanderShipHud.reset();opened.clear();});
            }
        }finally{game.runOnClient(c->{CommanderDivisionHud.reset();CommanderShipHud.reset();CommanderDivisionWindow.requestObserver=null;CommanderShipHud.requestObserver=null;});}
    }
    public static void run(ClientGameTestContext game){
        int previous=game.computeOnClient(c->c.options.guiScale().get());
        try{
            for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720})){
                game.getInput().resizeWindow(size[0],size[1]);game.runOnClient(c->c.options.guiScale().set(2));
                for(String branch:List.of("field-officer","ship-captain")){
                    var view=source("kor-"+branch+"s");var confirm=source("kor-"+branch+"-promote");var roster=source(branch.equals("ship-captain")?"kor-navy-admirals":"kor-army-roster-tooltips");
                    if(branch.equals("field-officer")){if(!Integer.valueOf(12).equals(view.tiles().getFirst().officer().insignia())||view.tiles().stream().skip(1).anyMatch(t->t.officer().insignia()!=null))throw new AssertionError("Field officer insignia contract");}else if(view.tiles().stream().anyMatch(t->!Integer.valueOf(3).equals(t.officer().insignia())))throw new AssertionError("Fleet default insignia contract");
                    var actions=new ArrayList<String>();
                    var screen=game.computeOnClient(c->new CommanderOfficerRoster(view,null,(v,id)->actions.add(id)));game.setScreen(()->screen);
                    game.getInput().setCursorPos(size[0]-5,80);game.waitTicks(3);game.takeScreenshot("hoi-"+branch+"-list-"+size[0]+"-gui2");
                    var offered=view.choices().stream().filter(c->c.id().startsWith("promote/")).findFirst().orElseThrow();
                    game.runOnClient(c->{var search=(net.minecraft.client.gui.components.EditBox)screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.EditBox).findFirst().orElseThrow();var selected=view.tiles().stream().filter(t->offered.id().equals("promote/"+t.section())).findFirst().orElseThrow();search.setValue(selected.name());if(screen.choiceButton(offered.id())==null||!screen.choiceButton(offered.id()).active)throw new AssertionError("Search lost offered officer");var filtered=(net.minecraft.client.gui.components.EditBox)screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.EditBox).findFirst().orElseThrow();filtered.setValue("no-matching-officer");if(screen.children().stream().anyMatch(w->w instanceof AbstractWidget b&&b.getMessage().getString().equals("진급")))throw new AssertionError("Search retained unrelated officers");var empty=(net.minecraft.client.gui.components.EditBox)screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.EditBox).findFirst().orElseThrow();empty.setValue("");screen.mouseScrolled(screen.width/2.,screen.height/2.,0,-100);screen.mouseScrolled(screen.width/2.,screen.height/2.,0,100);if(screen.choiceButton(offered.id())==null||!actions.isEmpty())throw new AssertionError("Roster navigation mutated promotion");});
                    var button=game.computeOnClient(c->screen.choiceButton(offered.id()));
                    game.getInput().setCursorPos((button.getX()+4)*2,(button.getY()+4)*2);game.waitTicks(3);game.takeScreenshot("hoi-"+branch+"-tooltip-"+size[0]+"-gui2");
                    game.runOnClient(c->{screen.mouseClicked(click(button,InputConstants.MOUSE_BUTTON_RIGHT),false);if(!actions.isEmpty())throw new AssertionError("Right click promoted officer");screen.mouseClicked(click(button,InputConstants.MOUSE_BUTTON_LEFT),false);screen.mouseClicked(click(button,InputConstants.MOUSE_BUTTON_LEFT),true);screen.update(view);if(!actions.equals(List.of(offered.id()))||screen.choiceButton(offered.id()).active)throw new AssertionError("Officer promotion must lock repeated same revision");});
                    var denied=new DialogView(view.token(),8,view.kind(),view.title(),view.subtitle(),view.body(),view.flag(),view.image(),view.sound(),view.tiles(),List.of());
                    game.runOnClient(c->{screen.update(denied);if(screen.choiceButton(offered.id()).active)throw new AssertionError("Unoffered promotion enabled");screen.choose(offered.id());if(actions.size()!=1)throw new AssertionError("Unoffered promotion sent");});
                    details(game,screen,view,branch,size);
                    if(actions.size()!=1)throw new AssertionError("Officer details and sorting must stay local: "+actions);
                    for(String choice:List.of("promote","cancel")){
                        actions.clear();var modal=game.computeOnClient(c->new CommanderConfirmation(confirm,(v,id)->actions.add(id)));
                        game.runOnClient(c->modal.backdrop(new CommanderRoster(roster,null,a->{})));game.setScreen(()->modal);game.runOnClient(c->modal.backdrop().init(modal.width,modal.height));
                        game.getInput().setCursorPos(size[0]-5,80);game.waitTicks(3);game.takeScreenshot("hoi-"+branch+"-confirm-"+size[0]+"-gui2");
                        game.runOnClient(c->{if(branch.equals("field-officer")&&!modal.bodyText().getString().contains("만큼"))throw new AssertionError("Field officer promotion lost 만큼");var b=modal.choiceButton(choice);modal.mouseClicked(click(b,InputConstants.MOUSE_BUTTON_LEFT),false);modal.mouseClicked(click(b,InputConstants.MOUSE_BUTTON_LEFT),true);modal.update(confirm);if(!actions.equals(List.of(choice))||modal.choiceButton(choice).active)throw new AssertionError("Confirmation must submit once");});
                    }
                    game.runOnClient(c->{DialogCoordinator.reset();DialogCoordinator.receive(new DialogPayloads.Show(new com.google.gson.Gson().toJson(view),true));if(!(c.gui.screen() instanceof CommanderOfficerRoster))throw new AssertionError("Officer list route");DialogCoordinator.receive(new DialogPayloads.Show(new com.google.gson.Gson().toJson(confirm),true));if(!(c.gui.screen() instanceof CommanderConfirmation))throw new AssertionError("Officer confirmation route");});
                }
            }
        }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}finally{game.runOnClient(c->{DialogCoordinator.reset();c.options.guiScale().set(previous);});game.setScreen(()->null);}
    }
}
