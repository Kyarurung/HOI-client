package dev.hoi.client.map.commander;

import dev.hoi.client.map.commander.CommanderCounterGroups.*;
import dev.hoi.protocol.commander.CommanderBattlePayloads.Kind;
import dev.hoi.protocol.commander.CommanderBattlePayloads.Marker;
import dev.hoi.protocol.commander.CommanderBattlePayloads.Tone;
import dev.hoi.protocol.unit.UnitHud;
import dev.hoi.protocol.unit.UnitHud.*;
import dev.hoi.protocol.unit.UnitHudHover;
import java.util.*;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CommanderCounterGroupsTest {
    private static final String ARMY="hoi:atlas_army_test";
    private static Unit unit(String id,int formation) {return unit(id,formation,.5f,0,Counter.NO_ACTION);}
    private static Unit unit(String id,int formation,float organization,int entrenchment,int action) {
        return new Unit(id,formation,formation==0?Counter.NO_COLOR:formation*0x111111,organization,1,false,entrenchment,action,false);
    }
    private static Counter own(String stack,String type,double x,Unit... units) {
        return new Counter(stack,"KOR",type,units.length,x,70,0,.5,1,0,Status.IDLE).withAllegiance(Allegiance.OURS).withColor(units[0].color()).withUnits(List.of(units));
    }
    private static Counter fleet(String id,int formation,int ships,int capitals,double organization) {
        return new Counter(id,"KOR","navy_destroyer",ships,0,70,0,organization,1,capitals,Status.IDLE).withAllegiance(Allegiance.OURS).withColor(0x35C4C4)
                .withUnits(List.of(new Unit(id,formation,0x35C4C4,(float)organization,1,false,0,Counter.NO_ACTION,false)));
    }
    private static Counter other(String stack,String country,String type,int count,double x) {
        return new Counter(stack,country,type,count,x,70,0,.5,1,0,Status.IDLE).withAllegiance(Allegiance.ENEMY);
    }
    @SafeVarargs private static Snapshot snapshot(List<Counter> rows,List<List<Integer>>... stages) {
        return new Snapshot(ARMY,rows,66,Arrays.stream(stages).map(places->places.stream().map(place->
                new Place(place.stream().mapToDouble(row->rows.get(row).x()).average().orElseThrow(),70,0,place)).toList()).toList());
    }
    private static Snapshot together(Counter... rows) {
        var all=List.of(IntStream.range(0,rows.length).boxed().toList());return snapshot(List.of(rows),all,all,all);
    }
    private static List<Spot> spots(Snapshot snapshot,double height,Set<String> chosen) {return CommanderCounterGroups.of(snapshot,Zoom.of(height,ARMY,chosen.size()),chosen,"");}
    private static List<Line> lines(Snapshot snapshot,double height,Set<String> chosen) {
        return spots(snapshot,height,chosen).stream().flatMap(spot->spot.columns().stream()).flatMap(List::stream).toList();
    }
    private static List<String> show(Snapshot snapshot,double height,Set<String> chosen) {
        return lines(snapshot,height,chosen).stream().map(line->line.counter().country()+" "+line.counter().type()+" "+line.counter().count()+(line.selected()?" selected ":" ")+String.join(",",line.keys())).toList();
    }
    private static List<String> drawn(List<Spot> spots,ToDoubleFunction<Spot> depth,String hovered) {
        return CommanderCounterGroups.order(spots.stream().map(spot->new Seen(spot,CommanderCounterGroups.priority(spot,hovered),depth.applyAsDouble(spot),0,0)).toList()).stream().map(CommanderCounterGroupsTest::name).toList();
    }
    private static String name(Seen seen) {
        return seen.icon() instanceof Spot spot?spot.rows().getFirst().stack():String.join("+",((MapIcon)seen.icon()).markers().stream().map(Marker::id).toList());
    }
    private record Area(String name,int from,int to) implements MapHit {public boolean contains(double x,double y){return x>=from&&x<to;}}
    private static String under(List<String> drawn,int mouse,Area... areas) {
        return CommanderCounterGroups.top(drawn.stream().map(name->(MapHit)Arrays.stream(areas).filter(area->area.name().equals(name)).findFirst().orElseThrow()).toList(),mouse,0) instanceof Area area?area.name():"";
    }
    private static final String AIR="hoi:atlas_air_test";
    private static final List<Counter> WING=List.of(new Counter("wing","KOR","air_fighter",40,30,70,0,1,.6,0,Status.OPERATING).withAllegiance(Allegiance.OURS));
    private static Counter ships(String country,String type) {return new Counter("ships",country,type,4,30,70,0,.5,1,0,Status.OPERATING).withAllegiance(Allegiance.OURS);}
    private static Marker marker(Kind kind,String id,double x) {return new Marker(id,kind,x,70,0,0,0,"",Tone.BALANCED,false,0,"");}
    private static List<String> map(String dimension,List<Counter> rows,List<Marker> markers,String hovered) {
        var seen=new ArrayList<Seen>();
        for(var spot:spots(new Snapshot(dimension,rows),50,Set.of()))seen.add(new Seen(spot,CommanderCounterGroups.priority(spot,hovered),spot.x(),0,0));
        for(var icon:CommanderCounterGroups.icons(markers))seen.add(new Seen(icon,CommanderCounterGroups.priority(icon,dimension,hovered),icon.markers().getFirst().x(),0,0));
        return CommanderCounterGroups.order(seen).stream().map(CommanderCounterGroupsTest::name).toList();
    }
    @Test void zoomChangesAtTheOriginalHeights() {
        double[] heights={0,89.9,90,179.9,180,200,200.1,349.9,350,3000};int[] stages={0,0,1,1,2,2,2,2,3,3};
        for(int i=0;i<heights.length;i++)assertEquals(new Zoom(stages[i],heights[i]>200,false),Zoom.of(heights[i],ARMY,0),"height "+heights[i]);
        for(String map:List.of("hoi:atlas_navy_test","hoi:atlas_air_test"))assertEquals(new Zoom(0,true,false),Zoom.of(10,map,0));
        assertTrue(Zoom.of(119.9,ARMY,12).split());for(var together:List.of(Zoom.of(119.9,ARMY,13),Zoom.of(119.9,ARMY,0),Zoom.of(120,ARMY,12)))assertFalse(together.split());
        assertEquals(40,CommanderCounterGroups.height(10,45,61/1440.0),1e-9);
        double[] limits={90,180,200,350},blocks={7,14,15.55,27.2};
        for(int i=0;i<limits.length;i++)assertEquals(blocks[i],limits[i]/CommanderCounterGroups.height(1,70,58/720.0),.05);
    }
    @Test void ownDivisionsShareALineOnlyInOneArmyWithOneTypeAndWhileTheyAllStandOrAllAct() {
        var rows=together(own("a","infantry",0,unit("a1",1),unit("a2",1),unit("a3",2),unit("a4",1,.5f,0,4),unit("a5",0),unit("a6",1,.5f,0,5)),own("a","tank",0,unit("t1",1)),own("b","infantry",0,unit("b1",1),unit("b2",2)));
        var expected=List.of("KOR infantry 3 unit/a1,unit/a2,unit/b1","KOR infantry 2 unit/a3,unit/b2","KOR infantry 2 unit/a4,unit/a6","KOR infantry 1 unit/a5","KOR tank 1 unit/t1");
        for(double height:new double[]{90,190})assertEquals(expected,show(rows,height,Set.of()));
        var lines=lines(rows,90,Set.of());assertEquals(List.of(0x111111,0x222222,0x111111,Counter.NO_COLOR,0x111111),lines.stream().map(line->line.counter().color()).toList());
        assertEquals(List.of(1,1,0,1,1),lines.stream().map(line->line.counter().action()).toList());
        assertEquals(List.of("unit/a1","unit/a2","unit/b1"),lines.getFirst().hover());assertEquals(List.of("a|tank"),lines.getLast().hover());
        assertEquals(List.of("KOR infantry 9 unit/a1,unit/a2,unit/a3,unit/a4,unit/a5,unit/a6,unit/t1,unit/b1,unit/b2"),show(rows,201,Set.of()));
        assertEquals(List.of("a|infantry","a|tank","b|infantry"),lines(rows,201,Set.of()).getFirst().hover());
    }
    @Test void joinedLinesAddCountsAndAverageTheirDivisions() {
        var rows=together(own("a","infantry",0,unit("a1",1,.2f,2,Counter.NO_ACTION),unit("a2",1,.8f,2,Counter.NO_ACTION)),own("b","infantry",0,unit("b1",1,.5f,2,Counter.NO_ACTION)));
        var joined=lines(rows,90,Set.of()).getFirst().counter();assertEquals(3,joined.count());assertEquals(.5,joined.organization(),1e-6);assertEquals(1,joined.strength(),1e-6);assertEquals(2,joined.entrenchment());assertEquals(Status.IDLE,joined.status());
        assertEquals(1,lines(together(own("a","infantry",0,unit("a1",1,.2f,2,Counter.NO_ACTION)),own("b","infantry",0,unit("b1",1,.5f,1,Counter.NO_ACTION),unit("b2",1))),90,Set.of()).getFirst().counter().entrenchment());
        var hurt=new Unit("b1",1,0x111111,.5f,.4f,true,0,Counter.NO_ACTION,true);var training=lines(together(own("a","infantry",0,unit("a1",1,.2f,2,Counter.NO_ACTION)),own("b","infantry",0,hurt)),90,Set.of()).getFirst().counter();
        assertEquals(Status.TRAINING,training.status());assertTrue(training.attrition());assertEquals(0,training.entrenchment());assertEquals(.7,training.strength(),1e-6);
        assertSame(rows.counters().getLast(),lines(snapshot(rows.counters(),List.of(List.of(0),List.of(1)),List.of(List.of(0,1)),List.of(List.of(0,1))),90,Set.of()).getLast().counter());
    }
    @Test void taskForcesShareALineOnlyInOneFleetAndReservesStayTogether() {
        var rows=together(fleet("f1",1,10,2,.4),fleet("f2",1,30,1,.8),fleet("f3",2,5,0,1),fleet("r1",0,3,0,1),fleet("r2",0,4,1,1));
        assertEquals(List.of("KOR navy_destroyer 40 f1|navy_destroyer,f2|navy_destroyer","KOR navy_destroyer 5 f3|navy_destroyer","KOR navy_destroyer 7 r1|navy_destroyer,r2|navy_destroyer"),show(rows,90,Set.of()));
        var joined=lines(rows,90,Set.of()).getFirst().counter();assertEquals(3,joined.capitals());assertEquals(.6,joined.organization(),1e-6);
        assertEquals(List.of(true,false),lines(rows,130,Set.of("navy/f1")).stream().limit(2).map(Line::selected).toList());
        assertEquals(List.of("KOR navy_destroyer 52 f1|navy_destroyer,f2|navy_destroyer,f3|navy_destroyer,r1|navy_destroyer,r2|navy_destroyer"),show(rows,201,Set.of()));
    }
    @Test void otherCountriesKeepTheirOwnColumnAndNeverShowWhatIsUnknown() {
        var rows=together(own("a","infantry",0,unit("a1",1)),other("p","PRK","infantry",3,0),other("q","PRK","infantry",2,0),other("q","PRK","tank",1,0),other("p","PRK","tank",4,0).concealed(0));
        var stages=snapshot(rows.counters(),List.of(List.of(0),List.of(1,2,3,4)),List.of(List.of(0),List.of(1,2,3,4)),List.of(List.of(0,1,2,3,4)));
        assertEquals(List.of("KOR infantry 1 unit/a1","PRK infantry 5 p|infantry,q|infantry","PRK tank 1 q|tank","PRK unknown_0 0 p|unknown_0"),show(stages,90,Set.of()));
        assertEquals(List.of(2),spots(stages,90,Set.of()).stream().map(spot->spot.columns().size()).toList());
        var coarse=lines(stages,201,Set.of());assertEquals(List.of(1,0),coarse.stream().map(line->line.counter().count()).toList());assertTrue(coarse.getLast().counter().unknown());assertEquals(0,coarse.getLast().counter().organization());
        assertEquals(List.of("p|infantry","q|infantry","q|tank","p|unknown_0"),coarse.getLast().hover());
        assertEquals(List.of(1,4),spots(snapshot(rows.counters(),List.of(List.of(0),List.of(1),List.of(2,3,4)),List.of(List.of(0),List.of(1,2,3,4)),List.of(List.of(0,1,2,3,4))),90,Set.of()).getFirst().columns().stream().map(List::size).toList());
    }
    @Test void upToTwelveChosenDivisionsStandAloneNearTheMap() {
        var units=IntStream.rangeClosed(1,14).mapToObj(i->unit("u"+i,1)).toArray(Unit[]::new);var rows=together(own("a","infantry",0,units));
        var twelve=new HashSet<String>();for(int i=1;i<=12;i++)twelve.add("unit/u"+i);var thirteen=new HashSet<>(twelve);thirteen.add("unit/u13");
        var alone=lines(rows,119.9,twelve);assertEquals(13,alone.size());assertEquals(12,alone.stream().filter(line->line.selected()&&line.counter().count()==1&&line.keys().size()==1).count());assertEquals(List.of("unit/u13","unit/u14"),alone.getLast().keys());
        assertEquals(List.of(12,2),lines(rows,120,twelve).stream().map(line->line.counter().count()).toList());
        var joined=lines(rows,119.9,thirteen);assertEquals(List.of(13,1),joined.stream().map(line->line.counter().count()).toList());assertEquals(List.of(true,false),joined.stream().map(Line::selected).toList());assertEquals(thirteen,Set.copyOf(joined.getFirst().keys()));
    }
    @Test void zoomingOutJoinsAndZoomingInSplitsTheSameCountersAgainWithTheirSelection() {
        var rows=snapshot(List.of(own("a","infantry",0,unit("a1",1),unit("a2",1)),own("b","infantry",4,unit("b1",1)),own("c","infantry",20,unit("c1",1),unit("c2",2))),
                List.of(List.of(0),List.of(1),List.of(2)),List.of(List.of(0,1),List.of(2)),List.of(List.of(0,1,2)));
        var near=List.of("KOR infantry 2 unit/a1,unit/a2","KOR infantry 1 unit/b1","KOR infantry 1 unit/c1","KOR infantry 1 unit/c2");
        assertEquals(near,show(rows,50,Set.of()));assertEquals(near,show(rows,100,Set.of()));
        assertEquals(List.of("KOR infantry 3 unit/a1,unit/a2,unit/b1","KOR infantry 1 unit/c1","KOR infantry 1 unit/c2"),show(rows,190,Set.of()));assertEquals(2,spots(rows,190,Set.of()).getFirst().x());
        assertEquals(List.of("KOR infantry 5 unit/a1,unit/a2,unit/b1,unit/c1,unit/c2"),show(rows,400,Set.of()));
        var chosen=Set.copyOf(lines(rows,190,Set.of()).getFirst().keys());assertEquals(List.of("KOR infantry 3 selected unit/a1,unit/a2,unit/b1","KOR infantry 2 unit/c1,unit/c2"),show(rows,400,chosen));
        assertEquals(List.of("KOR infantry 1 selected unit/a1","KOR infantry 1 selected unit/a2","KOR infantry 1 selected unit/b1","KOR infantry 1 unit/c1","KOR infantry 1 unit/c2"),show(rows,50,chosen));
        assertEquals(near,show(rows,50,Set.of()));
    }
    @Test void nearerSpotsAreDrawnOverFartherOnesWhateverTheirCountryOrOrder() {
        var own=own("own","infantry",0,unit("a1",1));var foe=other("foe","PRK","infantry",3,10);var ally=other("ally","USA","tank",2,20);
        for(var rows:List.of(List.of(own,foe,ally),List.of(ally,foe,own),List.of(foe,own,ally))) {
            var spots=spots(new Snapshot(ARMY,rows),50,Set.of());
            assertEquals(List.of("ally","foe","own"),drawn(spots,Spot::x,""));assertEquals(List.of("own","foe","ally"),drawn(spots,spot->100-spot.x(),""));
            assertEquals(rows.reversed().stream().map(Counter::stack).toList(),drawn(spots,spot->10,""));
        }
    }
    @Test void joinedAndSingleCountersAreOrderedByDepthOnly() {
        for(boolean joined:List.of(true,false)) {
            var near=List.of(own("near","infantry",0,unit("a1",1)),own("near-2","infantry",joined?0:80,unit("a2",1)));var far=List.of(own("far","infantry",40,unit("b1",1)),own("far-2","infantry",joined?80:40,unit("b2",1)));
            var rows=List.of(far.getFirst(),far.getLast(),near.getFirst(),near.getLast());var all=joined?List.of(List.of(0),List.of(2,3),List.of(1)):List.of(List.of(0,1),List.of(2),List.of(3));
            var spots=spots(snapshot(rows,all,all,all),90,Set.of());assertEquals(joined?List.of("far-2","far","near"):List.of("near-2","far","near"),drawn(spots,Spot::x,""));
        }
    }
    @Test void theSpotUnderTheMouseIsDrawnOverNearerOnes() {
        var rows=List.of(own("near","infantry",0,unit("a1",1)),own("middle","infantry",10,unit("b1",1)),other("far","PRK","infantry",3,20),other("far","PRK","tank",1,20));
        var spots=spots(new Snapshot(ARMY,rows),50,Set.of());
        assertEquals(List.of("far","middle","near"),drawn(spots,Spot::x,"gone"));assertEquals(List.of("middle","near","far"),drawn(spots,Spot::x,"far"));assertEquals(List.of("far","near","middle"),drawn(spots,Spot::x,"middle"));
    }
    @Test void aNewMessageKeepsTheSameSpotUnderTheMouseOnTop() {
        var own=own("own","infantry",0,unit("a1",1));var foe=other("foe","PRK","infantry",3,20);
        var hovered=spots(new Snapshot(ARMY,List.of(own,foe)),50,Set.of()).getLast().columns().getFirst().getFirst().counter().stack();
        for(var moved:List.of(other("foe","PRK","infantry",3,20.4),other("foe","PRK","infantry",2,21),other("foe","PRK","infantry",3,22).concealed(0)))for(var rows:List.of(List.of(own,moved),List.of(moved,own)))
            assertEquals(List.of("own","foe"),drawn(spots(new Snapshot(ARMY,rows),50,Set.of()),Spot::x,hovered));
        var joined=List.of(own("a","infantry",20,unit("a1",1)),own("b","infantry",24,unit("b1",1)),own("near","infantry",0,unit("n1",1)));var state=List.of(List.of(0,1),List.of(2));
        var line=spots(snapshot(joined,state,state,state),90,Set.of()).getFirst().columns().getFirst().getFirst().counter();assertEquals(2,line.count());
        var later=List.of(own("a","infantry",20.5,unit("a1",1)),own("b","infantry",24.5,unit("b1",1)),own("c","infantry",30,unit("c1",1)),joined.getLast());var grown=List.of(List.of(0,1,2),List.of(3));
        assertEquals(List.of("near","a"),drawn(spots(snapshot(later,grown,grown,grown),90,Set.of()),Spot::x,line.stack()));
    }
    @Test void wingsStayOverFleetsLikeTheOriginalAirBases() {
        var wing=new Counter("wing","KOR","air_fighter",40,30,70,0,1,.6,0,Status.IDLE).withAllegiance(Allegiance.OURS);var spots=spots(new Snapshot("hoi:atlas_air_test",List.of(wing,fleet("fleet",1,3,0,1))),50,Set.of());
        for(String hovered:List.of("","fleet","wing"))assertEquals(List.of("fleet","wing"),drawn(spots,Spot::x,hovered));
    }
    @Test void onlyTheUppermostIconUnderTheMouseAnswers() {
        var rows=List.of(own("own","infantry",0,unit("a1",1)),other("foe","PRK","infantry",3,10));var markers=List.of(marker(Kind.LAND,"battle",20));
        var expected=Map.of(20,"own",45,"own",55,"battle",65,"battle",90,"foe",200,"");
        for(int mouse:expected.keySet()) {
            String hovered="";
            for(int frame=0;frame<3;frame++) {
                var drawn=map(ARMY,rows,markers,hovered);assertEquals("battle",drawn.getLast());
                hovered=under(drawn,mouse,new Area("own",0,60),new Area("foe",40,100),new Area("battle",50,70));assertEquals(expected.get(mouse),hovered,"mouse at "+mouse+" in frame "+frame);
            }
        }
        assertEquals(List.of("own","foe","battle"),map(ARMY,rows,markers,"foe"));
    }
    @Test void wingsLieOverTheMissionsOfAnAirMapUntilTheMouseReachesOne() {
        var markers=List.of(marker(Kind.AIR_MISSION,"superiority",0),marker(Kind.AIR_MISSION,"support",0),marker(Kind.LAND,"battle",0),marker(Kind.RESULT,"result",0));
        for(String hovered:List.of("","wing","battle","result"))assertEquals("superiority+support,wing",String.join(",",map(AIR,WING,markers,hovered).subList(2,4)),hovered);
        assertEquals(List.of("result","battle"),map(AIR,WING,markers,"").subList(0,2));
        for(String hovered:List.of("superiority","support"))assertEquals(List.of("result","battle","wing","superiority+support"),map(AIR,WING,markers,hovered));
    }
    @Test void wingsOfACarrierLieWithTheirFleetUnderMissionsAndBattles() {
        var wing=WING.getFirst();var rows=List.of(wing,ships("KOR","navy_carrier"));var markers=List.of(marker(Kind.AIR_MISSION,"mission",0),marker(Kind.LAND,"battle",0));
        for(String hovered:List.of("","wing","ships","mission")) {
            var drawn=map(AIR,rows,markers,hovered);assertEquals(List.of("wing","battle","mission"),drawn,hovered);
            assertEquals("mission",under(drawn,50,new Area("wing",0,60),new Area("mission",40,100),new Area("battle",200,210)),hovered);
        }
        var fleets=List.of(wing,rows.getLast(),new Counter("other","KOR","navy_destroyer",3,50,70,0,.5,1,0,Status.IDLE).withAllegiance(Allegiance.OURS));var joined=List.of(List.of(0),List.of(1,2));
        var spots=spots(snapshot(fleets,joined,joined,joined),90,Set.of());assertEquals(List.of(30.0,40.0),spots.stream().map(Spot::x).toList());assertEquals(List.of(10,10),spots.stream().map(Spot::priority).toList());
    }
    @Test void aLandBaseLiesOverMissionsAndTheOtherRowsOfItsProvinceDoNot() {
        var wing=WING.getFirst();var markers=List.of(marker(Kind.AIR_MISSION,"mission",0),marker(Kind.LAND,"battle",0));
        for(var beside:List.of(ships("KOR","navy_destroyer"),ships("USA","navy_carrier"),own("ships","infantry",30,unit("a1",1))))for(var rows:List.of(List.of(wing,beside),List.of(beside,wing))) {
            for(String hovered:List.of("","wing","ships"))assertEquals(List.of("ships","battle","mission","wing"),map(AIR,rows,markers,hovered),hovered);
            var spots=spots(new Snapshot(AIR,rows),50,Set.of());assertEquals(List.of(List.of(beside),List.of(wing)),spots.stream().map(Spot::rows).toList());
            for(var spot:spots) {
                var lines=spot.columns().stream().flatMap(List::stream).toList();assertEquals(rows,lines.stream().map(Line::counter).toList());
                assertEquals(spot.rows(),lines.stream().filter(line->line.priority()==spot.priority()).map(Line::counter).toList());
            }
        }
    }
    @Test void theCounterFilterLeavesNoPlaceOfAHiddenCounterAndKeepsEveryWing() {
        var ally=new Counter("ally","JAP","air_cas",12,30,70,0,1,.6,0,Status.IDLE).withAllegiance(Allegiance.ALLIED);
        var rows=List.of(own("own","infantry",0,unit("a1",1)),other("beside","PRK","infantry",3,0),other("alone","PRK","infantry",2,10),other("base","USA","tank",1,30),ally,WING.getFirst());
        var apart=List.of(List.of(0),List.of(1),List.of(2),List.of(3),List.of(4),List.of(5));var joined=List.of(List.of(1,0),List.of(2,3),List.of(4),List.of(5));var snapshot=snapshot(rows,apart,joined,joined);
        for(double height:new double[]{50,90,190,400}) {
            var spots=CommanderCounterGroups.of(snapshot,Zoom.of(height,ARMY,0),Set.of(),"KOR");
            assertEquals(List.of(List.of("own"),List.of("ally","wing")),spots.stream().map(spot->spot.rows().stream().map(Counter::stack).toList()).toList(),"height "+height);
            assertEquals(List.of(List.of(List.of("own")),List.of(List.of("ally"),List.of("wing"))),spots.stream().map(spot->spot.columns().stream().map(lines->lines.stream().map(line->line.counter().stack()).toList()).toList()).toList(),"height "+height);
            assertEquals(List.of(10,30),spots.stream().map(Spot::priority).toList(),"height "+height);
            assertEquals(rows.size(),spots(snapshot,height,Set.of()).stream().mapToInt(spot->spot.rows().size()).sum(),"height "+height);
        }
    }
    @Test void theClickOnAnAirMapReachesTheIconThatIsSeenThere() {
        var markers=List.of(marker(Kind.AIR_MISSION,"superiority",0),marker(Kind.AIR_MISSION,"support",0));String hovered="";
        var mouse=List.of(50,90,50,20,50);var expected=List.of("wing","superiority+support","superiority+support","wing","wing");
        for(int step=0;step<mouse.size();step++)for(int frame=0;frame<2;frame++) {
            String seen=under(map(AIR,WING,markers,hovered),mouse.get(step),new Area("wing",0,60),new Area("superiority+support",40,100));
            assertEquals(expected.get(step),seen,"step "+step+" in frame "+frame);hovered=seen.equals("wing")?seen:"support";
        }
    }
    @Test void navalMissionsLieOverBattlesOnlyOnTheNavalMap() {
        var markers=List.of(marker(Kind.NAVAL,"battle",0),marker(Kind.RESULT,"result",0),marker(Kind.MISSION,"patrol",0),marker(Kind.MISSION,"raid",0));
        var army=List.of(own("own","infantry",30,unit("a1",1)));
        for(String hovered:List.of("","raid"))assertEquals(List.of("own","patrol+raid","result","battle"),map(ARMY,army,markers,hovered));
        assertEquals(List.of("patrol+raid","own","result","battle"),map(ARMY,army,markers,"own"));assertEquals(List.of("own","patrol+raid","battle","result"),map(ARMY,army,markers,"result"));
        for(String hovered:List.of("","fleet","battle","patrol"))assertEquals(List.of("fleet","result","battle","patrol+raid"),map("hoi:atlas_navy_test",List.of(fleet("fleet",1,3,0,1)),markers,hovered));
    }
    @Test void missionsOfOneRegionShareAnIconAndTheOldestOfEqualIconsIsOnTop() {
        var markers=List.of(marker(Kind.MISSION,"patrol",0),marker(Kind.RESULT,"old",0),marker(Kind.MISSION,"far",9),marker(Kind.MISSION,"raid",0),marker(Kind.RESULT,"new",0));
        assertEquals(List.of("far","patrol+raid","new","old"),map(ARMY,List.of(),markers,""));assertEquals(List.of("patrol+raid","far","new","old"),map(ARMY,List.of(),markers,"far"));
    }
    @Test void rowsWithoutPlacesStayAsTheServerSentThem() {
        var rows=new Snapshot(ARMY,List.of(own("a","infantry",0,unit("a1",1),unit("a2",1)),own("a","tank",0,unit("t1",1)),other("p","PRK","infantry",3,0),other("q","PRK","infantry",2,4)));
        var spots=spots(rows,3000,Set.of());assertEquals(List.of(2,1),spots.stream().map(spot->spot.columns().size()).toList());
        assertEquals(rows.counters(),lines(rows,3000,Set.of()).stream().map(Line::counter).toList());assertTrue(lines(rows,3000,Set.of()).stream().noneMatch(Line::coarse));
    }
    @Test void aFullSnapshotKeepsEveryDivisionAtEveryHeight() {
        var rows=new ArrayList<Counter>();int members=UnitHud.MAX_UNITS/UnitHud.MAX_ROWS;
        for(int row=0;row<UnitHud.MAX_ROWS;row++){int stack=row;rows.add(own("stack-"+row,"infantry",row,IntStream.range(0,members).mapToObj(i->unit("division-"+stack+"-"+i,i%4)).toArray(Unit[]::new)));}
        var provinces=IntStream.range(0,rows.size()).mapToObj(List::of).toList();var states=IntStream.range(0,rows.size()/4).mapToObj(state->IntStream.range(state*4,state*4+4).boxed().toList()).toList();
        var full=snapshot(rows,provinces,states,List.of(IntStream.range(0,rows.size()).boxed().toList()));
        for(double height:new double[]{50,90,190,250,400}) {
            var lines=lines(full,height,Set.of());assertEquals(members*rows.size(),lines.stream().mapToInt(line->line.counter().count()).sum());assertEquals(members*rows.size(),lines.stream().flatMap(line->line.keys().stream()).distinct().count());
            for(var line:lines)assertDoesNotThrow(()->new UnitHudHover.Request(1,line.hover(),UnitHudHover.Part.LIST,line.coarse()));
        }
    }
}
