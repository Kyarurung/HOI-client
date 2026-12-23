package dev.hoi.client.map;

import dev.hoi.protocol.decision.DecisionPayloads;
import dev.hoi.protocol.map.MapAtlasScene;
import dev.hoi.client.map.scene.*;
import java.util.*;

public final class MapDecisionOverlay {
    private final SceneAssembler assembler=new SceneAssembler();
    private final Map<String,List<MapAtlasScene.Box>> cache=new LinkedHashMap<>();
    private String selected="",dimension="",assembling="";
    private int retainedBoxes;
    public void select(String row,String dimension) {
        if(!this.dimension.equals(dimension))clear();
        this.dimension=dimension;selected=row;
        SceneRenderer.decision(cache.getOrDefault(row,List.of()));
    }
    public boolean receive(DecisionPayloads.Highlight packet,String dimension) {
        if(!packet.page().dimension().equals(dimension) || !this.dimension.equals(dimension))return false;
        if(!assembling.equals(packet.row())) {assembler.clear();assembling=packet.row();}
        var boxes=assembler.accept(packet.page());
        if(boxes==null)return false;
        var previous=cache.remove(packet.row());if(previous!=null)retainedBoxes-=previous.size();
        while(!cache.isEmpty() && (cache.size()>=64 || retainedBoxes+boxes.size()>MapAtlasScene.PAGE_SIZE*MapAtlasScene.MAX_PAGES))
            retainedBoxes-=cache.remove(cache.keySet().iterator().next()).size();
        cache.put(packet.row(),boxes);retainedBoxes+=boxes.size();
        if(packet.row().equals(selected))SceneRenderer.decision(boxes);
        return true;
    }
    public void clear() {
        selected="";dimension="";assembling="";retainedBoxes=0;cache.clear();assembler.clear();SceneRenderer.decision(List.of());
    }
}
