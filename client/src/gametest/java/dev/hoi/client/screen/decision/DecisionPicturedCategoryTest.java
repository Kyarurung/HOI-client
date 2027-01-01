package dev.hoi.client.screen.decision;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.decision.DecisionPanelView;
import dev.hoi.protocol.decision.DecisionPayloads;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public final class DecisionPicturedCategoryTest {
    private static final int GRID=14,BODY=170,PICTURE_HEIGHT=110,BUBBLE_BOTTOM=3+72,HEADER_ART=15+20+8;
    private static final String EAST="kimminseok_korea_war_confrontation",ZONE="kmsw3_zone_north",TEXT="모든 것은 대한의 존속을 위하여!";
    private record Shot(BufferedImage image,UiMenuStyle.Frame frame) {
        double x(double source) { return (frame.x()+(GRID+source)*frame.scale())*2; }
        double y(double source) { return (frame.y()+(BODY+source)*frame.scale())*2; }
    }
    private DecisionPicturedCategoryTest() {}
    public static void run(ClientGameTestContext context,CountryHud hud) {
        var original=context.computeOnClient(client->new int[]{client.options.guiScale().get(),client.getWindow().getScreenWidth(),client.getWindow().getScreenHeight()});
        try {
            var east=east();
            String picture=east.getAsJsonObject("category").get("picture").getAsString();
            for(int[] size:new int[][]{{1920,1080},{2560,1440}}) {
                context.getInput().resizeWindow(size[0],size[1]);
                context.runOnClient(client->client.options.guiScale().set(2));
                String name=size[0]+"x"+size[1];
                text(context,hud,picture,"",125,9,name+"-pictured");
                text(context,hud,picture,"\n",125,9+15,name+"-pictured-blank-first");
                text(context,hud,"","",14,6,name+"-plain");
                header(context,hud,picture,1,name+"-short");
                header(context,hud,picture,12,name+"-long");
                quote(context,hud,east.getAsJsonObject("category"),name);
                panel(context,hud,east,name);
            }
        } catch(IOException error) {throw new UncheckedIOException(error);}
        finally {
            context.runOnClient(client->client.options.guiScale().set(original[0]));
            context.setScreen(()->null);
            context.getInput().resizeWindow(original[1],original[2]);context.waitTicks(3);
        }
    }
    private static JsonObject east() throws IOException {
        var file=Path.of(System.getenv("HOI_DECISION_PREVIEW")).resolve("decision-kor-panels.json");
        for(var value:JsonParser.parseString(Files.readString(file,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("panels")) {
            var item=value.getAsJsonObject();
            if(item.has("category") && item.getAsJsonObject("category").get("id").getAsString().equals(EAST))return item;
        }
        throw new AssertionError("The East Sea crisis panel fixture is required");
    }
    private static void text(ClientGameTestContext context,CountryHud hud,String picture,String lead,double x,double y,String name) throws IOException {
        var bare=shot(context,hud,category("first",picture,lead+" ",null),name+"-without-text");
        var full=shot(context,hud,category("first",picture,lead+TEXT,null),name);
        var letters=letters(bare,full);
        if(Math.abs(letters.x-full.x(x))>3 || Math.abs(letters.y-full.y(y))>3)
            throw new AssertionError("The description must start at source "+x+","+y+": "+name+" "+letters+" instead of "+full.x(x)+","+full.y(y));
    }
    private static void quote(ClientGameTestContext context,CountryHud hud,JsonObject east,String name) throws IOException {
        String picture=east.get("picture").getAsString();
        var bare=shot(context,hud,category("first",picture," ",null),name+"-without-quote");
        var full=shot(context,hud,category("first",picture,east.get("description").getAsString(),null),name+"-quote");
        var letters=letters(bare,full);
        if(letters.isEmpty() || letters.y+letters.height>full.y(BUBBLE_BOTTOM))
            throw new AssertionError("The whole quote must stay inside the speech bubble: "+name+" "+letters+" instead of above "+full.y(BUBBLE_BOTTOM));
    }
    private static Rectangle letters(Shot bare,Shot full) {
        var letters=new Rectangle(0,0,-1,-1);
        for(int row=(int)full.y(0);row<full.y(200);row++)for(int column=0;column<full.x(510);column++)
            if(full.image().getRGB(column,row)!=bare.image().getRGB(column,row))letters.add(new Rectangle(column,row,1,1));
        return letters;
    }
    private static void header(ClientGameTestContext context,CountryHud hud,String picture,int rows,String name) throws IOException {
        var shot=shot(context,hud,category("first",picture,(TEXT+"\n").repeat(rows-1)+TEXT,null),name);
        var art=context.computeOnClient(client->DecisionRowAlignmentTest.resource(client,"decision/ui/category"));
        double expected=shot.y(Math.max(PICTURE_HEIGHT,9+rows*8/shot.frame().scale())+HEADER_ART);
        int top=DecisionRowAlignmentTest.top(shot.image(),art,(int)Math.round(shot.x(-4)),503,515,(int)Math.round(expected));
        if(Math.abs(top-expected)>2)throw new AssertionError("The next category must follow the taller of picture and text: "+name+" "+top+" instead of "+expected);
    }
    private static void panel(ClientGameTestContext context,CountryHud hud,JsonObject east,String name) throws IOException {
        var source=east.getAsJsonObject("category");
        var panel=new Gson().fromJson(east.get("panel"),DecisionPanelView.class);
        var shot=shot(context,hud,category(EAST,source.get("picture").getAsString(),source.get("description").getAsString(),panel),name+"-east-sea");
        var zone=panel.elements().getFirst().children().stream().filter(element->element.name().equals(ZONE)).findFirst().orElseThrow().layout();
        var hit=context.computeOnClient(DecisionRowAlignmentTest::hits).get("panel/"+EAST+"/"+ZONE);
        double left=shot.x(zone.x()),top=shot.y(PICTURE_HEIGHT+zone.y());
        if(hit==null || Math.abs(hit.left()-left)>2 || Math.abs(hit.top()-top)>2)
            throw new AssertionError("The category window must start below the picture at its source size: "+name+" "+hit+" instead of "+left+","+top);
    }
    private static DecisionPayloads.Category category(String id,String picture,String description,DecisionPanelView panel) {
        return new DecisionPayloads.Category(id,id.equals("next")?"방산수출":"동해 위기",description,"",picture,panel==null?"":panel.scriptedGui(),panel!=null,panel);
    }
    private static Shot shot(ClientGameTestContext context,CountryHud hud,DecisionPayloads.Category category,String name) throws IOException {
        var view=new DecisionPayloads.View("KOR",UUID.randomUUID().toString(),1,"",0,0,hud,List.of(),List.of(category,category("next",""," ",null)),1);
        context.setScreen(()->new DecisionScreen(view,request->{}));
        context.getInput().setCursorPos(context.computeOnClient(client->client.getWindow().getScreenWidth())-4,4);
        context.waitTicks(3);
        var frame=context.computeOnClient(client->{
            try {
                var field=DecisionScreen.class.getDeclaredField("frame");
                field.setAccessible(true);
                return (UiMenuStyle.Frame)field.get(client.gui.screen());
            } catch(ReflectiveOperationException error) {throw new AssertionError(error);}
        });
        return new Shot(DecisionRowAlignmentTest.image(context.takeScreenshot("hoi-decision-pictured-"+name+"-gui2")),frame);
    }
}
