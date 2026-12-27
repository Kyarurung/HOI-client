package dev.hoi.client.map.commander;

import dev.hoi.client.map.commander.CommanderPlanOverlay.*;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CommanderPlanOverlayTest {
    private static final int OWN=0x336699,GREEN=0x00ff00;
    private static PlanPresentation plan(String id,String owner,String parent,boolean marked,PlanStyle style){return new PlanPresentation(id,owner,parent,1,false,marked,List.of(new PlanLine(style,"","",2,List.of(new PlanSpot(0,0),new PlanSpot(1,0)))));}
    private static final PlanPresentation FRONT=plan("front","a","",false,PlanStyle.FRONT),ARROW=plan("arrow","a","front",true,PlanStyle.MOVE),FALLBACK=plan("fallback","a","",false,PlanStyle.FALLBACK),OTHER=plan("other","b","",false,PlanStyle.FRONT),BORDER=plan("1/PRK","","",false,PlanStyle.ROOT);
    private static State state(String tool,String hovered,String edited,String drawn,String card,String... owners){return new State(tool,hovered,CommanderPlanOverlay.dependents(List.of(FRONT,ARROW,FALLBACK,OTHER),hovered),edited,drawn,card,Set.of(owners));}
    private static Tone tone(PlanPresentation plan,State state){return CommanderPlanOverlay.tone(plan,plan.lines().getFirst().style(),OWN,state);}
    @Test void plansOfTheSelectedArmyStandOutAndThePointedLineTurnsGreen() {
        assertEquals(new Tone(OWN,1,false),tone(FRONT,state("","","","","")));assertEquals(new Tone(OWN,2,false),tone(FRONT,state("","","","","","a")));assertEquals(new Tone(OWN,.5,false),tone(OTHER,state("","","","","","a")));
        assertEquals(new Tone(OWN,0,false),tone(FRONT,state("","","","","b","a")));assertEquals(new Tone(OWN,2,false),tone(OTHER,state("","","","","b","a")));assertEquals(new Tone(GREEN,1,false),tone(OTHER,state("","other","","","","a")));
    }
    @Test void bordersAreYellowGreenUnderTheCursorAndRedWhileAnotherOneIsDrawn() {
        assertEquals(new Tone(0xffff00,1,false),tone(BORDER,state("LAND/FRONT","","","","","a")));assertEquals(new Tone(GREEN,1,false),tone(BORDER,state("LAND/FRONT","1/PRK","","","","a")));
        assertEquals(new Tone(0xff0000,1,false),tone(BORDER,state("LAND/FRONT","1/PRK","","2/PRK","","a")));assertEquals(new Tone(GREEN,1,false),tone(BORDER,state("LAND/FRONT","1/PRK","","1/PRK","","a")));
    }
    @Test void deletingBlinksThePointedLineAndEverythingThatHangsOnIt() {
        var state=state("LAND/DELETE_PLAN","front","","","","a");assertTrue(tone(FRONT,state).blink());assertEquals(new Tone(OWN,2,true),tone(ARROW,state));assertFalse(tone(FALLBACK,state).blink());
        assertEquals(new Tone(OWN,2,false),tone(FRONT,state("LAND/DELETE_PLAN","arrow","","","","a")));
    }
    @Test void executingAndAssigningBlinkOnlyWhatTheSelectionCanUse() {
        assertEquals(new Tone(OWN,2,true),tone(FRONT,state("LAND/EXECUTE_PLAN","front","","","","a")));assertEquals(new Tone(OWN,.5,false),tone(OTHER,state("LAND/EXECUTE_PLAN","other","","","","a")));
        assertEquals(new Tone(OWN,2,true),tone(ARROW,state("LAND/ASSIGN_UNITS","arrow","","","","a")));assertEquals(new Tone(GREEN,1,false),tone(FRONT,state("LAND/ASSIGN_UNITS","front","","","","a")));assertEquals(new Tone(OWN,2,false),tone(FRONT,state("LAND/ASSIGN_UNITS","","","","","a")));
    }
    @Test void editingBlinksTheOwnLinesUntilOneIsTaken() {
        assertEquals(new Tone(OWN,2,true),tone(FRONT,state("LAND/EDIT_PLAN","","","","","a")));for(var still:List.of(ARROW,FALLBACK,OTHER))assertFalse(tone(still,state("LAND/EDIT_PLAN","","","","","a")).blink());
        assertEquals(new Tone(GREEN,1,false),tone(FRONT,state("LAND/EDIT_PLAN","front","","","","a")));assertEquals(new Tone(GREEN,1,true),tone(FRONT,state("LAND/EDIT_PLAN/FRONT","","front","","","a")));assertFalse(tone(FRONT,state("LAND/EDIT_PLAN","","arrow","","","a")).blink());
    }
    @Test void kindsLieInTheOrderOfTheOriginalFileAndThePointedPlanRisesInsideItsOwnKind() {
        var kinds=List.of(PlanStyle.MAGNET,PlanStyle.VIRTUAL,PlanStyle.MOVE,PlanStyle.OFFENCE,PlanStyle.BLITZ,PlanStyle.BLITZ_MOVE,PlanStyle.FRONT,PlanStyle.GROUP_SECTION,PlanStyle.FALLBACK,PlanStyle.ROOT,PlanStyle.GROUP_OFFENCE,PlanStyle.GROUP_MOVE,PlanStyle.GROUP_FRONT,PlanStyle.GROUP_FRONT_WHOLE);
        assertEquals(Set.of(PlanStyle.values()),Set.copyOf(kinds));var orders=new ArrayList<Integer>();
        for(var kind:kinds)for(int tier=0;tier<4;tier++)for(int position:new int[]{2,3,4,200000})orders.add(CommanderPlanOverlay.order(kind,tier,position));
        assertEquals(orders.stream().sorted().distinct().toList(),orders);
    }
    @Test void everyServerStyleHasItsOwnLook() {for(var style:PlanStyle.values())assertNotNull(CommanderPlanOverlay.STYLES.get(style),style.name());}
    @Test void theDraggedLineIsResampledSmoothedAndBounded() {
        var line=CommanderPlanDraft.spots(List.of(new Vec3(0,64,0),new Vec3(2,64,0),new Vec3(2,64,2)));assertEquals(17,line.size());assertEquals(new PlanSpot(0,0),line.getFirst());assertEquals(new PlanSpot(2,2),line.getLast());
        assertTrue(line.get(8).x()<2&&line.get(8).z()>0);for(int i=1;i<line.size();i++)assertTrue(Math.hypot(line.get(i).x()-line.get(i-1).x(),line.get(i).z()-line.get(i-1).z())<=.25+1e-6);
        assertTrue(CommanderPlanDraft.spots(List.of(new Vec3(0,64,0),new Vec3(5632,64,0),new Vec3(5632,64,2048),new Vec3(0,64,2048))).size()<=8192);assertEquals(List.of(),CommanderPlanDraft.spots(List.of(new Vec3(1,64,1),new Vec3(1,64,1))));
    }
}
