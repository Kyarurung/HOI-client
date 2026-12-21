package dev.hoi.client.map.commander;

import dev.hoi.protocol.commander.CommanderHudPayloads.PlanPoint;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CommanderFallbackOverlayTest {
    @Test void lineRepeatsTheOriginalPatternEveryThreeWidthsAndFollowsTheTerrain() {
        var v=CommanderFallbackOverlay.vertices(List.of(new PlanPoint(0,65,0),new PlanPoint(4.5f,65,0),new PlanPoint(4.5f,65,4.5f)),(x,z)->64+x/10);
        assertEquals(16*32,v.length);
        for(int quad=0;quad<16;quad++){int o=quad*32;double u0=quad%2*.5;assertEquals(u0,v[o+3],1e-6);assertEquals(u0,v[o+11],1e-6);assertEquals(u0+.5,v[o+19],1e-6);assertEquals(u0+.5,v[o+27],1e-6);assertEquals(0,v[o+4]);assertEquals(1,v[o+12]);}
        for(int i=0;i<v.length;i+=8)assertEquals(64+v[i]/10+CommanderFallbackOverlay.LIFT,v[i+1],1e-4);
        assertEquals(CommanderFallbackOverlay.WIDTH,Math.hypot(v[8]-v[0],v[10]-v[2]),1e-5);
        int corner=7*32+24;assertEquals(4.5+CommanderFallbackOverlay.WIDTH/2,v[corner],1e-5);assertEquals(-CommanderFallbackOverlay.WIDTH/2,v[corner+2],1e-5);assertEquals(v[corner],v[8*32],1e-6);assertEquals(v[corner+2],v[8*32+2],1e-6);
        var single=CommanderFallbackOverlay.vertices(List.of(new PlanPoint(10,65,10),new PlanPoint(10,65,10)),(x,z)->64);
        assertEquals(2*32,single.length);assertEquals(10-CommanderFallbackOverlay.REPEAT/2,single[0],1e-5);assertEquals(10+CommanderFallbackOverlay.REPEAT/2,single[32+16],1e-5);
        assertEquals(0,CommanderFallbackOverlay.vertices(List.of(new PlanPoint(0,65,0),new PlanPoint(4.5f,65,0)),(x,z)->Double.NaN).length);
        assertEquals(0,CommanderFallbackOverlay.vertices(List.of(),(x,z)->64).length);
    }
}
