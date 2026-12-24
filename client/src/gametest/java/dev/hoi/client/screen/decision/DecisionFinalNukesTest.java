package dev.hoi.client.screen.decision;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.protocol.decision.DecisionPayloads;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

final class DecisionFinalNukesTest {
    private DecisionFinalNukesTest() {}
    static void run(ClientGameTestContext context) {
        try {
            for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720}))for(String route:List.of("gori","arsenal")) {
                String id=route.equals("gori")?"KOR_our_final_decision":"KOR_our_final_weapon_decision",photo="hoi-decisions-final-nukes-"+route+"-",suffix="-"+size[0]+"x"+size[1]+"-gui2";
                String spent=route.equals("gori")?"핵 추가: §R-10§!":"£GFX_KOR_nuke_misile_texticon §R사용 가능한 핵무기§! §R-10§!";
                var requests=new ArrayList<DecisionPayloads.Request>();
                context.getInput().resizeWindow(size[0],size[1]);
                context.runOnClient(client->client.options.guiScale().set(2));
                for(boolean armed:List.of(false,true)) {
                    String nukes=armed?"ten":"nine";var detail=read(route+"-"+nukes+"-detail").getAsJsonObject();var pages=read(route+"-"+nukes+"-pages").getAsJsonArray();
                    DecisionNamelessTest.open(context,pages,requests,id);
                    context.runOnClient(client->{pictures((DecisionScreen)client.gui.screen(),client.font,pages);pictures((DecisionScreen)client.gui.screen(),client.font,detail);});
                    int[] box=context.computeOnClient(client->{
                        var screen=(DecisionScreen)client.gui.screen();int[] found=DecisionNamelessTest.reach(screen,id);DecisionNamelessTest.detail(screen,id,detail);
                        String lines="\n§G✓§! 항복 현황 §Y50%§! 초과\n"+(armed?"§G✓§!":"§R×§!")+" 핵 §H9§!개 초과\n\n"+UiCommandLabels.text("DECISION_SELECT_HEADER","")+"\n"+spent+"\n",text=DecisionNamelessTest.text(screen,id);
                        if(!text.contains(lines))throw new AssertionError("Both conditions and the ten spent nukes must follow each other: "+id+" / "+text);
                        return found;
                    });
                    context.getInput().setCursorPos(box[0]*2+box[2],box[1]*2+box[3]);context.waitTicks(3);
                    DecisionScreenSourceTest.screenshot(context,photo+nukes+suffix,size);
                    context.runOnClient(client->{if(armed)DecisionNamelessTest.take((DecisionScreen)client.gui.screen(),requests,id);else refused((DecisionScreen)client.gui.screen(),requests,id);});
                }
                DecisionNamelessTest.open(context,read(route+"-pressed-pages").getAsJsonArray(),requests,id);
                context.runOnClient(client->refused((DecisionScreen)client.gui.screen(),requests,id));
                DecisionScreenSourceTest.screenshot(context,photo+"pressed"+suffix,size);
            }
        } catch(IOException failure) {throw new UncheckedIOException(failure);}
        finally {context.setScreen(()->null);context.getInput().resizeWindow(1600,1000);context.waitTicks(3);}
    }
    private static void pictures(DecisionScreen screen,Font font,JsonElement source) {
        if(source.isJsonObject())source.getAsJsonObject().asMap().values().forEach(value->pictures(screen,font,value));
        else if(source.isJsonArray())source.getAsJsonArray().forEach(value->pictures(screen,font,value));
        else if(source.isJsonPrimitive())for(String row:source.getAsString().split("\n")) {
            String picture=row.strip();
            if(picture.matches("£GFX_[A-Za-z0-9_]+")&&(!((Map<?,?>)DecisionNamelessTest.value(screen,"assets")).containsKey(picture.substring(1))
                    ||((DecisionText)DecisionNamelessTest.value(screen,"text")).blocks(font,picture,150).getFirst().image()==null))
                throw new AssertionError("A picture on its own line must be drawn as that picture: "+picture);
        }
    }
    private static JsonElement read(String name) throws IOException {
        return JsonParser.parseString(Files.readString(Path.of(Objects.requireNonNull(System.getenv("HOI_DECISION_PREVIEW")),"kor-final-"+name+".json")));
    }
    private static void refused(DecisionScreen screen,List<DecisionPayloads.Request> requests,String id) {
        requests.clear();
        int[] box=DecisionNamelessTest.reach(screen,id);
        var click=new MouseButtonEvent(box[0]+box[2]/3.0,box[1]+box[3]/2.0,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));
        screen.mouseClicked(click,false);screen.mouseReleased(click);
        if(requests.stream().anyMatch(request->request.action()==DecisionPayloads.Action.TAKE))throw new AssertionError("This decision must not be taken: "+id);
    }
}
