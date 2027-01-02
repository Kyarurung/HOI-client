package dev.hoi.client.screen.politics;

import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.screen.ScreenMenu;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.menu.MenuPayloads;
import dev.hoi.protocol.menu.MenuTab;
import dev.hoi.protocol.menu.MenuView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class PoliticsPartyRowsTest {
    private static final int[] INKS={Tooltips.BAD,Tooltips.GOOD,Tooltips.GOLD,0xFFFFFF};
    private static final String CODES="RGYW";
    private record Ink(int first,int last) {
        double center() { return (first+last+1)/2.0; }
        int height() { return last-first+1; }
    }
    private record Area(int nameLeft,int nameRight,int top,int bottom,int box,int plainLeft) {}
    private PoliticsPartyRowsTest() {}
    public static void run(ClientGameTestContext context) {
        String directory=System.getenv("HOI_POLITICS_CHOICE_PREVIEW");
        if(directory==null || directory.isBlank())throw new AssertionError("HOI_POLITICS_CHOICE_PREVIEW is required for the party row check");
        String art=System.getenv("HOI_POLITICS_ART_PREVIEW");
        if(art==null || art.isBlank())throw new AssertionError("HOI_POLITICS_ART_PREVIEW is required for the long party list");
        var original=context.computeOnClient(client->new int[]{client.options.guiScale().get(),client.getWindow().getScreenWidth(),client.getWindow().getScreenHeight()});
        try {
            var china=menu(directory,"prc-menu");
            var errors=new ArrayList<String>();
            var all=new ArrayList<>(parties(china));
            parties(menu(art,"kor-cabinet-menu")).stream().filter(entry->all.stream().noneMatch(other->other.detail().equals(entry.detail()))).forEach(all::add);
            measure(context,china,false,errors);
            measure(context,marked(china,all,true,1),true,errors);
            if(!errors.isEmpty())throw new AssertionError("Party rows must not overlap, must share one centre line and must all be reachable: "+errors);
        } catch(IOException error) {throw new UncheckedIOException(error);}
        finally {
            context.setScreen(()->null);
            context.runOnClient(client->client.options.guiScale().set(original[0]));
            context.getInput().resizeWindow(original[1],original[2]);context.waitTicks(3);
        }
    }
    private static MenuView menu(String directory,String name) throws IOException { return new MenuPayloads.OpenScreen(Files.readString(Path.of(directory,name+".json"),StandardCharsets.UTF_8)).view(); }
    private static List<MenuView.Entry> parties(MenuView view) {
        return view.page(MenuTab.POLITICS).sections().stream().flatMap(section->section.entries().stream()).filter(entry->entry.icon().startsWith("politics/party/")).toList();
    }
    private static MenuView marked(MenuView china,boolean named,int leader) { return marked(china,parties(china),named,leader); }
    private static MenuView marked(MenuView china,List<MenuView.Entry> source,boolean named,int leader) {
        var shown=parties(china);
        var rows=IntStream.range(0,source.size()).mapToObj(i->new MenuView.Entry(named?"§"+CODES.charAt(i%4)+source.get(i).name().replaceAll("§.",""):" ",source.get(i).value(),source.get(i).detail(),i==leader?.5:.05,"politics/party/ffffff")).toList();
        var pages=china.pages().stream().map(page->page.tab()!=MenuTab.POLITICS?page:new MenuView.Page(page.tab(),page.sections().stream().map(section->
                section.entries().stream().noneMatch(shown::contains)?section:new MenuView.Section(section.title(),section.icon(),
                        Stream.concat(section.entries().stream().filter(entry->!shown.contains(entry)),rows.stream()).toList())).toList())).toList();
        return new MenuView(china.country(),china.countryName(),china.date(),china.speed(),pages,china.hud());
    }
    private static BufferedImage shot(ClientGameTestContext context,MenuView view,String name) throws IOException {
        context.setScreen(()->new ScreenMenu(view));
        context.getInput().setCursorPos(context.computeOnClient(client->client.getWindow().getScreenWidth())-4,context.computeOnClient(client->client.getWindow().getScreenHeight())-4);
        context.waitTicks(3);
        return ImageIO.read(context.takeScreenshot("hoi-politics-parties-"+name).toFile());
    }
    private static void measure(ClientGameTestContext context,MenuView china,boolean overflow,List<String> errors) throws IOException {
        int gui=2;
        String label="2560x1440-gui2"+(overflow?"-long":"");
        context.getInput().resizeWindow(2560,1440);
        context.runOnClient(client->client.options.guiScale().set(gui));context.waitTicks(3);
        shot(context,china,label);
        int count=parties(china).size();
        var report=new LinkedHashMap<String,Object>();
        var first=shot(context,marked(china,true,1),"marked-"+label);
        var area=context.computeOnClient(client->{
            var layout=((ScreenMenu)client.gui.screen()).politicsLayout();
            return new Area(Math.round(layout.x(529)*gui),Math.round(layout.x(686)*gui),Math.round(layout.y(251)*gui),Math.round(layout.y(424)*gui),Math.round(layout.x(517.5)*gui),Math.round(layout.x(530)*gui)+45*gui);
        });
        var rows=rows(first,area,0,gui);
        report.put("처음",rows);
        check(context,parties(china),rows,0,gui,label+" 처음",errors);
        if(rows.size()>1) {
            var one=shot(context,marked(china,false,1),"band-1-"+label);
            var other=shot(context,marked(china,false,count-1),"band-2-"+label);
            var band=ink(area.plainLeft(),area.nameRight(),area.top(),area.bottom(),2*gui,(x,y)->difference(one.getRGB(x,y),other.getRGB(x,y))>=16);
            report.put("1위 바탕",band);
            if(band.isEmpty())errors.add(label+" 1위 바탕 없음");
            else if(Math.abs(band.getFirst().center()-rows.get(1).center())>1)errors.add(label+" 1위 바탕 "+(band.getFirst().center()-rows.get(1).center()));
            var boxes=ink(area.box()-1,area.box()+2,area.top(),area.bottom(),1,(x,y)->light(first.getRGB(x,y))>=100);
            report.put("정당색 칸",boxes);
            for(int i=0;i<rows.size() && rows.get(i).last()<area.bottom()-gui;i++) {
                if(i>=boxes.size()) {errors.add(label+" "+i+"번 정당색 칸 없음");break;}
                if(Math.abs(boxes.get(i).center()-rows.get(i).center())>1)errors.add(label+" "+i+"번 정당색 칸 "+(boxes.get(i).center()-rows.get(i).center()));
            }
        }
        context.setScreen(()->new ScreenMenu(marked(china,true,1)));context.waitTicks(2);
        int offset=context.computeOnClient(client->{
            var screen=(ScreenMenu)client.gui.screen();var list=screen.politicsLayout().parties();
            int x=list.x()+list.width()/2,y=list.y()+list.height()/3,steps=0;
            String before=screen.politicsHover(x,y).detail();
            while(steps<count) {
                if(!screen.mouseScrolled(x,y,0,-1))throw new AssertionError("The wheel must scroll the party list");
                String after=screen.politicsHover(x,y).detail();
                if(after.equals(before))break;
                before=after;steps++;
            }
            return steps;
        });
        context.waitTicks(3);
        var last=ImageIO.read(context.takeScreenshot("hoi-politics-parties-scrolled-"+label).toFile());
        var end=rows(last,area,offset,gui);
        report.put("끝까지 내린 칸 수",offset);
        report.put("끝",end);
        check(context,parties(china),end,offset,gui,label+" 끝",errors);
        if(offset+end.size()!=count)errors.add(label+" 마지막 정당이 보이지 않음: "+offset+"+"+end.size()+"/"+count);
        else if(end.getLast().height()<end.stream().mapToInt(Ink::height).max().orElse(0)-1)errors.add(label+" 마지막 정당이 잘림: "+end.getLast());
        if(overflow!=offset>0)errors.add(label+" 내린 칸 수: "+offset);
        if(overflow) {
            controls(context,marked(china,true,1),false,label+" 창",errors);
            controls(context,marked(china,true,1),true,label+" 나라 고르기",errors);
        }
        Path file=context.computeOnClient(client->client.gameDirectory.toPath().resolve("screenshots").resolve("hoi-politics-parties-"+label+".json"));
        Files.writeString(file,new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(report),StandardCharsets.UTF_8);
    }
    private static MouseButtonEvent left(double x,double y) { return new MouseButtonEvent(x,y,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0)); }
    private static void controls(ClientGameTestContext context,MenuView view,boolean preview,String label,List<String> errors) {
        var details=parties(view).stream().map(MenuView.Entry::detail).toList();int count=details.size();
        context.setScreen(()->preview?ScreenMenu.selection(view):new ScreenMenu(view));context.waitTicks(2);
        context.runOnClient(client->{
            var screen=(ScreenMenu)client.gui.screen();var layout=screen.politicsLayout();
            double shift=preview?screen.selectionLeft():0,x=layout.x(600),y=layout.y(260),bar=shift+layout.x(687)+4,top=layout.y(251)+3,bottom=layout.y(424)-3;
            java.util.function.IntSupplier first=()->details.indexOf(screen.politicsHover(x,y).detail());
            screen.mouseScrolled(shift+x,y,0,-1);
            if(first.getAsInt()!=1)errors.add(label+" 휠 한 칸: "+first.getAsInt());
            screen.mouseClicked(left(bar,top),false);screen.mouseReleased(left(bar,top));
            if(first.getAsInt()!=0)errors.add(label+" 위 화살표: "+first.getAsInt());
            screen.mouseClicked(left(bar,bottom),false);screen.mouseReleased(left(bar,bottom));
            if(first.getAsInt()!=1)errors.add(label+" 아래 화살표: "+first.getAsInt());
            for(int i=0;i<count;i++)screen.mouseScrolled(shift+x,y,0,-1);
            int end=first.getAsInt();
            screen.mouseClicked(left(bar,top+9),false);
            if(first.getAsInt()!=0)errors.add(label+" 막대 위쪽 누르기: "+first.getAsInt());
            screen.mouseDragged(left(bar,bottom),0,bottom-top);
            if(first.getAsInt()!=end || end==0)errors.add(label+" 막대 끌기: "+first.getAsInt()+"/"+end);
            screen.mouseReleased(left(bar,bottom));
            screen.mouseDragged(left(bar,top),0,top-bottom);
            if(first.getAsInt()!=end)errors.add(label+" 놓은 뒤에도 움직임: "+first.getAsInt());
        });
    }
    private static void check(ClientGameTestContext context,List<MenuView.Entry> parties,List<Ink> rows,int offset,int gui,String label,List<String> errors) {
        if(rows.size()<2) {errors.add(label+" 줄을 찾지 못함: "+rows);return;}
        for(int i=1;i<rows.size();i++)if(rows.get(i).first()<=rows.get(i-1).last())errors.add(label+" "+(i-1)+"번과 "+i+"번 이름이 겹침: "+rows.get(i-1)+" "+rows.get(i));
        context.runOnClient(client->{
            var screen=(ScreenMenu)client.gui.screen();
            double x=screen.politicsLayout().x(600);
            for(int i=0;i<rows.size();i++)for(double y:new double[]{rows.get(i).first()+.5,rows.get(i).center(),rows.get(i).last()+.5}) {
                var hovered=screen.politicsHover(x,y/gui);
                if(hovered==null || !hovered.detail().equals(parties.get(offset+i).detail()))errors.add(label+" "+(offset+i)+"번 줄 "+(y-rows.get(i).first())+"px 위치의 툴팁이 "+(hovered==null?"없음":hovered.detail()));
            }
        });
    }
    private static List<Ink> rows(BufferedImage image,Area area,int offset,int gui) {
        var colors=new ArrayList<List<Ink>>();
        for(int color:INKS)colors.add(ink(area.nameLeft(),area.nameRight(),area.top(),area.bottom(),2*gui,(x,y)->(image.getRGB(x,y)&0xFFFFFF)==color));
        var result=new ArrayList<Ink>();
        for(int i=0;;i++) {
            var found=colors.get((offset+i)%4);
            if(i/4>=found.size())return result;
            result.add(found.get(i/4));
        }
    }
    private interface Counted { boolean test(int x,int y); }
    private static List<Ink> ink(int left,int right,int top,int bottom,int gap,Counted counted) {
        var result=new ArrayList<Ink>();
        for(int y=top;y<bottom;y++) {
            int row=y;
            if(IntStream.range(left,right).noneMatch(x->counted.test(x,row)))continue;
            if(result.isEmpty() || y-result.getLast().last()>gap)result.add(new Ink(y,y));
            else result.set(result.size()-1,new Ink(result.getLast().first(),y));
        }
        return result;
    }
    private static int difference(int one,int two) {
        return Math.max(Math.abs((one>>16&255)-(two>>16&255)),Math.max(Math.abs((one>>8&255)-(two>>8&255)),Math.abs((one&255)-(two&255))));
    }
    private static int light(int color) { return ((color>>16&255)+(color>>8&255)+(color&255))/3; }
}
