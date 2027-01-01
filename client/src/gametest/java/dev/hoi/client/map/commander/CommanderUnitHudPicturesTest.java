package dev.hoi.client.map.commander;

import dev.hoi.client.map.commander.CommanderUnitHud.CommanderHudBox;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.unit.UnitHud.*;
import dev.hoi.protocol.unit.UnitHudHover.*;
import java.awt.image.BufferedImage;
import java.util.*;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

final class CommanderUnitHudPicturesTest {
    private record Shown(String name,int x,int y,int width,int height,int tint,Part part) {}
    private record Case(Counter counter,List<Shown> shown) {}
    private static final Shown TRAINING=new Shown("training",54,8,12,12,0xFFFFFF,Part.LIST),SKULL=new Shown("attrition",-4,-1,16,16,0xFF4D4D,Part.ATTRITION);
    private static final List<Request> REQUESTS=new ArrayList<>();
    private CommanderUnitHudPicturesTest() {}
    private static Shown shield(int frame){return new Shown("entrenchment/frame_"+frame,56,8,8,11,0xFFFFFF,Part.ENTRENCHMENT);}
    private static Shown mission(int frame){return new Shown("commander/commands/onmap_mission_unit_counter_types/frame_"+frame,63,5,26,26,0xFFFFFF,Part.LIST);}
    private static Shown action(int frame){return new Shown("action/frame_"+frame,54,7,12,12,0xFFFFFF,Part.ACTION);}
    static void answers(){REQUESTS.clear();}
    static void answer(Request request) {
        REQUESTS.add(request);String key=request.keys().getFirst(),type=key.substring(key.lastIndexOf('|')+1);
        String fleet="§e제1 전대§r(§e대한민국§r): 함선 §e24§r척(주력함 §e5§r척)",wing="§e제11전투비행단§r\n£wing_types_map|1§a100§r/100 (§a100%§r)";
        int shown=CommanderUnitHud.boxes().stream().map(CommanderHudBox::counter).filter(row->request.keys().contains(row.key())).mapToInt(Counter::count).sum(),count=shown<1?20:shown,mechanized=count/10;
        CommanderUnitHover.accept(switch(request.part()) {
            case ENTRENCHMENT -> new Tooltip(request.sequence(),"이 부대들은 §e참호 방어§r 중입니다. 평균 방어전 혜택은 §a24%§r입니다.","");
            case ACTION -> new Tooltip(request.sequence(),"부대 행동이 합산된 수치:\n§e1§r - 대기\n§e"+Math.max(1,count-1)+"§r - 이동","");
            case ATTRITION -> new Tooltip(request.sequence(),"§c§e2§r§c개 부대가 손실의 영향을 받고 있습니다!\n현재 최대 손실율: §e20%§r§r","");
            case MISSION -> new Tooltip(request.sequence(),"§c부여된 임무가 없는 비행단§r","");
            case LIST -> type.startsWith("unknown_")?new Tooltip(request.sequence(),"정보가 부족하여 부대의 세부 사항을 알 수 없습니다.","")
                    :type.startsWith("navy_")?new Tooltip(request.sequence(),fleet,"평균 조직력: §e77%§r\n평균 내구도: §e94%§r\n5 £ship_heavy_cruiser_icon_small|1    19 £ship_destroyer_icon_small|1 ")
                    :type.startsWith("air_")?new Tooltip(request.sequence(),wing,"")
                    :new Tooltip(request.sequence(),"§e대한민국§r의 §e보병사단§r §e"+(count-mechanized)+"§r개"+(mechanized<1?"":"\n§e대한민국§r의 §e제1기계화보병사단§r §e"+mechanized+"§r개"),"평균 조직력: §e77%§r\n평균 내구도: §e94%§r\n"+count*7+" £unit_infantry_icon_small   "+count*7/10+" £unit_recon_icon_small");
        });
    }
    private static Counter army(String stack,int count,Status status,int entrenchment,int action,boolean attrition) {
        return new Counter(stack,"KOR","infantry",count,0,0,0,.77,.94,0,status,Allegiance.OURS,entrenchment,action,attrition,Counter.NO_COLOR);
    }
    private static List<Case> cases() {
        var cases=new ArrayList<Case>();
        cases.add(new Case(army("none",2,Status.IDLE,0,1,false),List.of()));
        cases.add(new Case(army("partial",4,Status.IDLE,1,1,false).withColor(0xD43B3B),List.of(shield(0))));
        cases.add(new Case(army("full",20,Status.IDLE,2,1,false).withColor(0x3B6FD4),List.of(shield(1))));
        cases.add(new Case(army("moving",2,Status.IDLE,2,4,false),List.of(action(4))));
        cases.add(new Case(army("training",24,Status.TRAINING,2,1,false).withColor(0xE0C040),List.of(TRAINING)));
        cases.add(new Case(army("attrition",4,Status.IDLE,1,1,true),List.of(SKULL,shield(0))));
        cases.add(new Case(army("mixed",12,Status.IDLE,2,0,true),List.of(SKULL,action(0))));
        cases.add(new Case(army("trained-move",3,Status.TRAINING,0,4,false),List.of(TRAINING,action(4))));
        cases.add(new Case(army("hundreds",288,Status.IDLE,0,4,false),List.of(action(4))));
        cases.add(new Case(army("hundreds-full",288,Status.IDLE,2,1,false).withColor(0x8A3BD4),List.of(shield(1))));
        for(int line=0;line<2;line++)cases.add(new Case(army("hidden-"+line,7,Status.TRAINING,2,4,true).withColor(0xD43B3B).withAllegiance(line==0?Allegiance.OURS:Allegiance.ENEMY).concealed(line),List.of()));
        for(int action:new int[]{2,3,5,6,7,8,10,11})cases.add(new Case(army("action-"+action,20,Status.IDLE,0,action,false),List.of(action(action))));
        var fleet=new Counter("fleet","KOR","navy_heavy_cruiser",24,0,0,0,.77,.94,5,Status.TRAINING).withAllegiance(Allegiance.OURS).withColor(0x35C4C4).withMission(8);
        cases.add(new Case(fleet,List.of(mission(7))));var reserve=new Counter("fleet-reserve",fleet.country(),fleet.type(),fleet.count(),0,0,0,.77,.94,5,Status.IDLE).withAllegiance(Allegiance.OURS);
        cases.add(new Case(reserve,List.of()));cases.add(new Case(new Counter("fleet-colored",reserve.country(),reserve.type(),reserve.count(),0,0,0,.77,.94,5,Status.IDLE).withAllegiance(Allegiance.OURS).withColor(fleet.color()),List.of()));
        cases.add(new Case(new Counter("wing-idle","KOR","air_fighter",100,0,0,0,1,.6,0,Status.IDLE).withAllegiance(Allegiance.OURS).withColor(0xD48A3B),List.of(new Shown("no_orders",-10,8,12,14,0xFFFFFF,Part.MISSION))));
        cases.add(new Case(new Counter("wing-training","KOR","air_cas",40,0,0,0,1,.4,0,Status.TRAINING).withAllegiance(Allegiance.OURS),List.of(new Shown("air_training",-14,7,14,14,0xFFFFFF,Part.MISSION))));
        return cases;
    }
    private static Snapshot snapshot(Minecraft client,List<Case> cases) {
        var camera=client.gameRenderer.mainCamera();var center=camera.position().add(new Vec3(camera.forwardVector()).scale(12));
        var right=new Vec3(camera.leftVector()).scale(-1);var up=new Vec3(camera.upVector());double step=Math.min(2.6,2.9*client.getWindow().getWidth()/client.getWindow().getHeight());
        var rows=new ArrayList<Counter>();
        for(int i=0;i<cases.size();i++) {
            var c=cases.get(i).counter();var at=center.add(right.scale((i%5-2)*step)).add(up.scale((2-i/5)*1.5));
            rows.add(new Counter(c.stack(),c.country(),c.type(),c.count(),at.x,at.y-3.1,at.z,c.organization(),c.strength(),c.capitals(),c.status(),c.allegiance(),c.entrenchment(),c.action(),c.attrition(),c.color()));
        }
        return new Snapshot(client.level.dimension().identifier().toString(),rows);
    }
    static List<String> run(ClientGameTestContext context,String name,boolean hover) {
        var failures=new ArrayList<String>();var cases=cases();
        context.setScreen(CommanderUnitHudNumbersTest.CommanderTestBackdrop::new);context.getInput().setCursorPos(1,1);context.waitTicks(2);
        context.runOnClient(client->{CommanderUnitHud.reset();CommanderUnitHud.accept(snapshot(client,cases));});context.waitTicks(3);
        var boxes=context.computeOnClient(client->CommanderUnitHud.boxes());int pixels=context.computeOnClient(client->client.getWindow().getGuiScale());
        var font=texture(context,"minecraft:textures/font/ascii.png");var image=CommanderUnitHudNumbersTest.read(context.takeScreenshot("hoi-unit-hud-pictures-"+name));
        for(var test:cases) {
            String label=test.counter().stack()+" ";var box=boxes.stream().filter(row->row.counter().stack().equals(test.counter().stack())).findFirst().orElse(null);
            if(box==null){failures.add(label+"is not on the screen");continue;}
            var names=box.pictures().stream().map(CommanderUnitHud.Picture::name).toList();
            if(!names.equals(test.shown().stream().map(Shown::name).toList())){failures.add(label+"shows "+names);continue;}
            double dots=.5*box.scale()*pixels;int clear=CommanderUnitHudNumbersTest.edge(57,dots);
            for(int i=0;i<names.size();i++) {
                var shown=test.shown().get(i);var drawn=box.pictures().get(i);boolean covered=i+1<names.size()&&shown==TRAINING;
                if(!covered)picture(image,texture(context,"hoi:textures/gui/"+(shown.name().startsWith("commander/")?"":"unit_hud/")+shown.name()+".png"),box,pixels,shown,test.counter()).forEach(text->failures.add(label+shown.name()+" "+text));
                if(drawn.part()!=shown.part())failures.add(label+shown.name()+" answers for "+drawn.part());
                if(shown.x()>0)clear=Math.min(clear,drawn.x());
            }
            if(!test.counter().navy()||names.isEmpty())edge(context,image,box,pixels).forEach(text->failures.add(label+text));
            if(test.counter().unknown())concealed(context,image,box,pixels).forEach(text->failures.add(label+text));
            if(!test.counter().navy())CommanderUnitHudNumbersTest.number(image,font,box,pixels,test.counter().unknown()?"?":Integer.toString(test.counter().count()),34,6,57,20,clear).forEach(text->failures.add(label+text));
        }
        if(hover)pointing(context,cases,boxes,pixels,name).forEach(failures::add);
        context.runOnClient(client->failures.addAll(answers(client)));
        context.setScreen(()->null);context.waitTicks(2);
        return failures.stream().map(text->name+": "+text).toList();
    }
    private static List<String> edge(ClientGameTestContext context,BufferedImage image,CommanderHudBox box,int pixels) {
        var c=box.counter();boolean navy=c.navy(),colored=c.color()!=Counter.NO_COLOR;int from=navy?66:58,to=navy?71:64,bottom=navy?33:25,left=colored?navy?63:55:0,top=colored?2:0,tint=colored?c.color():relation(c),checked=0;double dots=.5*box.scale()*pixels;
        var source=texture(context,"hoi:textures/gui/unit_hud/"+(navy?"navy":"army")+(colored?"_group_marker":"_background")+".png");
        for(int y=(int)(3*dots);y<bottom*dots;y++)for(int x=(int)(from*dots);x<to*dots;x++) {
            double across=(x+.5)/dots,down=(y+.5)/dots;int column=(int)across,row=(int)down;
            if(column<from||column>=to||row<3||row>5&&row<22||row>=bottom||Math.abs(across-Math.rint(across))<.05||Math.abs(down-Math.rint(down))<.05)continue;
            int expected=source.getRGB(column-left,row-top),actual=image.getRGB(box.x()*pixels+x,box.y()*pixels+y);if(expected>>>24<255)continue;checked++;
            for(int shift=0;shift<24;shift+=8)if(Math.abs((expected>>shift&255)*(tint>>shift&255)/255-(actual>>shift&255))>3)return List.of("shows "+Integer.toHexString(actual)+" at dot "+column+", "+row+" of its right edge instead of the "+(colored?"army":"relation")+" color");
        }
        return checked<8?List.of("shows only "+checked+" pixels of its right edge"):List.of();
    }
    private static int relation(Counter counter){return counter.allegiance()==Allegiance.OURS?0x52B563:0xE84D4D;}
    private static List<String> concealed(ClientGameTestContext context,BufferedImage image,CommanderHudBox box,int pixels) {
        var cover=texture(context,"hoi:textures/gui/unit_hud/army_overlay.png");var mark=texture(context,"hoi:textures/gui/unit_hud/no_intel.png");double dots=.5*box.scale()*pixels;int tint=relation(box.counter()),marked=0,bars=0;
        for(int y=(int)(3*dots);y<23*dots;y++)for(int x=(int)(3*dots);x<33*dots;x++) {
            double across=(x+.5)/dots-3,down=(y+.5)/dots-3;int column=(int)Math.floor(across),row=(int)Math.floor(down);
            if(column<0||column>=30||row<0||row>=20||row>=12&&column<12||Math.abs(across-Math.rint(across))<.05||Math.abs(down-Math.rint(down))<.05)continue;
            int under=cover.getRGB(column,row),over=row<12?mark.getRGB(column,row):0,alpha=over>>>24,actual=image.getRGB(box.x()*pixels+x,box.y()*pixels+y);if(under>>>24<255)continue;
            for(int shift=0;shift<24;shift+=8)if(Math.abs(((under>>shift&255)*(255-alpha)+(over>>shift&255)*(tint>>shift&255)/255*alpha)/255-(actual>>shift&255))>4)
                return List.of("shows "+Integer.toHexString(actual)+" at dot "+(column+3)+", "+(row+3)+" instead of "+(row<12?"the question mark picture":"an empty bar"));
            if(alpha==255)marked++;if(row>=12)bars++;
        }
        return marked<3*dots*dots||bars<48*dots*dots?List.of("shows only "+marked+" pixels of the question mark and "+bars+" pixels without bars"):List.of();
    }
    private static List<String> picture(BufferedImage image,BufferedImage source,CommanderHudBox box,int pixels,Shown shown,Counter counter) {
        double dots=.5*box.scale()*pixels;int size=Math.max(1,(int)Math.round(dots)),reach=(int)Math.ceil(6*dots);
        double x=box.x()*pixels+shown.x()*dots+shown.width()*(dots-size)/2,y=box.y()*pixels+shown.y()*dots+shown.height()*(dots-size)/2;
        double best=Double.MAX_VALUE;int[] at=null;
        for(int top=(int)y-reach;top<=y+reach;top++)for(int left=(int)x-reach;left<=x+reach;left++)if(same(image,source,left,top,size,shown.tint())) {
            double distance=Math.abs(left-x)+Math.abs(top-y);if(distance<best){best=distance;at=new int[]{left,top};}
        }
        if(at==null)return List.of("is not drawn with whole "+size+" pixel dots");
        if(counter.count()>99&&shown.x()>0)for(int left=at[0];left>x;left--)if(!clear(image,box,pixels,dots,left-1)){x=left;break;}
        if(Math.abs(at[0]-x)>1||Math.abs(at[1]-y)>1)return List.of("is "+(at[0]-x)+", "+(at[1]-y)+" pixels away from its place");
        return List.of();
    }
    private static boolean clear(BufferedImage image,CommanderHudBox box,int pixels,double dots,int x) {
        for(int y=CommanderUnitHudNumbersTest.edge(6,dots);y<CommanderUnitHudNumbersTest.edge(20,dots);y++)if(CommanderUnitHudNumbersTest.white(image.getRGB(x,box.y()*pixels+y)))return false;
        return true;
    }
    private static boolean same(BufferedImage image,BufferedImage source,int left,int top,int size,int tint) {
        if(left<0||top<0||left+source.getWidth()*size>image.getWidth()||top+source.getHeight()*size>image.getHeight())return false;
        for(int y=0;y<source.getHeight()*size;y++)for(int x=0;x<source.getWidth()*size;x++) {
            int expected=source.getRGB(x/size,y/size);if(expected>>>24<255)continue;
            int actual=image.getRGB(left+x,top+y);
            for(int shift=0;shift<24;shift+=8)if(Math.abs((expected>>shift&255)*(tint>>shift&255)/255-(actual>>shift&255))>3)return false;
        }
        return true;
    }
    private static List<String> pointing(ClientGameTestContext context,List<Case> cases,List<CommanderHudBox> boxes,int pixels,String name) {
        var failures=new ArrayList<String>();
        for(String stack:List.of("partial","moving","attrition","mixed","training","fleet","wing-idle","none","hidden-1")) {
            var test=cases.stream().filter(row->row.counter().stack().equals(stack)).findFirst().orElseThrow();var box=boxes.stream().filter(row->row.counter().stack().equals(stack)).findFirst().orElseThrow();
            var spots=new LinkedHashMap<Part,int[]>();spots.put(Part.LIST,new int[]{(box.x()+box.width()/2)*pixels,(box.y()+box.height()/2)*pixels});
            for(int i=0;i<test.shown().size();i++){var drawn=box.pictures().get(i);spots.put(test.shown().get(i).part(),new int[]{box.x()*pixels+drawn.x()+(drawn.x()<0?1:drawn.width()/2),box.y()*pixels+drawn.y()+drawn.height()/2});}
            for(var spot:spots.entrySet()) {
                context.getInput().setCursorPos(spot.getValue()[0],spot.getValue()[1]);context.runOnClient(client->REQUESTS.clear());context.waitTicks(4);
                var asked=context.computeOnClient(client->REQUESTS.stream().map(request->String.join(",",request.keys())+" "+request.part()).distinct().toList());
                if(!asked.equals(List.of(box.counter().key()+" "+spot.getKey())))failures.add(stack+" "+spot.getKey()+" asked "+asked);
                context.takeScreenshot("hoi-unit-hud-tooltip-"+stack+"-"+spot.getKey().name().toLowerCase(Locale.ROOT)+"-"+name);
                context.runOnClient(client->{
                    double x=spot.getValue()[0]/(double)pixels,y=spot.getValue()[1]/(double)pixels;
                    if(!CommanderUnitHud.selectAt(x,y)||!CommanderUnitHud.selected().equals(box.counter().key()))failures.add(stack+" "+spot.getKey()+" is not selected by a click");
                    CommanderUnitHud.selectAt(0,0);
                });
                if(spot.getKey()==Part.LIST&&List.of("partial","fleet").contains(stack))delayed(context,box,stack+"-"+name).forEach(failures::add);
            }
        }
        context.getInput().setCursorPos(1,1);context.waitTicks(12);context.runOnClient(client->REQUESTS.clear());context.waitTicks(12);
        context.runOnClient(client->{if(!REQUESTS.isEmpty())failures.add("asks without a counter below the pointer: "+REQUESTS);});
        return failures;
    }
    private static List<String> delayed(ClientGameTestContext context,CommanderHudBox box,String name) {
        long from=Util.getMillis();var text=new String[1];
        context.waitFor(client->{text[0]=CommanderUnitHover.point(box.line().hover(),Part.LIST,false);return text[0].contains("평균")||Util.getMillis()-from>4*TooltipDelay.DELAY;});context.takeScreenshot("hoi-unit-hud-tooltip-delayed-"+name);
        return text[0].contains("개\n\n평균 조직력")||text[0].contains("척)\n\n평균 조직력")?List.of():List.of("the averages must follow one blank line after a second: "+text[0]);
    }
    private static List<String> answers(Minecraft client) {
        var failures=new ArrayList<String>();var sent=new ArrayList<Request>();var observer=CommanderUnitHover.queryObserver;
        CommanderUnitHover.queryObserver=sent::add;CommanderUnitHover.reset();
        CommanderUnitHover.point(List.of("a|infantry"),Part.LIST,false);for(int i=0;i<7;i++)CommanderUnitHover.tick();
        if(sent.size()!=3)failures.add("asks "+sent.size()+" times in seven ticks");
        CommanderUnitHover.accept(new Tooltip(sent.getFirst().sequence(),"늦은 답",""));
        if(!CommanderUnitHover.point(List.of("a|infantry"),Part.LIST,false).equals("늦은 답"))failures.add("an answer slower than the next question is dropped");
        if(!CommanderUnitHover.point(List.of("a|infantry"),Part.ACTION,false).isEmpty())failures.add("another picture shows the previous answer");
        CommanderUnitHover.accept(new Tooltip(sent.getLast().sequence(),"다른 그림",""));
        if(!CommanderUnitHover.point(List.of("a|infantry"),Part.ACTION,false).isEmpty())failures.add("another picture takes the previous answer");
        CommanderUnitHover.tick();CommanderUnitHover.accept(new Tooltip(sent.getLast().sequence(),"바로","늦게"));
        if(sent.getLast().part()!=Part.ACTION||!CommanderUnitHover.point(List.of("a|infantry"),Part.ACTION,false).equals("바로"))failures.add("the delayed part is not delayed");
        for(int i=0;i<11;i++)CommanderUnitHover.tick();int count=sent.size();for(int i=0;i<11;i++)CommanderUnitHover.tick();
        if(sent.size()!=count)failures.add("asks after the pointer left");
        CommanderUnitHover.reset();CommanderUnitHover.queryObserver=observer;
        String wing=Tooltips.styled(Component.literal("£wing_types_map|1§a75§r/100"),false).getString();
        if(!wing.endsWith("75/100")||wing.contains("|")||wing.chars().filter(symbol->symbol>=0xe000&&symbol<=0xf8ff).count()!=1)failures.add("a picture takes the coloured number behind it: "+wing);
        return failures;
    }
    static BufferedImage texture(ClientGameTestContext context,String id) {
        return context.computeOnClient(client->{try(var in=client.getResourceManager().getResourceOrThrow(Identifier.parse(id)).open()){return ImageIO.read(in);}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}});
    }
}
