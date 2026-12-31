package dev.hoi.client.screen.industry;

import com.google.gson.*;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiTextOutlineDigitsTest;
import dev.hoi.client.ui.industry.IndustryEquipmentDesigns;
import dev.hoi.protocol.industry.IndustryView;
import dev.hoi.protocol.menu.MenuTab;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.stream.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;

public final class IndustryProductionCellsTest {
    private static final Gson JSON=new Gson();
    private static final Map<String,String> LISTS=new LinkedHashMap<>();
    static {LISTS.put("infantry","보병 및 포병 장비 제작");LISTS.put("armor","기갑 차량 제작");LISTS.put("air","항공기 제작");LISTS.put("navy","함선 건조");}
    private static final List<String> MISSIONS=List.of("air_superiority","attack_logistics","cas","interception","naval_bomber","naval_patrol","port_strike","strategic_bomber");
    private static final Map<String,Integer> CROWDED=Map.of("P-8",7,"F-4E",8);
    private static final Map<String,String> GENERAL=Map.of("K2C1","개선된 현대식 보병장비","지휘 장비","지휘 장비","K-711","수송 차량화 I","K-3","3세대 주력전차","K-21","2세대 기계화",
            "Daegu-class","2020년형 구축함 함체","F-15K Slam Eagle","기초 다목적 기체","ZTZ-99A","3세대 주력전차","Shenyang J-15 Flying Shark","기초 함재기 기체","Xian H-6K","기초 대형 기체");
    private static final Map<String,List<String>> NAMES=Map.of("modern_tank_destroyer_equipment_1",List.of("기초 장갑 대전차 미사일","기초 장갑 대전차 미사일"),
            "transport_plane_equipment_1",List.of("1세대 수송기","1세대 수송기"),"motorized_rocket_equipment_1",List.of("M270 다연장 로켓 발사 체계","차량화 로켓포"));
    private IndustryProductionCellsTest() {}
    public static List<String> run(ClientGameTestContext game) {
        int previous=game.computeOnClient(c->c.options.guiScale().get());var failures=new ArrayList<String>();
        for(int[] size:List.of(new int[]{2560,1369},new int[]{2560,1440},new int[]{1280,720})) {
            game.getInput().resizeWindow(size[0],size[1]);game.runOnClient(c->c.options.guiScale().set(2));
            String suffix="-"+size[0]+"x"+size[1];boolean all=size[1]==1369;
            for(String file:List.of("production-source-fixture.json","production-china-fixture.json")) {
                var view=mixed(file);String country=view.country().toLowerCase(Locale.ROOT);
                game.runOnClient(c->view.lines().stream().map(line->equipment(view,line)).filter(e->GENERAL.containsKey(e.name())&&!GENERAL.get(e.name()).equals(IndustryEquipmentDesigns.generalName(e)))
                        .forEach(e->failures.add(country+" "+e.name()+": general name is "+IndustryEquipmentDesigns.generalName(e)+", not "+GENERAL.get(e.name()))));
                if(country.equals("kor"))game.runOnClient(c->NAMES.forEach((source,names)->{
                    var shown=view.equipment().stream().filter(e->source.equals(e.sourceEquipment())).map(e->List.of(e.name(),IndustryEquipmentDesigns.generalName(e))).distinct().toList();
                    if(!shown.equals(List.of(names)))failures.add(source+" shows "+shown+", not "+names);
                }));
                lines(game,view,country+suffix,failures);
                for(String group:LISTS.keySet())list(game,view,group,view.lines().stream().map(line->equipment(view,line)).filter(e->e.group().equals(group)).findFirst().orElseThrow().name(),all,country+"-"+group+suffix,failures);
            }
            var states=states();
            for(String group:LISTS.keySet())list(game,states,group,"",all,"states-"+group+suffix,failures);
        }
        game.setScreen(()->null);game.runOnClient(c->c.options.guiScale().set(previous));
        return failures;
    }
    private static JsonObject fixture(String file) {return JSON.toJsonTree(IndustryScreenChecks.bundledFixture(file)).getAsJsonObject();}
    private static IndustryView.Equipment equipment(IndustryView view,IndustryView.Line line) {return view.equipment().stream().filter(e->e.id().equals(line.equipment())).findFirst().orElseThrow();}
    private static IndustryView mixed(String file) {
        var source=IndustryScreenChecks.bundledFixture(file);var json=fixture(file);var turns=new HashMap<String,Integer>();
        var order=source.lines().stream().collect(Collectors.toMap(IndustryView.Line::id,line->turns.merge(equipment(source,line).group(),1,Integer::sum)));
        var lines=new JsonArray();
        source.lines().stream().sorted(Comparator.comparing(line->order.get(line.id()))).forEach(line->lines.add(JSON.toJsonTree(line)));
        json.add("lines",lines);return JSON.fromJson(json,IndustryView.class);
    }
    private static IndustryView states() {
        var json=fixture("production-source-fixture.json");var turns=new HashMap<String,Integer>();
        var used=json.getAsJsonArray("lines").asList().stream().map(line->line.getAsJsonObject().get("equipment").getAsString()).collect(Collectors.toSet());
        for(var value:json.getAsJsonArray("equipment")) {
            var item=value.getAsJsonObject();String id=item.get("id").getAsString();
            if(CROWDED.containsKey(item.get("name").getAsString()))item.getAsJsonObject("designer").add("missions",JSON.toJsonTree(MISSIONS.subList(0,CROWDED.get(item.get("name").getAsString()))));
            if(!item.get("unlocked").getAsBoolean()||used.contains(id)||id.startsWith("hoi:chassis/"))continue;
            int turn=turns.merge(item.get("group").getAsString(),1,Integer::sum);
            if(turn==1)item.addProperty("obsolete",true);
            if(turn==2)item.addProperty("id","hoi:blueprint/"+item.get("group").getAsString());
        }
        return JSON.fromJson(json,IndustryView.class);
    }
    private static IndustryScreen open(ClientGameTestContext game,IndustryView view) {
        var screen=game.computeOnClient(c->new IndustryScreen(MenuTab.PRODUCTION,view.session(),view,request->{}));
        game.setScreen(()->screen);return screen;
    }
    private static Stream<Button> buttons(IndustryScreen screen) {return screen.children().stream().filter(w->w instanceof Button).map(w->(Button)w);}
    private static void press(IndustryScreen screen,String name) {buttons(screen).filter(b->b.getMessage().getString().equals(name)).findFirst().orElseThrow(()->new AssertionError("Missing "+name)).onPress(new KeyEvent(InputConstants.KEY_RETURN,0,0));}
    private static BufferedImage shot(ClientGameTestContext game,String name) {
        game.getInput().setCursorPos(2,2);game.waitTicks(3);
        try {return javax.imageio.ImageIO.read(game.takeScreenshot("hoi-production-cells-"+name).toFile());} catch(java.io.IOException error) {throw new java.io.UncheckedIOException(error);}
    }
    private static void list(ClientGameTestContext game,IndustryView view,String group,String current,boolean all,String scene,List<String> failures) {
        var screen=open(game,view);
        String opener=current.isEmpty()?LISTS.get(group):current+" · 장비 교체";
        game.runOnClient(c->{
            for(int i=0;i<view.lines().size()&&buttons(screen).noneMatch(w->w.getMessage().getString().equals(opener));i++)screen.mouseScrolled(screen.productionLeft()+5,screen.height-20,0,-1);
            press(screen,opener);if(current.isEmpty())press(screen,"구형 장비 표시");
        });
        for(int page=0;;page++) {
            String name=scene+"-"+page;var image=shot(game,name);
            String last=game.computeOnClient(c->{
                int gui=c.getWindow().getGuiScale();var rows=buttons(screen).filter(b->b.getMessage().getString().startsWith("생산: ")).toList();
                if(rows.isEmpty())throw new AssertionError("No equipment in "+name);
                for(var row:rows)row(image,view,row,group,gui,name,failures);
                int before=rows.getFirst().getY();String first=rows.getFirst().getMessage().getString();
                for(int i=2;i<2*rows.size();i++)screen.mouseScrolled(rows.getFirst().getX()+5,before+5,0,-1);
                return buttons(screen).filter(b->b.getMessage().getString().startsWith("생산: ")).findFirst().map(b->b.getMessage().getString().equals(first)&&b.getY()==before).orElse(true)?"end":"";
            });
            if(!all||!last.isEmpty()||page>12)return;
        }
    }
    private static void row(BufferedImage image,IndustryView view,Button row,String group,int gui,String scene,List<String> failures) {
        String name=row.getMessage().getString().substring(4),label=scene+" "+name;boolean naval=group.equals("navy");
        double scale=(row.getWidth()+25)/458.0,unit=row.getHeight()*gui/80.0,top=row.getY()*gui;
        int left=row.getX()+(int)Math.round((naval?62:206)*scale),right=row.getX()+(int)Math.round(337*scale)-3;
        if(group.equals("air")) {int role=(int)Math.round(27*scale);right=Math.min(right,row.getX()+(int)Math.round(366*scale)-Math.max(3,(int)Math.round(5*scale))-role-3);}
        boolean crowded=view.equipment().stream().anyMatch(e->e.group().equals("air")&&e.name().equals(name)&&e.designer()!=null&&e.designer().missions().size()>6);
        int[] ink=ink(image,left*gui,top,right*gui,top+(crowded?40:60)*unit);
        if(ink.length==0) {failures.add(label+": no name and no type");return;}
        cell(Arrays.stream(ink).filter(y->y<ink[0]+8*gui).toArray(),gui,top+3*unit,top+20*unit,label+": name",failures);
        if(!edged(image,left*gui,ink[0],right*gui,ink[0]+8*gui,gui))failures.add(label+": the name has no black edge");
        int[] type=Arrays.stream(ink).filter(y->y>=ink[0]+8*gui).toArray();
        var general=view.equipment().stream().filter(e->e.unlocked()&&e.group().equals(group)&&e.name().equals(name)).map(IndustryEquipmentDesigns::generalName).distinct().toList();
        if(type.length==0) {if(!general.contains(name))failures.add(label+": general name is missing");return;}
        int[] drawn=columns(image,left*gui,type[0],right*gui,Math.min(type[type.length-1]+1,type[0]+9*gui));int room=right-left;
        if(general.stream().noneMatch(text->!text.equals(name)&&(width(text)>room||Math.abs(drawn[1]-drawn[0]+1-width(text)*gui)<=2*gui)))failures.add(label+": draws "+(drawn[1]-drawn[0]+1)+" pixels, not "+general);
        int gap=type[0]-ink[0]-7*gui,want=(int)Math.round((crowded?6:8)*unit);
        if(gap!=want)failures.add(label+": type starts "+gap+" pixels below the name, not "+want);
        inside(type,gui,top+21*unit,top+(crowded?38:58)*unit,label+": type",failures);
        if(!edged(image,left*gui,type[0],right*gui,type[type.length-1]+1,gui))failures.add(label+": the type has no black edge");
        if(crowded&&type[type.length-1]+1>=(row.getY()+Math.round(40*scale))*gui)failures.add(label+": the edge of the type reaches the missions");
    }
    private static void lines(ClientGameTestContext game,IndustryView view,String scene,List<String> failures) {
        var screen=open(game,view);
        for(boolean folded:List.of(false,true)) {
            if(folded)game.runOnClient(c->{for(int i=0;i<4;i++)press(screen,"생산 라인 접기");});
            String name=scene+"-lines-"+(folded?"folded":"open");var image=shot(game,name);
            game.runOnClient(c->{
                int gui=c.getWindow().getGuiScale(),left=screen.productionLeft();float scale=UiMenuStyle.frame(UiMenuStyle.window(MenuTab.PRODUCTION),screen.width,screen.panelWidth()).scale();
                var folds=buttons(screen).filter(b->Set.of("생산 라인 접기","생산 라인 펼치기").contains(b.getMessage().getString())).toList();
                if(folds.isEmpty())throw new AssertionError("No production lines in "+name);
                for(var fold:folds) {
                    int top=fold.getY()-Math.round(8*scale);String label=name+" line "+(folds.indexOf(fold)+1);
                    for(var part:Map.of("number",new int[]{3,20},"name",new int[]{40,194},"factories",new int[]{404,453}).entrySet()) {
                        int[] at=part.getValue();
                        cell(ink(image,(left+Math.round(at[0]*scale))*gui,(top+2*scale)*gui-gui,(left+Math.round(at[1]*scale))*gui,(top+28*scale)*gui),gui,(top+2*scale)*gui,(top+28*scale)*gui,label+": "+part.getKey(),failures);
                    }
                }
                for(var picture:buttons(screen).filter(b->b.getMessage().getString().endsWith(" · 장비 교체")&&b.getHeight()>Math.round(30*scale)).toList()) {
                    int strip=picture.getY()+Math.round(53*scale),bottom=picture.getY()+picture.getHeight();
                    String equipment=picture.getMessage().getString().replace(" · 장비 교체",""),label=name+" "+equipment+": type";
                    int first=(picture.getX()+2)*gui,last=(picture.getX()+picture.getWidth()-2)*gui;
                    cell(ink(image,first,strip*gui,last,bottom*gui),gui,strip*gui,bottom*gui,label,failures);
                    if(!edged(image,first,strip*gui,last,bottom*gui,gui))failures.add(label+" has no black edge");
                    int[] drawn=columns(image,first,strip*gui,last,bottom*gui);
                    var general=view.equipment().stream().filter(e->e.name().equals(equipment)).map(IndustryEquipmentDesigns::generalName).distinct().toList();
                    if(general.stream().noneMatch(text->width(text)*gui>last-first||drawn[0]-first<=2*gui&&Math.abs(drawn[1]-drawn[0]+1-width(text)*gui)<=2*gui))failures.add(label+" is drawn at "+(drawn[0]-first)+"-"+(drawn[1]-first)+", not from the left as "+general);
                }
            });
        }
    }
    private static int[] ink(BufferedImage image,double left,double top,double right,double bottom) {
        return IntStream.range((int)Math.round(top),(int)Math.round(bottom)).filter(y->IntStream.range((int)Math.round(left),(int)Math.round(right)).anyMatch(x->(image.getRGB(x,y)|0xFF000000)==UiMenuStyle.TEXT)).toArray();
    }
    private static int[] columns(BufferedImage image,int left,int top,int right,int bottom) {
        int[] found=IntStream.range(left,right).filter(x->IntStream.range(top,bottom).anyMatch(y->(image.getRGB(x,y)|0xFF000000)==UiMenuStyle.TEXT)).toArray();
        return found.length==0?new int[]{left,left}:new int[]{found[0],found[found.length-1]};
    }
    private static boolean edged(BufferedImage image,int left,int top,int right,int bottom,int gui) {
        return IntStream.range(top,bottom).allMatch(y->IntStream.range(left+gui,right-gui).filter(x->(image.getRGB(x,y)|0xFF000000)==UiMenuStyle.TEXT)
                .allMatch(x->IntStream.range(0,9).allMatch(i->(image.getRGB(x+i%3-1,y+i/3-1)|0xFF000000)==0xFF000000||UiTextOutlineDigitsTest.edge((column,row)->column>=right||text(image,column,row),x+i%3-1,y+i/3-1)<1)));
    }
    private static boolean text(BufferedImage image,int x,int y) {return x>=0&&y>=0&&x<image.getWidth()&&y<image.getHeight()&&(image.getRGB(x,y)|0xFF000000)==UiMenuStyle.TEXT;}
    private static int width(String text) {return Minecraft.getInstance().font.width(text);}
    private static void cell(int[] ink,int gui,double top,double bottom,String label,List<String> failures) {
        if(ink.length==0) {failures.add(label+" is missing");return;}
        if(Math.abs(ink[0]+7*gui/2.0-(top+bottom)/2)>1)failures.add(label+" is not centred: rows "+ink[0]+"-"+ink[ink.length-1]+", cell "+top+"-"+bottom);
        inside(ink,gui,top,bottom,label,failures);
    }
    private static void inside(int[] ink,int gui,double top,double bottom,String label,List<String> failures) {
        int first=ink[0],last=ink[ink.length-1];
        if(bottom-top<8*gui)last=Math.min(last,first+7*gui-1);
        if(first+.5<top||last+.5>bottom)failures.add(label+" leaves its cell: rows "+first+"-"+last+", cell "+top+"-"+bottom);
    }
}
