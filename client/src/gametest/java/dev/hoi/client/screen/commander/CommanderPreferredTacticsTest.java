package dev.hoi.client.screen.commander;

import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.protocol.dialog.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.*;
import java.util.*;

public final class CommanderPreferredTacticsTest {
    private CommanderPreferredTacticsTest() {}
    private static DialogView fixture(String name) throws Exception {
        String directory=System.getenv("HOI_TACTIC_PREVIEW");
        if(directory==null||directory.isBlank())throw new AssertionError("Fresh authoritative tactic fixtures required: run :client:runClientGameTest so prepareRendererFixtures supplies HOI_TACTIC_PREVIEW");
        if(!Files.isDirectory(Path.of(directory)))throw new AssertionError("Generated authoritative tactic directory is missing: "+directory);
        return new DialogPayloads.Show(Files.readString(Path.of(directory,name+".json")),true).view();
    }
    private static void click(ClientGameTestContext context,String id) {
        context.runOnClient(client->{
            var screen=(CommanderPreferredTactics)client.gui.screen();var button=screen.choiceButton(id);
            if(button==null)throw new AssertionError("Missing visible tactic action "+id);
            screen.mouseClicked(new MouseButtonEvent(button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0,
                new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0)),false);
        });
    }
    private static void hover(ClientGameTestContext context,String id) {
        var point=context.computeOnClient(client->{
            var button=((CommanderPreferredTactics)client.gui.screen()).choiceButton(id);
            return new int[]{button.getX()+button.getWidth()/2,button.getY()+button.getHeight()/2};
        });
        float scale=context.computeOnClient(client->client.getWindow().getGuiScale());
        context.getInput().setCursorPos(Math.round(point[0]*scale),Math.round(point[1]*scale));context.waitTicks(3);
        context.runOnClient(client->{
            var screen=(CommanderPreferredTactics)client.gui.screen();var bounds=screen.tooltipBounds();
            if(bounds==null||bounds.x()-dev.hoi.client.ui.tooltip.Tooltips.PADDING<0||bounds.y()-dev.hoi.client.ui.tooltip.Tooltips.PADDING<0||bounds.x()+bounds.width()+dev.hoi.client.ui.tooltip.Tooltips.PADDING>screen.width||bounds.y()+bounds.height()+dev.hoi.client.ui.tooltip.Tooltips.PADDING>screen.height)
                throw new AssertionError("Visible unlocked, selected and disabled tactic rows must render their bounded source tooltip");
        });
    }
    public static void run(ClientGameTestContext context) {
        try {
            var national=fixture("national-tactic-choices");var leader=fixture("leader-tactic-choices");
            if(national.tiles().stream().anyMatch(t->t.tactic()==null)||leader.tiles().stream().anyMatch(t->!t.value().isEmpty()))
                throw new AssertionError("Current native tactic metadata and separate leader quote required");
            var chosen=fixture("leader-tactic-selected").tiles().stream().filter(tile->tile.tactic().selected()).map(tile->CommanderPreferredTactics.background(tile.tactic())).toList();
            if(!chosen.equals(List.of(4))||!Set.of(0,1).equals(national.tiles().stream().filter(tile->!tile.tactic().selected()).map(tile->CommanderPreferredTactics.background(tile.tactic())).collect(java.util.stream.Collectors.toSet())))
                throw new AssertionError("The row shows attack, defence and the chosen tactic with the original background frames: "+chosen);
            for(var resolution:List.of(new int[]{2560,1440,2},new int[]{1280,720,2},new int[]{1920,1080,2})) {
                context.getInput().resizeWindow(resolution[0],resolution[1]);context.runOnClient(client->client.options.guiScale().set(resolution[2]));
                var actions=new ArrayList<DialogPayloads.Action>();
                context.setScreen(()->new CommanderPreferredTactics(national,null,actions::add));
                context.runOnClient(client->{
                    var screen=(CommanderPreferredTactics)client.gui.screen();
                    for(var child:screen.children())if(child instanceof AbstractWidget widget)
                        if(widget.getX()<0||widget.getY()<0||widget.getX()+widget.getWidth()>screen.width||widget.getY()+widget.getHeight()>screen.height)
                            throw new AssertionError("Tactic hitbox outside viewport "+widget.getMessage().getString());
                });
                hover(context,"tactic_basic_attack");
                context.runOnClient(client->{
                    var screen=(CommanderPreferredTactics)client.gui.screen();
                    if(screen.bodyLineCount()<2)throw new AssertionError("Full native explanation must wrap instead of shrinking into one unreadable line");
                    if(screen.bodyLineCount()*UiNativeFont.VCR02_16.line()>screen.bodyAreaHeight())throw new AssertionError("Tactic explanation escaped its own body rectangle");
                });
                context.takeScreenshot("hoi-national-tactics-"+resolution[0]+"x"+resolution[1]+"-gui"+resolution[2]);
                click(context,"filter/2");hover(context,"tactic_basic_defend");context.takeScreenshot("hoi-national-defensive-tactics-"+resolution[0]+"x"+resolution[1]+"-gui"+resolution[2]);
                context.runOnClient(client->{
                    var screen=(CommanderPreferredTactics)client.gui.screen();
                    if(screen.choiceButton("tactic_basic_attack")!=null||screen.choiceButton("tactic_basic_defend")==null||!actions.isEmpty())
                        throw new AssertionError("Defensive filter must be local and preserve choice state");
                });
                click(context,"filter/1");click(context,"tactic_basic_attack");click(context,"tactic_basic_attack");
                context.runOnClient(client->{
                    var screen=(CommanderPreferredTactics)client.gui.screen();screen.update(national);
                    if(actions.size()!=1||screen.choiceButton("tactic_basic_attack").active)throw new AssertionError("Duplicate or stale tactic submission");
                    screen.update(national.issued(national.token(),national.revision()+1));
                    if(!screen.choiceButton("tactic_basic_attack").active)throw new AssertionError("New revision must allow a refreshed choice");
                    screen.onClose();
                    if(actions.size()!=2||!actions.getLast().choice().isEmpty())throw new AssertionError("Cancel must send one close action");
                });
            }
            context.getInput().resizeWindow(2560,1440);context.runOnClient(client->client.options.guiScale().set(2));
            var single=new DialogView(national.token(),national.revision(),national.kind(),national.title(),national.subtitle(),national.body(),national.flag(),national.image(),national.sound(),national.tiles(),List.of(national.choices().stream().filter(c->c.id().equals("tactic_basic_attack")).findFirst().orElseThrow()));
            var keyboard=new ArrayList<DialogPayloads.Action>();context.setScreen(()->new CommanderPreferredTactics(single,null,keyboard::add));
            context.runOnClient(client->{
                var screen=(CommanderPreferredTactics)client.gui.screen();var enter=new net.minecraft.client.input.KeyEvent(InputConstants.KEY_RETURN,0,0);
                screen.keyPressed(enter);screen.keyPressed(enter);
                if(keyboard.size()!=1||!keyboard.getFirst().choice().equals("tactic_basic_attack"))throw new AssertionError("Keyboard selection must use the same bounded single-submission path");
            });
            var insufficient=fixture("national-tactic-insufficient");var locked=new ArrayList<DialogPayloads.Action>();
            context.setScreen(()->new CommanderPreferredTactics(insufficient,null,locked::add));hover(context,"tactic_basic_attack");context.takeScreenshot("hoi-national-tactics-insufficient-cp-gui2");click(context,"tactic_basic_attack");
            context.runOnClient(client->{if(!locked.isEmpty())throw new AssertionError("Insufficient national CP cannot issue a tactic action");});
            var actions=new ArrayList<DialogPayloads.Action>();context.setScreen(()->new CommanderPreferredTactics(leader,new CommanderTraits(fixtureUnchecked("leader-tactic-choices-trait-tree"),null,action->{}),actions::add));
            hover(context,leader.tiles().getFirst().section());context.takeScreenshot("hoi-general-preferred-tactics-gui2");click(context,leader.tiles().getFirst().section());
            if(actions.size()!=1||!actions.getFirst().token().equals(leader.token()))throw new AssertionError("Leader must use its own issued session");
            var low=fixture("leader-tactic-low-skill");var rejected=new ArrayList<DialogPayloads.Action>();
            context.setScreen(()->new CommanderPreferredTactics(low,null,rejected::add));hover(context,leader.tiles().getFirst().section());context.takeScreenshot("hoi-general-tactics-low-skill-tooltip-gui2");click(context,leader.tiles().getFirst().section());
            context.runOnClient(client->{if(!rejected.isEmpty())throw new AssertionError("Below-level leader selection must retain its authoritative lock");});
            var lowTree=fixture("leader-tactic-low-skill-trait-tree");var entryActions=new ArrayList<DialogPayloads.Action>();
            context.setScreen(()->new CommanderTraits(lowTree,null,entryActions::add));
            var entry=context.computeOnClient(client->{var button=((CommanderTraits)client.gui.screen()).choiceButton("preferred-tactic");
                if(button==null||button.active)throw new AssertionError("Low-skill entry must remain disabled");return new int[]{button.getX()+button.getWidth()/2,button.getY()+button.getHeight()/2};});
            context.getInput().setCursorPos(entry[0]*2,entry[1]*2);context.waitTicks(3);
            context.runOnClient(client->{var screen=(CommanderTraits)client.gui.screen();var bounds=screen.tooltipBounds();
                if(bounds==null)throw new AssertionError("Low-skill preferred-tactic entry must expose its source requirement tooltip");
                screen.mouseClicked(new MouseButtonEvent(entry[0],entry[1],new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0)),false);
                if(!entryActions.isEmpty())throw new AssertionError("Disabled entry hover or click cannot issue a command");});
            context.takeScreenshot("hoi-general-tactics-low-skill-entry-tooltip-gui2");
            var assigned=fixture("leader-tactic-selected-trait-tree");
            context.setScreen(()->new CommanderTraits(assigned,null,action->{}));
            var current=context.computeOnClient(client->{var button=((CommanderTraits)client.gui.screen()).choiceButton("preferred-tactic");return new int[]{button.getX()+button.getWidth()/2,button.getY()+button.getHeight()/2};});
            context.getInput().setCursorPos(current[0]*2,current[1]*2);context.waitTicks(3);
            int early=context.computeOnClient(client->((CommanderTraits)client.gui.screen()).tooltipBounds().height());context.takeScreenshot("hoi-general-tactic-assigned-entry-tooltip-gui2");context.waitTicks(28);
            int late=context.computeOnClient(client->((CommanderTraits)client.gui.screen()).tooltipBounds().height());context.takeScreenshot("hoi-general-tactic-assigned-entry-tooltip-late-gui2");
            String detail=assigned.tiles().stream().filter(tile->tile.section().equals("preferred-tactic-info")).findFirst().orElseThrow().detail();
            String summary=dev.hoi.client.ui.tooltip.TooltipDelay.summary(detail).replaceAll("§.",""),full=dev.hoi.client.ui.tooltip.TooltipDelay.full(detail).replaceAll("§.","");
            if(!summary.startsWith("영구적으로 선택된 지휘관 선호 전술: 예상치 못한 진군\n")||!summary.contains("공격 측 전술 피해")||full.indexOf("활성화 요구 사항")<summary.length()||full.indexOf("해당 인물의 선호 전술")<full.indexOf("활성화 요구 사항"))throw new AssertionError("The current tactic and its effects come before the requirements and the assignment description: "+full);
            if(early>=late)throw new AssertionError("Requirements and the assignment description follow after the original delay: "+early+" "+late);
            confirmation(context);
            context.setScreen(()->new CommanderPreferredTactics(fixtureUnchecked("leader-tactic-selected"),new CommanderTraits(assigned,null,action->{})));
            hover(context,leader.tiles().getFirst().section());context.takeScreenshot("hoi-general-preferred-tactic-selected-gui2");context.setScreen(()->null);
        }catch(Exception failure){throw new AssertionError("Native preferred tactic renderer verification failed",failure);}
    }
    private static void show(String name,String token) {DialogCoordinator.receive(DialogPayloads.Show.of(fixtureUnchecked(name).issued(token(token),1),true));}
    private static String token(String name) {return UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();}
    private static void expect(net.minecraft.client.Minecraft client,String message,String... tokens) {
        var shown=new ArrayList<String>();var screen=client.gui.screen();
        while(screen instanceof dev.hoi.client.screen.dialog.DialogScreen window){shown.add(window.view().token());screen=window.backdrop();}
        if(!(screen instanceof MapCursor)||!shown.equals(Arrays.stream(tokens).map(CommanderPreferredTacticsTest::token).toList()))throw new AssertionError(message+": "+shown+" "+screen);
    }
    private static void confirmation(ClientGameTestContext context) {
        context.setScreen(MapCursor::new);
        context.runOnClient(client->{
            show("leader-tactic-choices-trait-tree","tree");expect(client,"The trait window opens over the map","tree");
            show("leader-tactic-choices","list");expect(client,"The tactic list keeps the trait window behind it","list","tree");
            show("leader-tactic-confirm","confirm");expect(client,"The confirmation keeps the tactic list and the trait window","confirm","list","tree");
            var sent=new ArrayList<String>();new CommanderConfirmation(((CommanderConfirmation)client.gui.screen()).view(),(view,choice)->sent.add(choice)).onClose();
            if(!sent.equals(List.of("cancel")))throw new AssertionError("Closing the confirmation answers like its cancel button: "+sent);
        });
        context.waitTicks(3);context.takeScreenshot("hoi-general-tactic-confirm-over-traits-gui2");
        context.runOnClient(client->{
            DialogCoordinator.close(token("confirm"));expect(client,"A cancelled confirmation returns to the tactic list","list","tree");
            DialogCoordinator.receive(DialogPayloads.Show.of(fixtureUnchecked("leader-tactic-selected-trait-tree").issued(token("tree"),2),false));
            var tree=(CommanderTraits)((CommanderPreferredTactics)client.gui.screen()).backdrop();
            if(tree.view().revision()!=2)throw new AssertionError("The trait window behind the list follows the server");
            DialogCoordinator.close(token("list"));expect(client,"A closed tactic list returns to the trait window","tree");
            show("leader-tactic-selected","list");client.gui.screen().onClose();expect(client,"The close button of the list returns to the trait window","tree");
            show("leader-tactic-selected","list");var roles=((CommanderTraits)((CommanderPreferredTactics)client.gui.screen()).backdrop()).choiceButton("preferred-tactic");
            client.gui.screen().mouseClicked(new MouseButtonEvent(roles.getX()+3,roles.getY()+3,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0)),false);
            expect(client,"A click on the trait window behind the list reaches it","tree");
            show("leader-tactic-selected","list");DialogCoordinator.close(token("tree"));expect(client,"A trait window the server closes takes the list with it");
            show("leader-tactic-selected-trait-tree","roles");show("leader-tactic-selected-trait-tree","tree");expect(client,"Another trait window replaces the old one","tree");
        });
    }
    private static DialogView fixtureUnchecked(String name) {
        try{return fixture(name);}catch(Exception error){throw new RuntimeException(error);}
    }
}
