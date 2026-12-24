package dev.hoi.client.map;

import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapNightTest {
    @AfterEach void day(){MapNight.set(0);}
    private static void near(float red,float green,float blue,Vector3f seen){assertTrue(new Vector3f(red,green,blue).equals(seen,.001f),seen.toString());}
    @Test void theChangeMovesLikeTheOriginal(){
        assertEquals(.2f,MapNight.step(0,1,1/60f),1e-5f);assertEquals(.36f,MapNight.step(.2f,1,1/60f),1e-5f);assertEquals(.8f,MapNight.step(1,0,1/60f),1e-5f);
        assertEquals(.001f,MapNight.step(0,1,0),1e-6f);assertEquals(1,MapNight.step(0,1,1));assertEquals(0,MapNight.step(1,0,30));
        assertEquals(1,MapNight.step(.9985f,1,0));assertEquals(0,MapNight.step(.0015f,0,0));assertEquals(0,MapNight.step(0,0,1));
    }
    @Test void theGroundAndTheModelsDarkenByTheOriginalFormulas(){
        MapNight.set(1);near(.7769f,.7771f,.7772f,MapNight.shade(new Vector3f(1),MapNight.GROUND));near(.6879f,.7101f,.7315f,MapNight.shade(new Vector3f(1),MapNight.MODEL));assertEquals(.8222f,MapNight.name(),.001f);
        near(.6155f,.3897f,.4128f,MapNight.shade(new Vector3f(1,0,0),MapNight.MODEL));
        MapNight.set(.5f);near(.861f,.8696f,.8782f,MapNight.shade(new Vector3f(1),MapNight.MODEL));assertEquals(.9163f,MapNight.name(),.001f);
    }
    @Test void aDayColourStaysAndANightColourKeepsItsAlpha(){
        int color=0x80FF8040;assertEquals(color,MapNight.shade(color,MapNight.GROUND));assertEquals(color,MapNight.shade(color,MapNight.MODEL));
        MapNight.set(1);int night=MapNight.shade(color,MapNight.GROUND);assertEquals(0x80,night>>>24);assertEquals(198,night>>16&255,1);assertEquals(100,night>>8&255,1);assertEquals(51,night&255,1);
    }
}
