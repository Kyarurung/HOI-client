package dev.hoi.client.map.commander;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class CommanderAbilityCellsTest {
    private static final List<String> ABILITIES=List.of("force_attack","last_stand","staff_office_plan","extra_suplies","glider_planes","faster_naval_invasion_planning","siege_artillery","probing_attack",
            "makeshift_bridges","tactic_gas_bombardment","requisition_winter_gear","PRC_force_attack","super_force_attack","unlisted_ability");
    private static final Map<String,String> OTHER_PICTURES=Map.of("PRC_force_attack","ability_chi_force_attack","super_force_attack","onmap_unit_counter_active_ability","unlisted_ability","ability_icon_default");
    private static final int WIDTH=198,HEIGHT=46,VISIBLE=18,NEIGHBOUR=5;
    private record Cell(int x1,int x2,int y1,int y2) {
        boolean contains(int x,int y,int around){return x>=x1-around&&x<x2+around&&y>=y1-around&&y<y2+around;}
    }
    private static final List<Cell> CELLS=List.of(cell(0,28),cell(0,64),cell(98,1),cell(98,37));
    private CommanderAbilityCellsTest() {}
    public static void run(ClientGameTestContext game,MenuView menu) {
        View source;
        try{source=new Snapshot(Files.readString(Path.of(Objects.requireNonNull(System.getenv("HOI_COMMANDER_PREVIEW")),"kor-command-panel-army-assigned.json"))).view();}
        catch(IOException error){throw new UncheckedIOException(error);}
        var army=source.cards().stream().filter(c->c.role()==Mode.ASSIGN_ARMY&&c.panel()!=null&&!c.panel().commander().isEmpty()).findFirst().orElseThrow();
        var back=game.computeOnClient(client->background());
        var failures=new ArrayList<String>();
        int previous=game.computeOnClient(client->client.options.guiScale().get());
        try {
            for(int[] size:new int[][]{{2560,1440},{2560,1369},{1920,1080},{1280,720}}) {
                game.getInput().resizeWindow(size[0],size[1]);
                game.runOnClient(client->{client.options.guiScale().set(2);ClientCampaignHud.accept(HudPayloads.State.of(source.country(),menu.hud()));CommanderHud.reset();CommanderUnitHud.reset();});
                game.setScreen(MapCursor::new);game.getInput().setCursorPos(size[0]-4,80);
                for(var role:List.of(Mode.ASSIGN_ARMY,Mode.ARMY_GROUP)) {
                    var target=source.cards().stream().filter(c->c.role()==role&&c.panel()!=null).findFirst().orElse(army);
                    for(int first=0;first<ABILITIES.size();first+=CELLS.size()) {
                        var ids=ABILITIES.subList(first,Math.min(first+CELLS.size(),ABILITIES.size()));
                        String scene=(role==Mode.ARMY_GROUP?"marshal":"army")+"-"+(first/CELLS.size()+1)+"-"+size[0]+"x"+size[1];
                        game.runOnClient(client->{
                            CommanderHud.accept(new View(source.country(),client.level.dimension().identifier().toString(),source.branch(),source.cards().stream().map(c->c.id().equals(target.id())?card(c,ids,role):c).toList(),source.wings(),true));
                            CommanderPanels.select(target.id(),false);
                        });
                        game.waitTicks(2);
                        var photo=read(game.takeScreenshot("hoi-ability-cells-"+scene));
                        int[] at=game.computeOnClient(client->locate(photo,back,2*(CommanderPanels.actionbarTop(CommanderLayout.units(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight()),false)-21)));
                        failures.addAll(game.computeOnClient(client->check(photo,back,at,ids,scene)));
                        if(first>0)continue;
                        game.runOnClient(client->CommanderAvailability.queryObserver=query->{});game.waitTicks(2);
                        var unavailable=read(game.takeScreenshot("hoi-ability-cells-unavailable-"+scene));
                        game.runOnClient(client->checkGrey(photo,unavailable,back,at,ids,scene,failures));
                        game.runOnClient(client->CommanderAvailability.queryObserver=null);
                    }
                }
            }
        } finally {game.runOnClient(client->{CommanderAvailability.queryObserver=null;CommanderHud.reset();CommanderUnitHud.reset();client.options.guiScale().set(previous);});game.setScreen(()->null);}
        if(!failures.isEmpty())throw new AssertionError("Ability pictures must fill the middle of their cells:\n"+String.join("\n",failures));
    }
    private static Card card(Card card,List<String> ids,Mode role) {
        var gson=new com.google.gson.Gson();var json=gson.toJsonTree(card).getAsJsonObject();json.addProperty("role",role.name());
        var panel=json.getAsJsonObject("panel");panel.addProperty("commander","synthetic-ability-cells");panel.add("abilities",gson.toJsonTree(ids));
        panel.add("abilityDetails",gson.toJsonTree(ids.stream().map(id->new AbilityDetail(id,true,"",true)).toList()));return gson.fromJson(json,Card.class);
    }
    private static String picture(String ability){return OTHER_PICTURES.getOrDefault(ability,"ability_"+ability);}
    private static Cell cell(int left,int texel){return new Cell(left+dot(texel,99,100),left+dot(texel+34,99,100),dot(8,45,HEIGHT),dot(41,45,HEIGHT));}
    private static int dot(int texel,int texels,int dots){return (int)Math.ceil(texel*(double)dots/texels-.5);}
    private static BufferedImage art(String name) {
        try(var input=Minecraft.getInstance().getResourceManager().getResourceOrThrow(Identifier.parse("hoi:textures/gui/commander/commands/"+name+"/frame_0.png")).open()){return ImageIO.read(input);}
        catch(IOException error){throw new UncheckedIOException(error);}
    }
    private static BufferedImage read(Path path) {
        try{return ImageIO.read(path.toFile());}catch(IOException error){throw new UncheckedIOException(error);}
    }
    private static BufferedImage background() {
        var result=new BufferedImage(WIDTH,HEIGHT,BufferedImage.TYPE_INT_ARGB);
        for(int left:new int[]{0,98}) {
            var art=art(left==0?"ability_list_begin":"ability_list_end");
            for(int y=0;y<HEIGHT;y++)for(int x=0;x<100;x++) {
                int color=art.getRGB((2*x+1)*99/200,(2*y+1)*45/(2*HEIGHT));
                result.setRGB(left+x,y,color>>>24==255?color:over(color,result.getRGB(left+x,y))&0xFFFFFF);
            }
        }
        return result;
    }
    private static int over(int color,int below) {
        int alpha=color>>>24,result=0xFF;
        for(int shift=16;shift>=0;shift-=8)result=result<<8|((color>>shift&255)*alpha+(below>>shift&255)*(255-alpha)+127)/255;
        return result;
    }
    private static int difference(int a,int b) {
        int result=0;for(int shift=16;shift>=0;shift-=8)result=Math.max(result,Math.abs((a>>shift&255)-(b>>shift&255)));return result;
    }
    private static int[] locate(BufferedImage photo,BufferedImage back,int top) {
        long best=Long.MAX_VALUE;int[] at={0,top};int dots=0;
        for(int y=1;y<7;y++)for(int x=0;x<WIDTH;x++)if(back.getRGB(x,y)>>>24==255)dots++;
        for(int left=0;left+WIDTH<=photo.getWidth();left++) {
            long sum=0;
            for(int y=1;y<7&&sum<best;y++)for(int x=0;x<WIDTH;x++)if(back.getRGB(x,y)>>>24==255)sum+=difference(photo.getRGB(left+x,top+y),back.getRGB(x,y));
            if(sum<best){best=sum;at[0]=left;}
        }
        if(best>dots*2L)throw new AssertionError("The ability list background must stay above the command bar: "+at[0]+","+top+" differs by "+best+" over "+dots+" dots");
        return at;
    }
    private static List<String> check(BufferedImage photo,BufferedImage back,int[] at,List<String> ids,String scene) {
        var failures=new ArrayList<String>();var drawn=drawn(photo,back,at,ids,color->color);
        for(int n=0;n<ids.size();n++) {
            var cell=CELLS.get(n);int left=cell.x2(),right=cell.x1()-1,top=cell.y2(),bottom=cell.y1()-1;
            for(int y=cell.y1();y<cell.y2();y++)for(int x=cell.x1();x<cell.x2();x++) {
                int shown=photo.getRGB(at[0]+x,at[1]+y),empty=back.getRGB(x,y),gain=0;
                for(int shift=16;shift>=0;shift-=8)gain=Math.max(gain,(shown>>shift&255)-(empty>>shift&255));
                if(gain<=VISIBLE)continue;
                left=Math.min(left,x);right=Math.max(right,x);top=Math.min(top,y);bottom=Math.max(bottom,y);
            }
            String name=scene+" "+ids.get(n);
            int[] margins={left-cell.x1(),cell.x2()-1-right,top-cell.y1(),cell.y2()-1-bottom};
            if(right<left||Math.abs(margins[0]-margins[1])>1||Math.abs(margins[2]-margins[3])>1)failures.add(name+" is off centre: left "+margins[0]+" right "+margins[1]+" top "+margins[2]+" bottom "+margins[3]);
            if(!same(photo,drawn,at,cell))failures.add(name+" is stretched");
        }
        var pictures=ABILITIES.stream().map(CommanderAbilityCellsTest::picture).toList();
        for(int y=0;y<HEIGHT;y++)for(int x=0;x<WIDTH;x++) {
            double px=(at[0]+x+.5)/2,py=(at[1]+y+.5)/2;int inside=-1;boolean near=false;
            for(int n=0;n<ids.size();n++){if(CELLS.get(n).contains(x,y,0))inside=n;near|=CELLS.get(n).contains(x,y,1);}
            String icon=CommanderPanels.hits().stream().filter(hit->hit.contains(px,py)).map(CommanderPanels.Hit::icon).findFirst().orElse("");
            if(inside>=0?icon.equals(picture(ids.get(inside))):near||!pictures.contains(icon))continue;
            failures.add(scene+" pointer area differs from the cells at dot "+x+","+y+": "+(icon.isEmpty()?"nothing":icon));return failures;
        }
        return failures;
    }
    private static BufferedImage drawn(BufferedImage photo,BufferedImage back,int[] at,List<String> ids,java.util.function.IntUnaryOperator shade) {
        var result=new BufferedImage(WIDTH,HEIGHT,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<HEIGHT;y++)for(int x=0;x<WIDTH;x++)result.setRGB(x,y,back.getRGB(x,y));
        for(int n=0;n<ids.size();n++) {
            var art=art(picture(ids.get(n)));int[] corner=corner(photo,back,at,CELLS.get(n),art);if(corner==null)continue;
            for(int v=0;v<art.getHeight();v++)for(int u=0;u<art.getWidth();u++) {
                int x=corner[0]+u,y=corner[1]+v;if(x>=0&&y>=0&&x<WIDTH&&y<HEIGHT)result.setRGB(x,y,over(shade.applyAsInt(art.getRGB(u,v)),result.getRGB(x,y)));
            }
        }
        return result;
    }
    private static int[] corner(BufferedImage photo,BufferedImage back,int[] at,Cell cell,BufferedImage art) {
        for(int dy=-12;dy<=12;dy++)for(int dx=-12;dx<=12;dx++)if(matches(photo,back,at,cell,art,cell.x1()+dx,cell.y1()+dy))return new int[]{cell.x1()+dx,cell.y1()+dy};
        return null;
    }
    private static boolean matches(BufferedImage photo,BufferedImage back,int[] at,Cell cell,BufferedImage art,int left,int top) {
        for(int y=cell.y1();y<cell.y2();y++)for(int x=cell.x1()+NEIGHBOUR;x<cell.x2()-NEIGHBOUR;x++) {
            int u=x-left,v=y-top,empty=back.getRGB(x,y);
            if(difference(photo.getRGB(at[0]+x,at[1]+y),u<0||v<0||u>=art.getWidth()||v>=art.getHeight()?empty:over(art.getRGB(u,v),empty))>4)return false;
        }
        return true;
    }
    private static boolean same(BufferedImage photo,BufferedImage drawn,int[] at,Cell cell) {
        for(int y=cell.y1();y<cell.y2();y++)for(int x=cell.x1();x<cell.x2();x++)if(difference(photo.getRGB(at[0]+x,at[1]+y),drawn.getRGB(x,y))>4)return false;
        return true;
    }
    private static void checkGrey(BufferedImage normal,BufferedImage unavailable,BufferedImage back,int[] at,List<String> ids,String scene,List<String> failures) {
        var drawn=drawn(normal,back,at,ids,CommanderAbilityCellsTest::grey);
        for(int y=0;y<HEIGHT;y++)for(int x=0;x<WIDTH;x++) {
            if(back.getRGB(x,y)>>>24!=255||difference(unavailable.getRGB(at[0]+x,at[1]+y),drawn.getRGB(x,y))<=4)continue;
            failures.add(scene+" an unavailable ability must be its own picture in grey at dot "+x+","+y);return;
        }
    }
    private static int grey(int color) {
        int grey=Math.round((color>>16&255)*.212671f+(color>>8&255)*.715160f+(color&255)*.072169f);
        return color&0xFF000000|grey<<16|grey<<8|grey;
    }
}
