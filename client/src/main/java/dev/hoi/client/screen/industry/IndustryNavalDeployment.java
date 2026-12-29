package dev.hoi.client.screen.industry;

import dev.hoi.client.ui.industry.IndustryEquipmentDesigns;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.industry.IndustryView.*;

final class IndustryNavalDeployment {
    private IndustryNavalDeployment() {}
    static String tooltip(NavalTarget target) {
        if(target.id().isEmpty())return IndustryEquipmentDesigns.tooltip("PRODUCTION_NAVAL_DEPLOYMENT_AUTO_DEPLOYMENT");
        String name=target.name()+(target.fleet()?"":" ("+target.level()+")");
        return ProtocolTooltip.delayed(text(target.fleet()?"PRODUCTION_DEPLOY_TO_FLEET":"PRODUCTION_DEPLOY_TO_BASE",target.fleet()?"FLEET":"BASE",name),"\n\n",target.port().isEmpty()?"":IndustryEquipmentDesigns.tooltip("PRODUCTION_RIGHT_CLICK_TO_ZOOM"));
    }
    static NavalTarget target(NavalDeployment deployment,String destination) {
        String id=destination.isEmpty()&&!deployment.ports().isEmpty()?deployment.ports().getFirst().id():destination;
        return deployment.targets().stream().filter(target->target.id().equals(id)).findFirst().orElse(null);
    }
    static String lineTooltip(NavalDeployment deployment,NavalTarget target) {
        if(target==null)return IndustryEquipmentDesigns.tooltip("PRODUCTION_NAVAL_DEPLOYMENT_NOT_DEPLOYABLE");
        if(!target.fleet())return ProtocolTooltip.delayed(text("PRODUCTION_NAVAL_DEPLOYMENT_BASE","STATE",target.name()),"\n\n",IndustryEquipmentDesigns.tooltip("PRODUCTION_RIGHT_CLICK_TO_ZOOM"));
        var home=target.port().isEmpty()?null:target(deployment,target.port());
        return home==null?text("PRODUCTION_NAVAL_DEPLOYMENT_FLEET_INVALID_BASE","FLEET",target.name())
                :text("PRODUCTION_NAVAL_DEPLOYMENT_FLEET","FLEET",target.name()).replace("$STATE|H$","§e"+home.name()+"§r");
    }
    private static String text(String key,String argument,String value) {
        return IndustryEquipmentDesigns.tooltip(key).replace("$"+argument+"|H$","§e"+value+"§r");
    }
}
