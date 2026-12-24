package dev.hoi.client.map.commander;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.MapModeToggle;
import dev.hoi.protocol.commander.CommanderHudPayloads.AlliedOverlay;
import dev.hoi.protocol.commander.CommanderHudPayloads.PlanPresentation;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CommanderAlliedPlans {
    private static final Map<String,PlanPresentation> known=new LinkedHashMap<>();
    private static List<PlanPresentation> plans=List.of();
    private static String country="",dimension="";
    private CommanderAlliedPlans() {}
    public static void accept(AlliedOverlay packet){
        if(packet.reset()){clear();country=packet.country();dimension=packet.dimension();}
        else if(!packet.country().equals(country)||!packet.dimension().equals(dimension))return;
        packet.removed().forEach(known::remove);packet.plans().forEach(plan->known.put(plan.id(),plan));plans=List.copyOf(known.values());
    }
    public static List<PlanPresentation> plans(String shown){return MapModeToggle.ALLIED_PLANS.on()&&shown.equals(dimension)&&country.equals(ClientCampaignHud.country())?plans:List.of();}
    public static void clear(){known.clear();plans=List.of();country="";dimension="";}
}
