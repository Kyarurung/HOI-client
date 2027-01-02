package dev.hoi.client.screen.decision;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.tooltip.Tooltips;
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
    private static final String YEAR="\n\n§H365§!일 동안 활성화\n\n";
    private static final String CANCELLED="\n\n§H즉시 취소 조건:§!\n§R×§! §H조선민주주의인민공화국§! 측과 평화 중\n§R×§! §H중화인민공화국§! 측과 평화 중";
    private DecisionFinalNukesTest() {}
    static void run(ClientGameTestContext context) {
        try {
            for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720}))for(String route:List.of("gori","arsenal")) {
                String id=route.equals("gori")?"KOR_our_final_decision":"KOR_our_final_weapon_decision",photo="hoi-decisions-final-nukes-"+route+"-",suffix="-"+size[0]+"x"+size[1]+"-gui2";
                var requests=new ArrayList<DecisionPayloads.Request>();
                context.getInput().resizeWindow(size[0],size[1]);
                context.runOnClient(client->client.options.guiScale().set(2));
                String before=tooltip(context,route,requests,id,photo+"tooltip"+suffix,size);
                if(!before.contains("\n§G✓§! 항복 현황 §Y50%§! 초과"+YEAR)||!before.contains(CANCELLED+"\n\n결정 선택에 £pol_power §H50§! 소모"))
                    throw new AssertionError("The year, the ends of both wars and the original cost must be told before the decision is taken: "+before);
                context.runOnClient(client->DecisionNamelessTest.take((DecisionScreen)client.gui.screen(),requests,id));
                String running=tooltip(context,route+"-pressed",requests,id,photo+"pressed-tooltip"+suffix,size);
                if(!running.contains(YEAR)||!running.endsWith(CANCELLED)||running.contains("선행 조건:")||running.contains("결정 선택에"))
                    throw new AssertionError("A running decision must only tell the days that are left, its end and what cancels it: "+running);
                context.runOnClient(client->refused((DecisionScreen)client.gui.screen(),requests,id));
                DecisionScreenSourceTest.margin(context);
                remaining(context,id,DecisionScreenSourceTest.screenshot(context,photo+"pressed"+suffix,size),size);
            }
        } catch(IOException failure) {throw new UncheckedIOException(failure);}
        finally {context.setScreen(()->null);context.getInput().resizeWindow(1600,1000);context.waitTicks(3);}
    }
    private static String tooltip(ClientGameTestContext context,String name,List<DecisionPayloads.Request> requests,String id,String photo,int[] size) throws IOException {
        var pages=read(name+"-pages").getAsJsonArray();var detail=read(name+"-detail").getAsJsonObject();
        DecisionNamelessTest.open(context,pages,requests,id);
        int[] box=context.computeOnClient(client->{
            var screen=(DecisionScreen)client.gui.screen();pictures(screen,screen.getFont(),pages);pictures(screen,screen.getFont(),detail);
            int[] found=DecisionNamelessTest.reach(screen,id);DecisionNamelessTest.detail(screen,id,detail);return found;
        });
        context.getInput().setCursorPos(box[0]*2+box[2],box[1]*2+box[3]);context.waitTicks(3);
        DecisionScreenSourceTest.screenshot(context,photo,size);
        return context.computeOnClient(client->DecisionNamelessTest.text((DecisionScreen)client.gui.screen(),id));
    }
    private static void remaining(ClientGameTestContext context,String id,String photo,int[] size) throws IOException {
        double[] row=context.computeOnClient(client->{
            var screen=(DecisionScreen)client.gui.screen();int[] box=DecisionNamelessTest.reach(screen,id);
            return new double[]{box[0]*2,box[1]*2,((UiMenuStyle.Frame)DecisionNamelessTest.value(screen,"frame")).scale()*2};
        });
        double unit=row[2];int left=Integer.MAX_VALUE,top=Integer.MAX_VALUE,right=0,bottom=0;var image=javax.imageio.ImageIO.read(Path.of(photo).toFile());
        for(int y=(int)row[1];y<row[1]+39*unit;y++)for(int x=(int)(row[0]+300*unit);x<row[0]+512*unit;x++)if((image.getRGB(x,y)&0xFFFFFF)==Tooltips.GOLD) {
            left=Math.min(left,x);top=Math.min(top,y);right=Math.max(right,x+1);bottom=Math.max(bottom,y+1);
        }
        double cell=row[0]+(size[0]==2560?405:330)*unit,middle=(top+bottom)/2.0-row[1]-19*unit;
        if(right==0||left<cell||right>row[0]+475*unit+1||top<row[1]+2*unit-1||bottom>row[1]+36*unit+1||Math.abs(middle)>2)
            throw new AssertionError("The remaining days must stay in the middle of their cell: "+id+" x="+left+".."+right+" y="+top+".."+bottom+" row="+java.util.Arrays.toString(row));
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
