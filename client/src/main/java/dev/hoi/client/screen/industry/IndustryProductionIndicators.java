package dev.hoi.client.screen.industry;

import dev.hoi.client.ui.industry.IndustryEquipmentDesigns;
import dev.hoi.protocol.industry.IndustryProductionRate;
import dev.hoi.protocol.industry.IndustryView;
import dev.hoi.protocol.industry.IndustryView.Equipment;
import java.util.*;

final class IndustryProductionIndicators {
    private IndustryProductionIndicators() {}
    static String speed(IndustryView.Line line,boolean naval) {
        if(naval&&line.daily()>0)return line.eta()==null?"--":line.eta();
        var rate=IndustryProductionRate.of(line.daily(),line.progress());
        return IndustryEquipmentDesigns.tooltip(rate.key()).replace("$AMOUNT$",rate.amount());
    }
    static String fill(IndustryView.Line line) {
        return "production/line/progress_fill"+(line.shortage()>=.8?"_red":line.shortage()>0?"_yellow":"");
    }
    static double filled(IndustryView.Line line) {return line.daily()>1?1:line.progress();}
    static String targetKey(Equipment equipment,int target) {
        return (equipment.group().equals("air")?"PROD_LINE_PLANE_DEST_":"PROD_LINE_LAND_DEST_")+switch(target) {case 1->"UPGRADING";case 2->"REINFORCEMENT";default->"RESERVES";};
    }
    static String landRole(Equipment equipment) {
        if(equipment.naval()||equipment.group().equals("air")||equipment.id().startsWith("hoi:chassis/"))return "";
        String role=equipment.designer()==null||equipment.designer().plain()?Objects.toString(equipment.sourceEquipment(),""):equipment.designer().role();
        int frame=role.contains("anti_air")||role.contains("_aa_")||role.contains("spaa")?2:
                role.contains("tank_destroyer")||role.contains("anti_tank")?0:
                role.contains("rocket")||role.contains("artillery")||role.contains("spg")?1:-1;
        return frame<0?"":"production/roles/land_"+frame;
    }
}
