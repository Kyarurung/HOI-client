package dev.hoi.client.screen.industry;

import dev.hoi.protocol.industry.IndustryView;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IndustryProductionIndicatorsTest {
    @Test void navalLinesShowTheServerCompletionDateOrTheOriginalPlaceholder() {
        var line=new IndustryView.Line("line","ship",1,1,.5,.025,.25,0);
        assertEquals("--",IndustryProductionIndicators.speed(line,true));
        assertEquals("7 6월 2020",IndustryProductionIndicators.speed(line.withEta("7 6월 2020"),true));
    }
    private IndustryView.Equipment equipment(String id,long stock,long deployed,long demand,String replacement) {
        return new IndustryView.Equipment(id,id,"","armor",false,true,1,10,Map.of(),stock,0,deployed,0,replacement,"tank","전차",demand,false,id);
    }
    @Test void theServerNeedPicksTheSourceDestinationTextAndTheShortageShownInTheTooltip() {
        var line=new IndustryView.Line("line","new",1,1,.5,1,0,0);
        assertNull(IndustryProductionTooltips.shortage(line));
        assertEquals(40L,IndustryProductionTooltips.shortage(withNeed(line,2,40)));
        assertEquals(0L,IndustryProductionTooltips.shortage(withNeed(line,1,25)));
        assertEquals(0L,IndustryProductionTooltips.shortage(withNeed(line,0,7)));
        var rifle=equipment("infantry_equipment_1",0,0,0,"");
        var plane=new IndustryView.Equipment("fighter","fighter","","air",false,true,1,10,Map.of(),0,0,0,0,"","fighter","전투기",0L,false,"fighter");
        assertEquals("PROD_LINE_LAND_DEST_RESERVES",IndustryProductionIndicators.targetKey(rifle,0));assertEquals("PROD_LINE_PLANE_DEST_RESERVES",IndustryProductionIndicators.targetKey(plane,0));
        assertEquals("PROD_LINE_LAND_DEST_UPGRADING",IndustryProductionIndicators.targetKey(rifle,1));assertEquals("PROD_LINE_PLANE_DEST_UPGRADING",IndustryProductionIndicators.targetKey(plane,1));
        assertEquals("PROD_LINE_LAND_DEST_REINFORCEMENT",IndustryProductionIndicators.targetKey(rifle,2));assertEquals("PROD_LINE_PLANE_DEST_REINFORCEMENT",IndustryProductionIndicators.targetKey(plane,2));
    }
    @Test void theBarTurnsYellowForMissingResourcesAndRedFromEightyPercentAndIsFullAboveOneUnitADay() {
        for(var expected:Map.of(0.0,"",.05,"_yellow",.79,"_yellow",.8,"_red",1.0,"_red").entrySet())
            assertEquals("production/line/progress_fill"+expected.getValue(),IndustryProductionIndicators.fill(new IndustryView.Line("line","new",1,1,.5,1,0,expected.getKey())));
        assertEquals(.25,IndustryProductionIndicators.filled(new IndustryView.Line("line","new",1,1,.5,1,.25,0)));
        assertEquals(1,IndustryProductionIndicators.filled(new IndustryView.Line("line","new",1,1,.5,1.01,.25,0)));
    }
    private static IndustryView.Line withNeed(IndustryView.Line line,int state,long value) {return line.withNeed(state,value);}
    @Test void sourceRolesDistinguishTankDestroyersArtilleryAndAirDefense() {
        assertEquals("production/roles/land_0",IndustryProductionIndicators.landRole(equipment("modern_tank_destroyer_equipment_1",0,0,0,"")));
        assertEquals("production/roles/land_1",IndustryProductionIndicators.landRole(equipment("modern_tank_artillery_equipment_1",0,0,0,"")));
        assertEquals("production/roles/land_2",IndustryProductionIndicators.landRole(equipment("modern_tank_anti_air_equipment_1",0,0,0,"")));
        assertEquals("production/roles/land_1",IndustryProductionIndicators.landRole(equipment("motorized_rocket_equipment_1",0,0,0,"")));
        for(String role:List.of("infantry_equipment_1","mechanized_equipment_1","modern_tank_equipment_1","hoi:chassis/modern_tank_anti_air"))
            assertEquals("",IndustryProductionIndicators.landRole(equipment(role,0,0,0,"")));
    }
}
