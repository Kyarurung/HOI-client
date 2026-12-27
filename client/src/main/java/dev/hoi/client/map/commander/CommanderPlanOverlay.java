package dev.hoi.client.map.commander;

import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.scene.SceneArrowColor;
import dev.hoi.client.map.scene.SceneArrowMesh;
import dev.hoi.client.map.scene.SceneArrowMesh.*;
import dev.hoi.client.map.scene.SceneArrowRank;
import dev.hoi.client.map.scene.SceneMesh.SceneTile;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.map.MapAtlasVisibility;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CommanderPlanOverlay {
    public record Mesh(SceneTile tile,Identifier texture,int color,int order) {}
    record Tone(int rgb,double emphasis,boolean blink) {}
    record State(String tool,String hovered,Set<String> dependents,String edited,String drawn,String card,Set<String> owners) {}
    record Style(String texture,boolean paired,Look look,double speed) {
        boolean arrow(){return look.head()>0;}
    }
    private record Track(PlanPresentation plan,PlanLine line,boolean allied,Style style,Path path,double scale,AABB[] areas,Map<Integer,Optional<SceneTile>> pieces,List<Path> text) {
        static Track of(PlanPresentation plan,PlanLine line,boolean allied){return of(plan,line,allied,Path.of(line.points().stream().mapToDouble(PlanSpot::x).toArray(),null,line.points().stream().mapToDouble(PlanSpot::z).toArray()));}
        static Track of(PlanPresentation plan,PlanLine line,boolean allied,Path path){
            var style=STYLES.get(line.style());double scale=style.look().scale(line.samples());return new Track(plan,line,allied,style,path,scale,SceneArrowMesh.areas(path,style.look(),scale),new HashMap<>(),new ArrayList<>());
        }
        List<Track> without(Path drawn){
            double[] middle=drawn.at(drawn.length()/2),ends=Stream.of(0.,drawn.length()).map(drawn::at).mapToDouble(at->path.nearest(at[0],at[2])[1]).sorted().toArray();double[] nearest=path.nearest(middle[0],middle[2]);if(nearest[0]>.01)return List.of(this);
            boolean inside=nearest[1]>ends[0]&&nearest[1]<ends[1];return Stream.of(new double[]{inside?0:ends[0],inside?ends[0]:ends[1]},new double[]{ends[1],inside?path.length():ends[1]}).filter(part->part[1]-part[0]>.01).map(part->of(plan,line,allied,path.part(part[0],part[1]))).toList();
        }
        Optional<SceneTile> piece(int index){return pieces.computeIfAbsent(index,at->Optional.ofNullable(SceneArrowMesh.piece(path,style.look(),scale,at)));}
    }
    static final Map<PlanStyle,Style> STYLES=new EnumMap<>(Map.ofEntries(
        Map.entry(PlanStyle.ROOT,new Style("root",false,new Look(1,1,1,0,3,.2,40,0,1,0,0),0)),
        Map.entry(PlanStyle.MAGNET,new Style("root",false,new Look(.3,.3,1,0,1,1,1),0)),
        Map.entry(PlanStyle.VIRTUAL,new Style("virtual_line",false,new Look(.5,.5,1,0,1,1,1,0,1,1,1),0)),
        Map.entry(PlanStyle.FRONT,new Style("defence_line",true,new Look(1,1,1,0,3.2,.2,40,.25,3,0,1),0)),
        Map.entry(PlanStyle.GROUP_FRONT,new Style("ag_defence_line",true,new Look(.5,.5,1,0,3.2,.2,0),0)),
        Map.entry(PlanStyle.GROUP_FRONT_WHOLE,new Style("ag_defence_line_no_child",true,new Look(.5,.5,1,0,3.2,.2,0,.25,3,0,1),0)),
        Map.entry(PlanStyle.GROUP_SECTION,new Style("ag_child_defence_line",true,new Look(1,1,1,0,3.2,.2,40,.375,2,0,1),0)),
        Map.entry(PlanStyle.OFFENCE,new Style("offence_line",true,new Look(1.1,1.1,1,0,2,.2,30,0,1,1,0),0)),
        Map.entry(PlanStyle.GROUP_OFFENCE,new Style("ag_offence_line",true,new Look(1.1,1,1,0,2,.2,30,0,1,1,0),0)),
        Map.entry(PlanStyle.BLITZ,new Style("offence_line",true,new Look(1.1,1.1,1,0,2,.2,30,0,1,1,0),0)),
        Map.entry(PlanStyle.FALLBACK,new Style("fallback",true,new Look(1.5,1.5,1,0,3,1,40,0,1,1,1),0)),
        Map.entry(PlanStyle.MOVE,new Style("invasion",true,new Look(20.5,6,.4,19.5,0,.1,40),.1)),
        Map.entry(PlanStyle.GROUP_MOVE,new Style("ag_move_thick",true,new Look(12.5,3.2,1,10,0,.5,50),.17)),
        Map.entry(PlanStyle.BLITZ_MOVE,new Style("blitz",true,new Look(18.5,13.2,1,30,0,.2,50),.17))));
    private static final Set<String> PICKS=Set.of("","LAND/DELETE_PLAN","LAND/EXECUTE_PLAN","LAND/ASSIGN_UNITS","LAND/EDIT_PLAN");
    private static final int GREEN=0x00ff00;
    private static final Tone ALLIED=new Tone(0x4c66ff,1,false);
    private static final double LABEL_RADIUS=2.5,LABEL_SPREAD=5,ARROW_LABEL_OFFSET=5/4.;
    private static List<PlanPresentation> built=List.of(),drafted=List.of(),friendly=List.of();
    private static List<Track> saved=List.of(),drafts=List.of(),allies=List.of(),shown=List.of();
    private static Map<Track,List<Track>> uncovered=Map.of();
    private static List<Glyph> labels=List.of();
    private static String hovered="",edited="",card="";
    private CommanderPlanOverlay() {}
    public static void clear(){built=List.of();drafted=List.of();friendly=List.of();saved=List.of();drafts=List.of();allies=List.of();shown=List.of();uncovered=Map.of();labels=List.of();hovered="";edited="";card="";}
    public static void invalidate(){for(var track:Stream.of(saved,drafts,allies,uncovered.values().stream().flatMap(List::stream).toList()).flatMap(List::stream).toList()){track.pieces().clear();track.text().clear();}}
    public static String hovered(){return hovered;}
    public static void edit(String id){edited=id;}
    private static List<Track> tracks(List<PlanPresentation> plans,boolean allied){return plans.stream().flatMap(plan->plan.lines().stream().map(line->Track.of(plan,line,allied))).toList();}
    public static List<Mesh> extract(List<PlanPresentation> plans,List<PlanPresentation> friends,Vec3 position,Predicate<AABB> visible){
        var client=Minecraft.getInstance();if(client.level==null||client.gui.hud.isHidden()||AgencyHud.active()){shown=List.of();labels=List.of();return List.of();}
        if(plans!=built||CommanderPlanDraft.plans()!=drafted){
            if(plans!=built){built=plans;saved=tracks(plans,false);}
            if(CommanderPlanDraft.plans()!=drafted){drafted=CommanderPlanDraft.plans();drafts=tracks(drafted,false);}
            uncovered=uncovered();
        }
        if(friends!=friendly){
            friendly=friends;var known=new IdentityHashMap<PlanPresentation,List<Track>>();for(var track:allies)known.computeIfAbsent(track.plan(),plan->new ArrayList<>()).add(track);
            allies=friends.stream().flatMap(plan->known.computeIfAbsent(plan,next->tracks(List.of(next),true)).stream()).toList();
        }
        if(saved.isEmpty()&&drafts.isEmpty()&&allies.isEmpty()){shown=List.of();labels=List.of();return List.of();}
        double seconds=Util.getMillis()/1000.,range=MapAtlasVisibility.BOUNDARY_RANGE*MapAtlasVisibility.BOUNDARY_RANGE;
        var state=state();var near=new ArrayList<Track>();var result=new ArrayList<Mesh>();var view=SceneArrowMesh.View.current();int place=0;
        for(var track:Stream.of(saved,drafts,allies).flatMap(List::stream).toList()){
            place+=2;var tiles=new ArrayList<SceneTile>();var parts=uncovered.get(track);boolean close=parts!=null;
            for(var part:parts==null?List.of(track):parts)for(int i=0;i<part.areas().length;i++)if(part.areas()[i].distanceToSqr(position)<=range){close=true;if(visible.test(part.areas()[i]))part.piece(i).ifPresent(tiles::add);}
            if(close)near.add(track);if(tiles.isEmpty())continue;
            var style=track.style();boolean draft=!track.allied()&&drafted.contains(track.plan());int own=CommanderPanels.planColor(track.plan().owner()),order=order(track.line().style(),track.allied()?0:draft?2:track.plan().id().equals(state.hovered())?3:1,place);var tone=track.allied()?ALLIED:draft?new Tone(own,1,false):tone(track.plan(),track.line().style(),own,state);
            int color=style.arrow()?SceneArrowColor.arrow(tone.rgb(),tone.emphasis()):SceneArrowColor.line(tone.rgb(),tone.emphasis()),phase=track.plan().active()&&style.speed()>0?SceneArrowMesh.phase(seconds,style.speed(),SceneArrowMesh.stripeSize(view,track.path(),style.look(),track.scale())*client.getWindow().getGuiScale()):-1;
            if(tone.blink()){add(result,track,tiles,Part.OUTLINE,-1,color,order);add(result,track,tiles,Part.INNER,phase,SceneArrowColor.faded(color,SceneArrowColor.blink(seconds)),order+1);}
            else add(result,track,tiles,Part.WHOLE,phase,color,order);
        }
        shown=List.copyOf(near);label(view);return List.copyOf(result);
    }
    static int order(PlanStyle style,int tier,int position){return SceneArrowRank.valueOf(style.name()).order(tier<<18|position);}
    private static Map<Track,List<Track>> uncovered(){
        var result=new IdentityHashMap<Track,List<Track>>();
        for(var draft:drafts)for(var track:saved)if(track.plan().owner().isEmpty()&&track.plan().id().equals(draft.plan().id()))result.put(track,result.getOrDefault(track,List.of(track)).stream().flatMap(part->part.without(draft.path()).stream()).toList());
        return result;
    }
    private static void add(List<Mesh> result,Track track,List<SceneTile> tiles,Part part,int phase,int color,int order){
        var style=track.style();var texture=SceneArrowMesh.texture(style.texture(),style.paired()&&track.plan().divisions()==0?1:0,part,style.arrow(),phase);
        if(texture!=null)for(var tile:tiles)result.add(new Mesh(tile,texture,color,order));
    }
    private static void label(SceneArrowMesh.View view){
        var glyphs=new ArrayList<Glyph>();
        for(boolean arrow:new boolean[]{true,false})for(var track:shown)if(track.style().arrow()==arrow&&!track.line().label().isEmpty()){
            String label=track.line().label(),brief=track.line().brief();var path=track.path();var routes=track.text();boolean centres=track.line().style()==PlanStyle.FALLBACK;
            if(routes.isEmpty()){
                if(arrow||centres)routes.addAll(SceneArrowMesh.text(path,arrow?0:LABEL_RADIUS,SceneArrowMesh::surface));
                if(!arrow)routes.addAll(SceneArrowMesh.straight(path,centres?3:Integer.MAX_VALUE,SceneArrowMesh::surface));
            }
            if(arrow||!centres){glyphs.addAll(SceneArrowMesh.label(view,routes,arrow,arrow?ARROW_LABEL_OFFSET:0,0,List.of(label,brief),glyphs));continue;}
            var slant=routes.subList(0,1);var straight=routes.subList(1,routes.size());var placed=SceneArrowMesh.label(view,straight,false,0,0,List.of(label),glyphs);
            if(placed.isEmpty())placed=SceneArrowMesh.label(view,slant,false,0,LABEL_SPREAD,List.of(label),glyphs);
            if(placed.isEmpty())placed=SceneArrowMesh.label(view,straight,false,0,0,List.of(brief),glyphs);
            if(placed.isEmpty())placed=SceneArrowMesh.label(view,slant,false,0,0,List.of(label,brief),glyphs);
            glyphs.addAll(placed);
        }
        labels=List.copyOf(glyphs);
    }
    static List<Glyph> glyphs(){return labels;}
    static void labels(GuiGraphicsExtractor g){SceneArrowMesh.draw(g,labels);}
    static void pointer(double x,double y,int width,int height,boolean open,String hoveredCard){
        card=hoveredCard;hovered="";String tool=CommanderOrders.pending();boolean front=tool.equals("LAND/FRONT");
        if(!open||shown.isEmpty()||!front&&(CommanderPlanDraft.active()||!PICKS.contains(tool)))return;
        var ray=CommanderPlanDraft.ray(x,y,width,height);var ground=ray==null?null:CommanderPlanDraft.ground(ray);if(ground==null)return;
        double best=Double.MAX_VALUE;
        for(var track:shown)if(!track.allied()&&front==track.plan().owner().isEmpty()&&track.path().length()>0){
            double[] nearest=track.path().nearest(ground.x,ground.z);
            if(nearest[0]<best&&nearest[0]<=track.style().look().body(nearest[1]/track.path().length())/2*track.scale()*(front?6.6:2.6)){best=nearest[0];hovered=track.plan().id();}
        }
    }
    private static State state(){
        String tool=CommanderOrders.pending();
        return new State(tool,hovered,tool.equals("LAND/DELETE_PLAN")?dependents(built,hovered):Set.of(),CommanderPlanDraft.active()||tool.startsWith("LAND/EDIT_PLAN/")?edited:"",tool.equals("LAND/FRONT")?CommanderPlanDraft.front():"",card,CommanderPanels.planOwners());
    }
    public static double emphasis(String owner){return emphasis(owner,card,CommanderPanels.planOwners());}
    private static double emphasis(String owner,String card,Set<String> owners){return !card.isEmpty()?owner.equals(card)?2:0:owners.isEmpty()?1:owners.contains(owner)?2:.5;}
    static Set<String> dependents(List<PlanPresentation> plans,String id){
        if(id.isEmpty())return Set.of();var result=new HashSet<>(Set.of(id));
        for(boolean grown=true;grown;){grown=false;for(var plan:plans)if(result.contains(plan.parent()))grown|=result.add(plan.id());}
        return result;
    }
    static Tone tone(PlanPresentation plan,PlanStyle style,int own,State state){
        boolean pointed=plan.id().equals(state.hovered()),mine=state.owners().contains(plan.owner());
        if(plan.owner().isEmpty())return new Tone(!state.drawn().isEmpty()&&!plan.id().equals(state.drawn())?0xff0000:pointed?GREEN:0xffff00,1,false);
        double emphasis=emphasis(plan.owner(),state.card(),state.owners());
        if(state.tool().equals("LAND/DELETE_PLAN"))return new Tone(own,emphasis,state.dependents().contains(plan.id()));
        if(state.tool().equals("LAND/EXECUTE_PLAN"))return new Tone(own,emphasis,pointed&&mine);
        if(state.tool().equals("LAND/ASSIGN_UNITS")&&plan.marked())return new Tone(own,emphasis,true);
        if(!state.edited().isEmpty()&&plan.id().equals(state.edited()))return new Tone(GREEN,1,true);
        if(pointed)return new Tone(GREEN,1,false);
        return new Tone(own,emphasis,state.tool().equals("LAND/EDIT_PLAN")&&state.edited().isEmpty()&&mine&&style!=PlanStyle.FALLBACK&&!STYLES.get(style).arrow());
    }
}
