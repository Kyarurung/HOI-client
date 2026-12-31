package dev.hoi.client.screen.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.diplomacy.DiplomacySourceViews;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.protocol.dialog.*;
import dev.hoi.protocol.hud.HudPayloads;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;

public final class CommanderConfirmationTest {
    private record Question(String name,DialogView view,Supplier<Screen> behind) {}
    private CommanderConfirmationTest() {}
    private static DialogView source(String variable,String name) {
        try{return new DialogPayloads.Show(Files.readString(Path.of(System.getenv(variable),name+".json")),true).view().issued(UUID.randomUUID().toString(),1);}
        catch(java.io.IOException error){throw new java.io.UncheckedIOException(error);}
    }
    private static DialogView order(String title,String body,String image,List<DialogView.Tile> tiles) {
        return new DialogView("",0,DialogView.Kind.COMMANDER,title,"",body,"",image,"",tiles,List.of(new DialogView.Choice("confirm","확인"),new DialogView.Choice("cancel","취소"))).issued(UUID.randomUUID().toString(),1);
    }
    private static List<Question> questions() {
        String delete=UiCommandLabels.text("CONFIRM_DELETE_ALL_ORDERS","missing");
        var tree=source("HOI_COMMANDER_PREVIEW","kor-marshal-trait-tree");var tactics=source("HOI_TACTIC_PREVIEW","leader-tactic-choices");var tacticTree=source("HOI_TACTIC_PREVIEW","leader-tactic-choices-trait-tree");
        return List.of(
            new Question("theater-disband",order(UiCommandLabels.text("THEATER_GROUP_DISBAND_TITLE","missing"),UiCommandLabels.text("THEATER_GROUP_DISBAND_DESC","missing").replace("$GROUP|H$","§H1 전구§!"),"",List.of()),MapCursor::new),
            new Question("delete-orders",order(delete,UiCommandLabels.text("CONFIRM_DELETE_ALL_ORDERS_TEXT","missing"),"mission/army-toolbar",List.of(new DialogView.Tile("configuration/quote",delete,"","",""))),MapCursor::new),
            new Question("trait",source("HOI_COMMANDER_PREVIEW","kor-marshal-trait-confirm"),()->new CommanderTraits(tree,null,action->{})),
            new Question("tactic",source("HOI_TACTIC_PREVIEW","leader-tactic-confirm"),()->new CommanderPreferredTactics(tactics,new CommanderTraits(tacticTree,null,action->{}))));
    }
    private static List<String> open(ClientGameTestContext context,Question question) {
        var sent=new ArrayList<String>();
        context.setScreen(()->{
            var behind=question.behind().get();behind.init(net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledWidth(),net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledHeight());
            var screen=new CommanderConfirmation(question.view(),(shown,choice)->sent.add(choice));screen.backdrop(behind);return screen;
        });
        return sent;
    }
    private static MouseButtonEvent press(net.minecraft.client.gui.components.AbstractWidget button) {
        return new MouseButtonEvent(button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));
    }
    private static void answers(ClientGameTestContext context,Question question) {
        for(String choice:List.of("confirm","cancel")) {
            var sent=open(context,question);
            context.runOnClient(client->{
                var screen=(CommanderConfirmation)client.gui.screen();var button=screen.choiceButton(choice);
                if(button==null||!screen.covers(button.getX(),button.getY())||!screen.covers(button.getX()+button.getWidth()-1,button.getY()+button.getHeight()-1))throw new AssertionError("Both answers lie inside the window: "+question.name()+" "+choice);
                screen.mouseClicked(press(button),false);screen.mouseClicked(press(button),true);
                if(!sent.equals(List.of(choice)))throw new AssertionError("A click answers the question once: "+question.name()+" "+sent);
            });
        }
        for(var key:List.of(Map.entry(InputConstants.KEY_RETURN,"confirm"),Map.entry(InputConstants.KEY_NUMPADENTER,"confirm"),Map.entry(InputConstants.KEY_ESCAPE,"cancel"))) {
            var sent=open(context,question);
            context.runOnClient(client->{
                var screen=client.gui.screen();var event=new KeyEvent(key.getKey(),0,0);screen.keyPressed(event);screen.keyPressed(event);
                if(!sent.equals(List.of(key.getValue())))throw new AssertionError("Enter confirms and Escape cancels once: "+question.name()+" "+sent);
            });
        }
    }
    public static void run(ClientGameTestContext context) {
        var previous=context.computeOnClient(client->ClientCampaignHud.visible()?HudPayloads.State.of(ClientCampaignHud.country(),ClientCampaignHud.hud()):HudPayloads.State.HIDDEN);
        context.runOnClient(client->ClientCampaignHud.accept(HudPayloads.State.of("KOR",DiplomacySourceViews.hud())));
        for(var question:context.computeOnClient(client->questions())) {
            boolean matches=context.computeOnClient(client->CommanderConfirmation.matches(question.view()));
            if(!matches||question.view().title().equals("missing")||question.view().body().contains("missing"))throw new AssertionError("The question needs the original confirmation window and text: "+question);
            for(int[] size:new int[][]{{2560,1440},{1920,1080},{1280,720}}) {
                context.getInput().resizeWindow(size[0],size[1]);context.runOnClient(client->client.options.guiScale().set(2));
                open(context,question);context.getInput().setCursorPos(size[0]-4,size[1]-4);context.waitTicks(3);
                context.takeScreenshot("hoi-confirmation-"+question.name()+"-"+size[0]+"x"+size[1]+"-gui2");
                answers(context,question);
            }
        }
        context.setScreen(()->null);
        context.runOnClient(client->ClientCampaignHud.accept(previous));
    }
}
