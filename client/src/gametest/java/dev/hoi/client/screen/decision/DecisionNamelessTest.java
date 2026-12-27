package dev.hoi.client.screen.decision;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.protocol.decision.DecisionDetailPayloads;
import dev.hoi.protocol.decision.DecisionPayloads;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class DecisionNamelessTest {
    private DecisionNamelessTest() {}
    public static void run(ClientGameTestContext context) {
        try {
            var directory=Path.of(Objects.requireNonNull(System.getenv("HOI_DECISION_PREVIEW")));
            var strikes=JsonParser.parseString(Files.readString(directory.resolve("pak-nukes-pages.json"))).getAsJsonArray();
            var details=JsonParser.parseString(Files.readString(directory.resolve("pak-nukes-details.json"))).getAsJsonObject();
            var values=JsonParser.parseString(Files.readString(directory.resolve("prc-nameless-category-pages.json"))).getAsJsonArray();
            for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720})) {
                String suffix=size[0]+"x"+size[1]+"-gui2";
                var requests=new ArrayList<DecisionPayloads.Request>();
                context.getInput().resizeWindow(size[0],size[1]);
                context.runOnClient(client->client.options.guiScale().set(2));
                open(context,strikes,requests,"PAK_nuke_dehli");
                DecisionScreenSourceTest.screenshot(context,"hoi-decisions-nameless-decision-"+suffix,size);
                for(String id:List.of("PAK_nuke_dehli","PAK_nuke_mumbai")) {
                    int[] box=context.computeOnClient(client->{
                        var screen=(DecisionScreen)client.gui.screen();int[] found=reach(screen,id);detail(screen,id,details.getAsJsonObject(id));
                        String text=text(screen,id);
                        if(text.isBlank()||text.startsWith("\n")||text.contains("PAK_nuke"))throw new AssertionError("A decision without a name must open its conditions and effects without its key: "+id+" / "+text);
                        return found;
                    });
                    context.getInput().setCursorPos(box[0]*2+box[2],box[1]*2+box[3]);context.waitTicks(3);
                    context.runOnClient(client->{if(value(client.gui.screen(),"tooltipBounds")==null)throw new AssertionError("Missing tooltip of a decision: "+id);});
                    DecisionScreenSourceTest.screenshot(context,"hoi-decisions-nameless-"+id.toLowerCase(java.util.Locale.ROOT)+"-"+suffix,size);
                }
                context.runOnClient(client->take((DecisionScreen)client.gui.screen(),requests,"PAK_nuke_dehli"));
                open(context,values,requests,"PRC_instill_legalist_values");
                DecisionScreenSourceTest.screenshot(context,"hoi-decisions-nameless-category-"+suffix,size);
                context.runOnClient(client->{
                    var screen=(DecisionScreen)client.gui.screen();
                    if(hit(screen,"category/PRC_new_nationalists_bop_category")!=null)throw new AssertionError("A category without a name has no title to show");
                    take(screen,requests,"PRC_instill_legalist_values");
                });
            }
        } catch(java.io.IOException failure) {throw new java.io.UncheckedIOException(failure);}
        finally {context.setScreen(()->null);context.getInput().resizeWindow(1600,1000);context.waitTicks(3);}
    }
    private static void open(ClientGameTestContext context,JsonArray pages,List<DecisionPayloads.Request> requests,String id) {
        context.setScreen(()->new DecisionScreen(null,requests::add));
        context.runOnClient(client->{
            var screen=(DecisionScreen)client.gui.screen();
            for(var page:pages)screen.update(new DecisionPayloads.Response(screen.token(),page.toString()));
        });
        DecisionScreenSourceTest.margin(context);
        context.runOnClient(client->reach((DecisionScreen)client.gui.screen(),id));
        DecisionScreenSourceTest.margin(context);
    }
    private static void take(DecisionScreen screen,List<DecisionPayloads.Request> requests,String id) {
        requests.clear();
        int[] box=reach(screen,id);
        var click=new MouseButtonEvent(box[0]+box[2]/3.0,box[1]+box[3]/2.0,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));
        screen.mouseClicked(click,false);screen.mouseReleased(click);
        if(requests.stream().filter(request->request.action()==DecisionPayloads.Action.TAKE&&request.id().equals(id)).count()!=1)
            throw new AssertionError("A click must take the decision once: "+id+" "+requests);
    }
    private static int[] reach(DecisionScreen screen,String id) {
        DecisionScreenSourceTest.resetScroll(screen);
        do {
            var hit=hit(screen,id);
            if(hit!=null)return new int[]{number(hit,"x"),number(hit,"y"),number(hit,"width"),number(hit,"height")};
        } while(DecisionScreenSourceTest.scroll(screen));
        throw new AssertionError("A row without a name is unreachable: "+id);
    }
    private static Object hit(DecisionScreen screen,String id) {
        for(var hit:(List<?>)value(screen,"hits"))if(call(hit,"id").equals(id))return hit;
        return null;
    }
    private static String text(DecisionScreen screen,String id) {
        try {
            var hit=hit(screen,id);var method=DecisionScreen.class.getDeclaredMethod("detailText",hit.getClass());method.setAccessible(true);return (String)method.invoke(screen,hit);
        } catch(ReflectiveOperationException failure) {throw new AssertionError(failure);}
    }
    @SuppressWarnings("unchecked")
    private static void detail(DecisionScreen screen,String id,JsonObject exported) {
        ((Map<String,Integer>)value(screen,"detailRequests")).put(id,0);
        screen.update(new DecisionDetailPayloads.Response(screen.token(),exported.toString()));
        if(!((Map<?,?>)value(screen,"details")).containsKey(id))throw new AssertionError("The server detail was refused: "+id);
    }
    private static int number(Object hit,String name) {return (Integer)call(hit,name);}
    private static Object call(Object hit,String name) {
        try {var method=hit.getClass().getDeclaredMethod(name);method.setAccessible(true);return method.invoke(hit);}
        catch(ReflectiveOperationException failure) {throw new AssertionError(failure);}
    }
    private static Object value(Object screen,String name) {
        try {var field=DecisionScreen.class.getDeclaredField(name);field.setAccessible(true);return field.get(screen);}
        catch(ReflectiveOperationException failure) {throw new AssertionError(failure);}
    }
}
