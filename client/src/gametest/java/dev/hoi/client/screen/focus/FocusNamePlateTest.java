package dev.hoi.client.screen.focus;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.hoi.client.screen.ScreenMenu;
import dev.hoi.client.screen.diplomacy.DiplomacyCountryScreenChecks;
import dev.hoi.client.screen.diplomacy.DiplomacyFocusNameTest;
import dev.hoi.protocol.focus.FocusPayloads;
import dev.hoi.protocol.menu.MenuTab;
import dev.hoi.protocol.menu.MenuView;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.resources.Identifier;

public final class FocusNamePlateTest {
    private static final List<String> NAMES=List.of("KOR_school_closure_order","KOR_support_for_mask_production_companies","KOR_sending_contact_tracing_and_quarantine_text_messages");
    private final List<String> failures=new ArrayList<>();
    private FocusNamePlateTest() {}
    public static void run(ClientGameTestContext context) {
        context.getInput().resizeWindow(2560,1440);context.waitTicks(2);
        var test=new FocusNamePlateTest();
        test.tree(context);test.politics(context);DiplomacyFocusNameTest.run(context,test);
        context.setScreen(()->null);context.getInput().resizeWindow(1600,1000);context.waitTicks(2);
        check(test.failures.isEmpty(),"Focus names must sit on the centre line of their visible plate:\n"+String.join("\n",test.failures));
    }
    private void tree(ClientGameTestContext context) {
        JsonObject json;
        try(var input=FocusNamePlateTest.class.getResourceAsStream("/hoi/focus/KOR.json")) {
            check(input!=null,"Missing source focus tree");json=JsonParser.parseString(new String(input.readAllBytes(),StandardCharsets.UTF_8)).getAsJsonObject();
        } catch(IOException failure) {throw new UncheckedIOException(failure);}
        for(var node:json.getAsJsonArray("nodes"))if(node.getAsJsonObject().get("id").getAsString().equals(NAMES.getLast()))node.getAsJsonObject().addProperty("name","인민해방군 해군 경계태세 발령");
        var named=new Gson().fromJson(json,FocusPayloads.View.class);
        for(var node:json.getAsJsonArray("nodes"))node.getAsJsonObject().addProperty("name","");
        var blank=new Gson().fromJson(json,FocusPayloads.View.class);
        int[] available=context.computeOnClient(client->plate(client,"focus/available"));
        for(String state:List.of("completed","unavailable")) {
            int[] other=context.computeOnClient(client->plate(client,"focus/"+state));
            check(Arrays.equals(available,other),"Every focus state must share one visible plate: "+state+" "+Arrays.toString(other));
        }
        var zooms=new TreeSet<Double>();
        for(int step=-11;step<=7;step++)zooms.add(Math.clamp(Math.pow(1.1,step),.35,1.8));
        for(int step=-8;step<=5;step++)zooms.add(Math.clamp(Math.pow(1.15,step),.35,1.8));
        boolean[][] smallest=null;int compared=0;
        for(double zoom:zooms) {
            String label="hoi-focus-name-tree-"+String.format(Locale.ROOT,"%.4f",zoom).replace(".","_");
            var pan=new float[3];var shots=new ArrayList<Path>();
            for(var view:List.of(named,blank)) {
                context.setScreen(()->new FocusScreen(view,request->{}));
                context.runOnClient(client->{
                    var screen=(FocusScreen)client.gui.screen();
                    screen.mouseScrolled(640,360,0,Math.log(zoom/screen.zoomLevel())/Math.log(1.1));
                    var drag=new MouseButtonEvent(5,200,new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_MIDDLE,0));
                    var centre=node(view,NAMES.getFirst());
                    check(screen.mouseClicked(drag,false),"The tree must accept panning");
                    screen.mouseDragged(drag,640-screen.panX()-centre.x()*48*screen.zoomLevel(),330-screen.panY()-centre.y()*72.5*screen.zoomLevel());screen.mouseReleased(drag);
                    pan[0]=screen.panX();pan[1]=screen.panY();pan[2]=screen.zoomLevel();
                });
                context.getInput().setCursorPos(0,0);context.waitTicks(2);
                shots.add(context.takeScreenshot(label+(view==named?"-named":"-blank")));
            }
            for(String id:NAMES) {
                var node=node(named,id);double x=pan[0]+node.x()*48*pan[2],upper=pan[1]+node.y()*72.5*pan[2];
                measure(context,label+" "+node.name(),shots.get(0),shots.get(1),(x-42*pan[2])*2,(x+42*pan[2])*2,(upper+48*pan[2])*2,25*pan[2]*2,"focus/unavailable",Math.max(1,(int)Math.round(pan[2]*2)));
            }
            var first=node(named,NAMES.getFirst());double x=pan[0]+first.x()*48*pan[2],upper=pan[1]+first.y()*72.5*pan[2];
            var drawn=strokes(shots.get(0),shots.get(1),(x-42*pan[2])*2,(x+42*pan[2])*2,(upper+48*pan[2])*2,25*pan[2]*2);
            if(smallest==null)smallest=drawn;
            int size=drawn.length/smallest.length;
            if(drawn.length%smallest.length!=0)continue;
            compared++;
            for(int row=0;row<drawn.length;row++)for(int column=0;column<drawn[row].length;column++)
                check(drawn[row].length==smallest[0].length*size&&drawn[row][column]==smallest[row/size][column/size],"Shrunken focus names must keep every stroke of the full-size name: "+label+" "+column+","+row);
        }
        check(compared>20&&smallest!=null,"Small and full-size focus names must be compared: "+compared);
    }
    private void politics(ClientGameTestContext context) {
        var shots=new ArrayList<Path>();
        for(String name:List.of("21세기의 새로운 10년","")) {
            var sections=DiplomacyCountryScreenChecks.politics().stream().map(section->section.title().equals("국가 중점")?new MenuView.Section(section.title(),section.icon(),List.of(new MenuView.Entry(name,"진행 중","",.3))):section).toList();
            var pages=MenuTab.ORDER.stream().map(tab->new MenuView.Page(tab,sections)).toList();
            context.setScreen(()->new ScreenMenu(new MenuView("KOR","대한민국","2020년 1월 1일 00시","PAUSED",pages)));
            context.getInput().setCursorPos(2550,1430);context.waitTicks(2);shots.add(context.takeScreenshot("hoi-focus-name-politics-"+(name.isEmpty()?"blank":"named")));
        }
        var layout=context.computeOnClient(client->((ScreenMenu)client.gui.screen()).politicsLayout());
        measure(context,"hoi-focus-name-politics",shots.get(0),shots.get(1),layout.x(307)*2,layout.x(507)*2,layout.y(64)*2,83*layout.scale()*2,"politics/focus_select",0);
    }
    public void measure(ClientGameTestContext context,String label,Path named,Path blank,double left,double right,double top,double height,String art,int letter) {
        try {
            var text=ImageIO.read(named.toFile());var empty=ImageIO.read(blank.toFile());int first=-1,last=-1;
            for(int y=(int)top-12;y<top+height+12;y++)for(int x=(int)Math.ceil(left);x<right;x++) {
                int color=text.getRGB(x,y),old=empty.getRGB(x,y);
                if(color!=old&&Math.max(color>>16&255,Math.max(color>>8&255,color&255))>150) {if(first<0)first=y;last=y;}
            }
            check(first>=0,"The focus name must be drawn: "+label);
            int[] plate=context.computeOnClient(client->plate(client,art));
            double centre=top+height*(plate[0]+plate[1])/2/plate[2],gap=(first+last+1)/2.0-centre,above=first-(top+height*(plate[0]+2)/plate[2]),below=top+height*(plate[1]-2)/plate[2]-last-1;
            String line=String.format(Locale.ROOT,"%s letters %d..%d centre %.2f plate %.2f difference %.2f margins %.2f %.2f",label,first,last,(first+last+1)/2.0,centre,gap,above,below);
            System.out.println(line);
            if(Math.abs(gap)>1||letter>0&&15*letter+1<=36*height/50&&Math.min(above,below)<0)failures.add(line);
        } catch(IOException failure) {throw new UncheckedIOException(failure);}
    }
    private static boolean[][] strokes(Path named,Path blank,double left,double right,double top,double height) {
        try {
            var text=ImageIO.read(named.toFile());var empty=ImageIO.read(blank.toFile());var lit=new TreeSet<Integer>();var columns=new TreeSet<Integer>();var rows=new TreeSet<Integer>();
            for(int y=(int)top;y<top+height;y++)for(int x=(int)Math.ceil(left);x<right;x++) {
                int color=text.getRGB(x,y);
                if(color!=empty.getRGB(x,y)&&Math.max(color>>16&255,Math.max(color>>8&255,color&255))>200) {lit.add(y*10000+x);columns.add(x);rows.add(y);}
            }
            check(!lit.isEmpty(),"The focus name must be drawn: "+named.getFileName());
            var mask=new boolean[rows.last()-rows.first()+1][columns.last()-columns.first()+1];
            for(int point:lit)mask[point/10000-rows.first()][point%10000-columns.first()]=true;
            return mask;
        } catch(IOException failure) {throw new UncheckedIOException(failure);}
    }
    private static int[] plate(Minecraft client,String art) {
        try(var input=client.getResourceManager().open(Identifier.parse("hoi:textures/gui/"+art+".png"))) {
            var image=ImageIO.read(input);int from=0,to=0,start=-1;
            for(int y=0;y<=image.getHeight();y++) {
                boolean solid=y<image.getHeight()&&image.getRGB(image.getWidth()/2,y)>>>24>=128;
                if(solid&&start<0)start=y;
                if(!solid&&start>=0) {if(y-start>to-from) {from=start;to=y;}start=-1;}
            }
            return new int[]{from,to,image.getHeight()};
        } catch(IOException failure) {throw new UncheckedIOException(failure);}
    }
    private static FocusPayloads.Node node(FocusPayloads.View view,String id) {return view.nodes().stream().filter(node->node.id().equals(id)).findFirst().orElseThrow();}
    private static void check(boolean condition,String message) {if(!condition)throw new AssertionError(message);}
}
