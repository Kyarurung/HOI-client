package dev.hoi.client.screen.commander;

import dev.hoi.client.screen.ScreenMenu;
import dev.hoi.protocol.industry.*;
import dev.hoi.protocol.menu.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import com.mojang.blaze3d.platform.InputConstants;

public final class CommanderCaptivityTest {
    private CommanderCaptivityTest(){}
    public static void run(ClientGameTestContext context,MenuView menu)throws java.io.IOException{
        String directory=System.getenv("HOI_CAPTIVITY_PREVIEW");if(directory==null)throw new AssertionError("Authoritative captivity fixtures are required");
        var officerMenu=new com.google.gson.Gson().fromJson(Files.readString(Path.of(System.getenv("HOI_COMMANDER_PREVIEW"),"kor-selected-menu.json")),MenuView.class);
        if(officerMenu.page(MenuTab.OFFICER_CORPS).sections().stream().noneMatch(s->s.icon().equals("army_stats")&&!s.entries().isEmpty()))throw new AssertionError("Captivity backdrop requires actual officer statistics");
        for(int[] size:List.of(new int[]{2560,1440})){
            context.getInput().resizeWindow(size[0],size[1]);context.runOnClient(client->client.options.guiScale().set(2));
            for(String stage:List.of("empty","ours","search","no-results","theirs","failure")){
                var view=new IndustryPayloads.Response(Files.readString(Path.of(directory,"captivity-"+stage+".json"))).view();var requests=new ArrayList<IndustryPayloads.Request>();
                context.runOnClient(client -> {
                    for (var row : view.captivity().rows()) if (row.portrait().isBlank() || dev.hoi.client.ui.UiAssets.imageHeight(row.portrait(), 100) <= 0)
                        throw new AssertionError("Issued captured commander portrait is unavailable: " + row.id());
                });
                context.setScreen(()->new ScreenMenu(officerMenu,MenuTab.OFFICER_CORPS,()->{}));context.getInput().setCursorPos(size[0]-2,size[1]-2);context.waitTicks(2);
                var before=javax.imageio.ImageIO.read(context.takeScreenshot("hoi-captivity-parent-before-"+stage+"-"+size[0]+"-gui2").toFile());
                context.runOnClient(client->client.gui.setScreen(new CommanderCaptivity(client.gui.screen(),view.session(),view.captivity().ours(),view,requests::add)));context.waitTicks(3);
                context.runOnClient(client->{var screen=(CommanderCaptivity)client.gui.screen();for(var child:screen.children())if(child instanceof AbstractWidget widget)if(widget.getX()<0||widget.getY()<0||widget.getX()+widget.getWidth()>screen.width||widget.getY()+widget.getHeight()>screen.height)throw new AssertionError("Captivity widget escaped GUI2 bounds: "+stage);if(!requests.isEmpty()||screen.allowsMovement())throw new AssertionError("Rendering must be read-only and block world input");});
                context.getInput().setCursorPos(size[0]-2,size[1]-2);context.waitTicks(2);
                var after=javax.imageio.ImageIO.read(context.takeScreenshot("hoi-captivity-"+stage+"-"+size[0]+"x"+size[1]+"-gui2").toFile());
                if(stage.equals("ours")||stage.equals("theirs")){flags(context,after,view.captivity().rows());numbers(context,after,view);}
                int pane=dev.hoi.client.ui.UiPanelLayout.width(MenuTab.OFFICER_CORPS,size[0]/2)*2-6;
                int margin=6;
                for(int y=dev.hoi.client.ui.hud.HudMenuBar.height(size[0]/2)*2+margin;y<size[1]-margin;y++)for(int x=margin;x<pane-margin;x++)if(before.getRGB(x,y)!=after.getRGB(x,y))throw new AssertionError("Opening captivity changed officer backdrop at "+x+","+y);
                if(stage.equals("ours")){
                    int[] cursor=new int[2];context.runOnClient(client->{var screen=client.gui.screen();var tab=button(screen,"우리의 실종된 지휘관");double scale=client.getWindow().getGuiScale();cursor[0]=(int)((tab.getX()+90)*scale);cursor[1]=(int)((tab.getY()+30)*scale);});context.getInput().setCursorPos(cursor[0],cursor[1]);context.waitTicks(3);
                    context.runOnClient(client->{var screen=(CommanderCaptivity)client.gui.screen();var tip=screen.detailTooltip();if(tip==null||tip.x()-dev.hoi.client.ui.tooltip.Tooltips.PADDING<0||tip.y()-dev.hoi.client.ui.tooltip.Tooltips.PADDING<0||tip.x()+tip.width()+dev.hoi.client.ui.tooltip.Tooltips.PADDING>screen.width||tip.y()+tip.height()+dev.hoi.client.ui.tooltip.Tooltips.PADDING>screen.height)throw new AssertionError("Captive tooltip must remain inside GUI2 bounds");screen.mouseScrolled(tip.x()+tip.width()/2.0,tip.y()+tip.height()/2.0,0,-10000);});context.waitTicks(2);context.takeScreenshot("hoi-captivity-tooltip-"+size[0]+"x"+size[1]+"-gui2");
                    context.getInput().setCursorPos(size[0]-2,size[1]-2);context.waitTicks(2);context.runOnClient(client->{if(((CommanderCaptivity)client.gui.screen()).detailTooltip()!=null)throw new AssertionError("Tooltip must clear after leaving row and tooltip");});
                    context.runOnClient(client->{var screen=(CommanderCaptivity)client.gui.screen();if(screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).anyMatch(b->List.of("새로고침","<",">").contains(b.getMessage().getString())))throw new AssertionError("Source captivity list has no footer controls");var tab=button(screen,"우리의 실종된 지휘관");screen.mouseScrolled(tab.getX()+90,tab.getY()+30,0,-1);if(requests.size()!=1||requests.getFirst().amount()!=1||requests.getFirst().action()!=IndustryPayloads.Action.CAPTIVITY_QUERY)throw new AssertionError("Scrolling must query the next server page");screen.mouseScrolled(tab.getX()+90,tab.getY()+30,0,-1);if(requests.size()!=1)throw new AssertionError("Pending page must prevent duplicate requests");});context.waitTicks(2);
                    context.takeScreenshot("hoi-captivity-loading-"+size[0]+"x"+size[1]+"-gui2");
                    context.runOnClient(client->{var screen=(CommanderCaptivity)client.gui.screen();screen.failed();var tab=button(screen,"우리의 실종된 지휘관");int x=tab.getX()+260,y=tab.getY()+170;var event=new MouseButtonEvent(x,y,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));screen.mouseClicked(event,false);screen.mouseDragged(event,0,180);screen.mouseReleased(event);if(requests.size()!=2)throw new AssertionError("Source scrollbar must support retry and suppress repeated drag requests");screen.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE,0,0));if(client.gui.screen() instanceof CommanderCaptivity||requests.getLast().action()!=IndustryPayloads.Action.CLOSE)throw new AssertionError("Esc must close a pending query");screen.update(view);if(client.gui.screen() instanceof CommanderCaptivity)throw new AssertionError("Late response reopened a closed screen");});
                }
                if(stage.equals("empty"))context.runOnClient(client->{var screen=(CommanderCaptivity)client.gui.screen();press(screen,"우리에게 포획된 지휘관",InputConstants.MOUSE_BUTTON_LEFT);if(requests.size()!=1||!requests.getFirst().other().startsWith("theirs/"))throw new AssertionError("Enemy tab query mismatch");});
                if(stage.equals("theirs"))context.runOnClient(client->{var screen=(CommanderCaptivity)client.gui.screen();press(screen,"우리의 실종된 지휘관",InputConstants.MOUSE_BUTTON_LEFT);if(requests.size()!=1||!requests.getFirst().other().startsWith("ours/"))throw new AssertionError("Missing tab query mismatch");});
                if(stage.equals("search"))context.runOnClient(client->{var screen=(CommanderCaptivity)client.gui.screen();var edit=screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();screen.setFocused(edit);edit.setValue("new query");for(int i=0;i<8;i++)screen.tick();if(requests.size()!=1||!requests.getFirst().item().equals("new query")||requests.getFirst().amount()!=0)throw new AssertionError("Search must query all rows at page zero");edit=screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();if(!edit.isFocused())throw new AssertionError("Searching must preserve keyboard focus");for(int key:List.of(InputConstants.KEY_RETURN,InputConstants.KEY_NUMPADENTER)){screen.failed();screen.keyPressed(new KeyEvent(key,0,0));if(requests.getLast().action()!=IndustryPayloads.Action.CAPTIVITY_QUERY)throw new AssertionError("Enter must submit search with current Minecraft key constants");}if(requests.size()!=3)throw new AssertionError("Each Enter should send exactly one query");});
                if(stage.equals("no-results"))context.runOnClient(client->{var screen=(CommanderCaptivity)client.gui.screen();dev.hoi.client.ui.UiSortHeaders.check(screen,"이름",2);dev.hoi.client.ui.UiSortHeaders.press(screen,"수용량",1);if(!requests.getFirst().other().endsWith("/capacity/desc"))throw new AssertionError("Capacity sort mismatch");});
                if(stage.equals("failure"))context.runOnClient(client->{var screen=(CommanderCaptivity)client.gui.screen();screen.update(IndustryView.revoked(view.session(),"권한 만료"));if(client.gui.screen() instanceof CommanderCaptivity)throw new AssertionError("Revocation must close the private screen");});
            }
            for(int mouse:List.of(InputConstants.MOUSE_BUTTON_LEFT,InputConstants.MOUSE_BUTTON_RIGHT)){
                context.setScreen(()->new ScreenMenu(menu,MenuTab.OFFICER_CORPS,()->{}));context.waitTicks(2);
                context.runOnClient(client->{press(client.gui.screen(),"포획된 지휘관",mouse);if(!(client.gui.screen() instanceof CommanderCaptivity screen)||screen.ownCommanders()!=(mouse==InputConstants.MOUSE_BUTTON_LEFT))throw new AssertionError("Officer button left/right tab mismatch");});
            }
        }
        var wide=new IndustryPayloads.Response(Files.readString(Path.of(directory,"captivity-ours.json")).replaceAll("\"capacity\":[0-9]+","\"capacity\":200")).view();
        context.setScreen(()->new ScreenMenu(officerMenu,MenuTab.OFFICER_CORPS,()->{}));context.runOnClient(client->client.gui.setScreen(new CommanderCaptivity(client.gui.screen(),wide.session(),true,wide,request->{})));context.getInput().setCursorPos(2558,1438);context.waitTicks(3);
        numbers(context,dev.hoi.client.ui.hud.HudMenuGlowTest.read(context,"hoi-captivity-wide-2560x1440-gui2"),wide);
        context.setScreen(()->null);
    }
    private static void numbers(ClientGameTestContext context,java.awt.image.BufferedImage photo,IndustryView view){
        int[] start=context.computeOnClient(client->{var tab=button(client.gui.screen(),"우리의 실종된 지휘관");return new int[]{tab.getX()*2,tab.getY()*2+40};});
        var rows=view.captivity().rows();
        for(int row=0;row<Math.min(4,rows.size());row++)CommanderRosterNumbersTest.centred(photo,Integer.toString(rows.get(row).leader().capacity()),start[0],start[1]+row*98,467,0);
    }
    private static void flags(ClientGameTestContext context,java.awt.image.BufferedImage photo,List<dev.hoi.protocol.commander.CommanderCaptivityView.Row> rows){
        int[] start=context.computeOnClient(client->{var tab=button(client.gui.screen(),"우리의 실종된 지휘관");return new int[]{tab.getX()*2+49,tab.getY()*2+38};});
        var bars=context.computeOnClient(client->{try(var input=client.getResourceManager().open(net.minecraft.resources.Identifier.parse("hoi:textures/gui/officer/hq/captured_bars.png"))){return javax.imageio.ImageIO.read(input);}catch(java.io.IOException error){throw new java.io.UncheckedIOException(error);}});
        int left=62,right=62,top=81,bottom=81;
        while(ground(bars.getRGB(left-1,81)))left--;
        while(ground(bars.getRGB(right+1,81)))right++;
        while(ground(bars.getRGB(62,top-1)))top--;
        while(ground(bars.getRGB(62,bottom+1)))bottom++;
        for(int row=0;row<rows.size();row++)for(int y=top-1;y<=bottom+1;y++)for(int x=left-1;x<=right+1;x++){
            boolean inside=x>=left&&x<=right&&y>=top&&y<=bottom,edge=x==left||x==right||y==top||y==bottom,corner=(x<left||x>right)&&(y<top||y>bottom);
            if(corner||inside&&!edge)continue;
            int own=bars.getRGB(x,y),seen=photo.getRGB(start[0]+x,start[1]+row*98+y),apart=0;
            for(int shift=0;shift<=16;shift+=8)apart=Math.max(apart,Math.abs((own>>shift&255)-(seen>>shift&255)));
            if(inside?apart<40:apart>24)throw new AssertionError("The captor flag must fill the inside of its cell and leave the border: "+rows.get(row).captor()+" row "+row+" at "+x+","+y+" cell "+left+".."+right+" x "+top+".."+bottom+" seen "+Integer.toHexString(seen)+" own "+Integer.toHexString(own));
        }
    }
    private static boolean ground(int color){return (color>>16&255)+(color>>8&255)+(color&255)<135;}
    private static Button button(Screen screen,String label){return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).filter(b->b.getMessage().getString().equals(label)).findFirst().orElseThrow(()->new AssertionError("Missing captivity button "+label));}
    private static void press(Screen screen,String label,int mouse){var button=button(screen,label);if(!button.active)throw new AssertionError("Inactive captivity button "+label);var event=new MouseButtonEvent(button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0,new MouseButtonInfo(mouse,0));if(!screen.mouseClicked(event,false))throw new AssertionError("Captivity click was not consumed: "+label);screen.mouseReleased(event);}
}
