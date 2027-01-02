package dev.hoi.client.screen.decision;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import dev.hoi.client.screen.dialog.DialogStack;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.decision.DecisionPayloads;
import dev.hoi.protocol.dialog.DialogView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.resources.Identifier;

public final class DecisionRowAlignmentTest {
    private static final int GRID=8,COST_RIGHT=GRID+432,BAR=28;
    private static final String COMMAND_POWER="KOR_kfxx_ramjet_engine_development",TWO_LINES="synthetic_two_line_name";
    private static final Map<String,List<String>> SOURCES=new LinkedHashMap<>();
    static {
        SOURCES.put("kor-kfxx",List.of("KOR_kfxx_fighter_project_mission",COMMAND_POWER,"KOR_kfxx_ai_flight_control_development"));
        SOURCES.put("kor-scene-target-active",List.of("KOR_increase_influence_in_south_asia@c:BRM","KOR_increase_influence_in_south_asia@c:CAM",
                "KOR_coronavirus_death_mission","KOR_coronavirus_infection_mission","KOR_arms_factory_gyungnam","KOR_arms_factory_ulsan","KOR_export_to_pol_k2"));
    }
    private record Scene(List<DecisionPayloads.Row> rows,List<DecisionPayloads.Category> categories,List<DialogView> events) {}
    record Box(int left,int top,int right,int bottom) {}
    private record Ink(int first,int last) { double center() { return (first+last+1)/2.0; } }
    private DecisionRowAlignmentTest() {}
    public static void run(ClientGameTestContext context,CountryHud hud) {
        String directory=System.getenv("HOI_DECISION_PREVIEW");
        if(directory==null || directory.isBlank())throw new AssertionError("HOI_DECISION_PREVIEW is required for the decision row alignment check");
        var original=context.computeOnClient(client->new int[]{client.options.guiScale().get(),client.getWindow().getScreenWidth(),client.getWindow().getScreenHeight()});
        try {
            var scene=scene(Path.of(directory));
            for(int[] size:new int[][]{{2560,1440}}) {
                context.getInput().resizeWindow(size[0],size[1]);
                context.runOnClient(client->client.options.guiScale().set(2));
                measure(context,hud,scene,size[0]+"x"+size[1]);
            }
        } catch(IOException error) {throw new UncheckedIOException(error);}
        finally {
            context.runOnClient(client->client.options.guiScale().set(original[0]));
            context.setScreen(()->null);
            context.getInput().resizeWindow(original[1],original[2]);context.waitTicks(3);
        }
    }
    private static Scene scene(Path directory) throws IOException {
        var rows=new ArrayList<DecisionPayloads.Row>();
        var categories=new LinkedHashMap<String,DecisionPayloads.Category>();
        for(var source:SOURCES.entrySet())for(var page:JsonParser.parseString(Files.readString(directory.resolve(source.getKey()+"-pages.json"),StandardCharsets.UTF_8)).getAsJsonArray()) {
            var view=new DecisionPayloads.Response("00000000-0000-0000-0000-000000000000",page.toString()).view();
            for(String id:source.getValue())view.rows().stream().filter(row->row.id().equals(id)).forEach(row->{
                rows.add(row);
                view.categories().stream().filter(category->category.id().equals(row.category())).forEach(category->categories.putIfAbsent(category.id(),
                        new DecisionPayloads.Category(category.id(),category.name(),"",category.icon(),"","",false)));
            });
        }
        if(rows.size()!=SOURCES.values().stream().mapToInt(List::size).sum())throw new AssertionError("Every alignment row must come from the server fixtures: "+rows.stream().map(DecisionPayloads.Row::id).toList());
        var command=rows.stream().filter(row->row.id().equals(COMMAND_POWER)).findFirst().orElseThrow();
        if(!command.costText().contains("£command_power"))throw new AssertionError("The alignment scene requires a command power cost: "+command.costText());
        rows.add(rows.indexOf(command)+1,copy(command,TWO_LINES,"신형 스텔스 도료 개발\n양자 레이더 개발",command.costText()));
        return new Scene(List.copyOf(rows),List.copyOf(categories.values()),List.of(event("새로운 10년",12),event("바른미래당의 최후",null)));
    }
    private static DialogView event(String title,Integer days) {
        return new DialogView(UUID.randomUUID().toString(),1,DialogView.Kind.EVENT,title,"","서울특별시 종로구 종로 54에 위치한 보신각에서 제야의 종소리가 울려 퍼졌습니다.","","","",List.of(),List.of(new DialogView.Choice("ok","확인")),"",days);
    }
    private static DecisionPayloads.Row copy(DecisionPayloads.Row row,String id,String name,String cost) {
        return new DecisionPayloads.Row(id,row.category(),row.categoryName(),row.categoryIcon(),name,row.description(),row.icon(),row.cost(),row.remainingHours(),row.status(),row.enabled(),
                cost,row.tooltip(),row.phase(),row.totalHours(),row.target(),row.highlightStates(),row.costMet(),row.progress());
    }
    private static void measure(ClientGameTestContext context,CountryHud hud,Scene scene,String size) throws IOException {
        var unnamed=new Scene(scene.rows().stream().map(row->copy(row,row.id()," ",row.costText())).toList(),
                scene.categories().stream().map(value->new DecisionPayloads.Category(value.id()," ","",value.icon(),"","",false)).toList(),
                scene.events().stream().map(event->event(" ",event.remainingDays())).toList());
        var free=new Scene(scene.rows().stream().map(row->copy(row,row.id(),row.name()," ")).toList(),scene.categories(),scene.events());
        var nameless=shot(context,hud,unnamed,"names-hidden-"+size);
        var costless=shot(context,hud,free,"costs-hidden-"+size);
        var full=shot(context,hud,scene,size);
        var bounds=context.computeOnClient(client->{
            var result=new LinkedHashMap<String,Box>();
            for(var child:((DecisionScreen)client.gui.screen()).children())if(child instanceof AbstractWidget widget)
                result.putIfAbsent(widget.getMessage().getString(),new Box(widget.getX()*2,widget.getY()*2,widget.getRight()*2,widget.getBottom()*2));
            return result;
        });
        var hits=context.computeOnClient(DecisionRowAlignmentTest::hits);
        var labels=context.computeOnClient(client->{
            var text=new DecisionText();
            text.load(client.getResourceManager());
            var result=new LinkedHashMap<String,String>();
            for(var row:scene.rows())result.put(row.id(),text.component(DecisionScreen.rowName(row)).getString());
            for(var category:scene.categories())result.put(category.id(),text.component(category.name()).getString());
            return result;
        });
        var widths=context.computeOnClient(client->{
            var text=new DecisionText();
            text.load(client.getResourceManager());
            var result=new LinkedHashMap<String,Integer>();
            for(var row:scene.rows())result.put(row.id(),dev.hoi.client.ui.UiNativeFont.VCR02_14.font().width(dev.hoi.client.ui.tooltip.TooltipKeywordIcons.decorateLines(text.component(DecisionScreen.rowCost(row)),false))*2);
            return result;
        });
        context.runOnClient(client->hide(client,"DIMENSIONS",new int[]{0,0},path->path.matches("(decision/(icon|reference|timer|ui/(select|track_|event_type))|recruitment/(expand|collapse)).*"),"decision/icon/gfx_decision_unknown"));
        context.waitTicks(2);
        var pictureless=image(context.takeScreenshot("hoi-decisions-alignment-pictures-hidden-"+size+"-gui2"));
        context.runOnClient(client->{
            cache("DIMENSIONS").clear();
            hide(client,"CONTENT_BOUNDS",new int[0],path->path.matches("(country/.*/flag|story/flags/.*).*"));
        });
        context.waitTicks(2);
        var flagless=image(context.takeScreenshot("hoi-decisions-alignment-flags-hidden-"+size+"-gui2"));
        context.runOnClient(client->cache("CONTENT_BOUNDS").clear());
        var art=context.computeOnClient(client->Map.of("ACTIVE",resource(client,"decision/ui/row/frame_0"),"READY",resource(client,"decision/ui/row/frame_1"),
                "category",resource(client,"decision/ui/category"),"event",resource(client,"decision/ui/event_row")));
        var icons=context.computeOnClient(client->{
            var screen=(DecisionScreen)client.gui.screen();
            var result=new LinkedHashMap<String,BufferedImage>();
            for(var row:scene.rows())result.put(row.id(),resource(client,icon(screen,row.icon())));
            for(var category:scene.categories())result.put(category.id(),resource(client,icon(screen,category.icon())));
            result.put("event",resource(client,"decision/ui/event_type/frame_1"));
            return result;
        });
        var report=new LinkedHashMap<String,Map<String,Double>>();
        var errors=new ArrayList<String>();
        for(var event:scene.events()) {
            var button=bounds.get(event.title());
            int top=top(full,art.get("event"),GRID-1,502,511,button.top());
            double center=top+band(art.get("event"));
            var values=new LinkedHashMap<String,Double>();
            values.put("바탕 띠",center);
            put(values,errors,event.title(),"사건 제목",center,ink(full,nameless,GRID+50,GRID+440,top-2,top+36,DecisionRowAlignmentTest::text));
            put(values,errors,event.title(),"사건 그림",center,placed(full,icons.get("event"),GRID+15,center));
            if(event.remainingDays()!=null)put(values,errors,event.title(),"남은 날짜",center,ink(full,null,GRID+440,GRID+501,top,top+33,p->(p&0xFFFFFF)==(dev.hoi.client.ui.UiMenuStyle.TEXT&0xFFFFFF)));
            report.put("사건 "+event.title(),values);
        }
        for(var category:scene.categories()) {
            String name=labels.get(category.id());
            int top=top(full,art.get("category"),GRID-4,503,515,bounds.get(name).top());
            double center=top+band(art.get("category"));
            var values=new LinkedHashMap<String,Double>();
            values.put("바탕 띠",center);
            put(values,errors,name,"분류 이름",center,ink(full,nameless,GRID+74,GRID+433,top,top+53,DecisionRowAlignmentTest::text));
            put(values,errors,name,"분류 그림",center,placed(full,icons.get(category.id()),GRID+10,center));
            control(values,errors,name,"분류 추적",center,ink(full,pictureless,GRID+435,GRID+459,top,top+53,p->true),bounds.get("분류 추적: "+name),hits.get("track-category/"+category.id()));
            control(values,errors,name,"접기 단추",center,ink(full,pictureless,GRID+470,GRID+495,top,top+53,p->true),bounds.get("분류 접기: "+name),null);
            report.put("분류 "+name,values);
        }
        for(var row:scene.rows()) {
            boolean targeted=row.target()!=null,counting=row.remainingHours()>0;
            String name=labels.get(row.id());
            var source=art.get(row.phase().equals("ACTIVE")?"ACTIVE":"READY");
            int top=top(full,source,targeted?GRID-1:GRID,506,511,bounds.get(name).top());
            double center=top+band(source);
            var values=new LinkedHashMap<String,Double>();
            values.put("바탕 띠",center);
            int costLeft=COST_RIGHT-widths.get(row.id());
            var icon=icons.get(row.id());
            put(values,errors,row.id(),"결정 그림",center,placed(full,icon,targeted?GRID+15:GRID+30-icon.getWidth()/2,center));
            var title=ink(full,nameless,GRID+(targeted?78:55),counting?GRID+405:costLeft-6,top,top+39,DecisionRowAlignmentTest::text);
            put(values,errors,row.id(),"결정 이름",center,title);
            if(!row.progress().isEmpty() && title!=null && title.last()>=top+BAR)errors.add(row.id()+" 결정 이름이 진행 막대와 겹침 "+title);
            if(targeted)put(values,errors,row.id(),"대상 국기",center,ink(full,flagless,GRID+46,GRID+75,top-2,top+42,p->true));
            if(counting) {
                put(values,errors,row.id(),"남은 날짜",center,ink(full,null,GRID+405,GRID+476,top,top+40,p->(p&0xFFFFFF)==Tooltips.GOLD));
                put(values,errors,row.id(),"시계 그림",center,ink(full,pictureless,GRID+477,GRID+506,top,top+40,p->light(p)>=140));
            } else {
                IntPredicate digit=p->(p&0xFFFFFF)==(Boolean.FALSE.equals(row.costMet())?Tooltips.BAD:Tooltips.GOLD);
                put(values,errors,row.id(),"비용 숫자",center,ink(full,null,costLeft,COST_RIGHT,top,top+40,digit));
                if(row.costText().isEmpty() || row.costText().startsWith("£") || row.costText().matches("[0-9]+"))
                    put(values,errors,row.id(),"비용 그림",center,ink(full,costless,costLeft,costLeft+18,top-2,top+42,digit.negate()));
                control(values,errors,row.id(),"추적 점",center,ink(full,pictureless,GRID+437,GRID+461,top,top+40,p->true),bounds.get("추적: "+name),hits.get("track/"+row.id()));
                control(values,errors,row.id(),"선택 단추",center,ink(full,pictureless,GRID+465,GRID+505,top,top+40,p->true),bounds.get("결정 실행: "+name),null);
            }
            report.put(row.id(),values);
        }
        Path file=context.computeOnClient(client->client.gameDirectory.toPath().resolve("screenshots").resolve("hoi-decisions-alignment-"+size+"-gui2.json"));
        Files.createDirectories(file.getParent());
        Files.writeString(file,new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(report),StandardCharsets.UTF_8);
        if(!errors.isEmpty())throw new AssertionError("Decision row elements must share the band centre within 1 pixel at GUI2: "+errors);
    }
    private static void put(Map<String,Double> values,List<String> errors,String owner,String part,double center,Ink ink) {
        if(ink==null) {errors.add(owner+" "+part+" missing");return;}
        values.put(part,ink.center());
        if(Math.abs(ink.center()-center)>1)errors.add(owner+" "+part+" "+(ink.center()-center));
    }
    private static void control(Map<String,Double> values,List<String> errors,String owner,String part,double center,Ink ink,Box button,Box hit) {
        put(values,errors,owner,part,center,ink);
        if(button==null) {errors.add(owner+" "+part+" control missing");return;}
        if(ink!=null && (ink.first()<button.top() || ink.last()>=button.bottom()))errors.add(owner+" "+part+" outside its control "+ink+" "+button);
        if(hit!=null && !hit.equals(button))errors.add(owner+" "+part+" tooltip area differs from its control "+hit+" "+button);
    }
    private static BufferedImage shot(ClientGameTestContext context,CountryHud hud,Scene scene,String name) throws IOException {
        var view=new DecisionPayloads.View("KOR",UUID.randomUUID().toString(),1,"",0,scene.rows().size(),hud,scene.rows(),scene.categories(),1);
        context.setScreen(()->{
            var screen=new DecisionScreen(view,request->{});
            var stack=new DialogStack(null,(event,choice)->{});
            screen.eventStack(stack);
            scene.events().forEach(stack::add);
            return screen;
        });
        context.getInput().setCursorPos(context.computeOnClient(client->client.getWindow().getScreenWidth())-4,4);
        context.waitTicks(3);
        return image(context.takeScreenshot("hoi-decisions-alignment-"+name+"-gui2"));
    }
    static int top(BufferedImage screen,BufferedImage art,int left,int from,int to,int guess) {
        int best=guess,pixels=0;
        long least=Long.MAX_VALUE;
        for(int shift=-3;shift<=3;shift++)for(int top=guess-8;top<=guess+8;top++) {
            long total=0;
            pixels=0;
            for(int y=0;y<art.getHeight();y++)for(int x=from;x<to;x++)if((art.getRGB(x,y)>>>24)>=240) {total+=Math.min(64,difference(screen.getRGB(left+shift+x,top+y),art.getRGB(x,y)));pixels++;}
            if(total<least) {least=total;best=top;}
        }
        if(pixels==0 || least>pixels*20L)throw new AssertionError("The original art must be drawn at its source size near "+left+","+guess+": "+least+"/"+pixels);
        return best;
    }
    private static Ink placed(BufferedImage screen,BufferedImage art,int left,double center) {
        int top=top(screen,art,left,0,art.getWidth(),(int)Math.round(center-art.getHeight()/2.0)),first=-1,last=-1;
        for(int y=0;y<art.getHeight();y++)for(int x=0;x<art.getWidth();x++)if((art.getRGB(x,y)>>>24)>=32) {
            if(first<0)first=y;
            last=y;
            break;
        }
        return new Ink(top+first,top+last);
    }
    private static boolean text(int color) {
        return IntStream.of(0xFFFFFF,Tooltips.GOLD,dev.hoi.client.ui.UiMenuStyle.TEXT).anyMatch(ink->difference(color,ink)<=12);
    }
    private static double band(BufferedImage art) {
        int first=-1,last=-1;
        for(int y=0;y<art.getHeight();y++) {
            long total=0;
            for(int x=0;x<art.getWidth();x++)total+=(art.getRGB(x,y)>>>24)==0?0:light(art.getRGB(x,y));
            if(total/(double)art.getWidth()>=80) {if(first<0)first=y;last=y;}
        }
        return (first+last+1)/2.0;
    }
    private static Ink ink(BufferedImage full,BufferedImage bare,int left,int right,int top,int bottom,IntPredicate counted) {
        int first=-1,last=-1;
        for(int y=top;y<bottom;y++)for(int x=left;x<right;x++)if((bare==null || difference(full.getRGB(x,y),bare.getRGB(x,y))>=24) && counted.test(full.getRGB(x,y))) {
            if(first<0)first=y;
            last=y;
            break;
        }
        return first<0?null:new Ink(first,last);
    }
    static int difference(int one,int two) {
        return Math.max(Math.abs((one>>16&255)-(two>>16&255)),Math.max(Math.abs((one>>8&255)-(two>>8&255)),Math.abs((one&255)-(two&255))));
    }
    private static int light(int color) { return ((color>>16&255)+(color>>8&255)+(color&255))/3; }
    static BufferedImage image(Path path) throws IOException { return ImageIO.read(path.toFile()); }
    static BufferedImage resource(Minecraft client,String path) {
        try(var input=client.getResourceManager().getResource(Identifier.parse("hoi:textures/gui/"+path+".png")).orElseThrow().open()) {return ImageIO.read(input);}
        catch(IOException error) {throw new UncheckedIOException(error);}
    }
    @SuppressWarnings("unchecked")
    private static Map<Identifier,int[]> cache(String name) {
        try {
            var field=UiAssets.class.getDeclaredField(name);
            field.setAccessible(true);
            return (Map<Identifier,int[]>)field.get(null);
        } catch(ReflectiveOperationException error) {throw new AssertionError(error);}
    }
    private static void hide(Minecraft client,String cache,int[] nothing,java.util.function.Predicate<String> paths,String... more) {
        var values=cache(cache);
        values.replaceAll((id,value)->id.getPath().startsWith("textures/gui/") && paths.test(id.getPath().substring(13).replace(".png",""))?nothing:value);
        for(String path:more)values.put(Identifier.parse("hoi:textures/gui/"+path+".png"),nothing);
    }
    private static String icon(DecisionScreen screen,String name) {
        try {
            var method=DecisionScreen.class.getDeclaredMethod("asset",String.class,String.class);
            method.setAccessible(true);
            String path=(String)method.invoke(screen,name,"icon");
            return UiAssets.imageHeight(path,20)>0?path:(String)method.invoke(screen,"GFX_decision_unknown","icon");
        } catch(ReflectiveOperationException error) {throw new AssertionError(error);}
    }
    static Map<String,Box> hits(Minecraft client) {
        try {
            var field=DecisionScreen.class.getDeclaredField("hits");
            field.setAccessible(true);
            var result=new LinkedHashMap<String,Box>();
            for(var hit:(List<?>)field.get(client.gui.screen())) {
                var values=new LinkedHashMap<String,Object>();
                for(var part:hit.getClass().getRecordComponents()) {
                    part.getAccessor().setAccessible(true);
                    values.put(part.getName(),part.getAccessor().invoke(hit));
                }
                int x=(int)values.get("x")*2,y=(int)values.get("y")*2;
                result.put((String)values.get("id"),new Box(x,y,x+(int)values.get("width")*2,y+(int)values.get("height")*2));
            }
            return result;
        } catch(ReflectiveOperationException error) {throw new AssertionError(error);}
    }
}
