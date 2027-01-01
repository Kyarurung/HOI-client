package dev.hoi.client.map;

import com.google.gson.JsonParser;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapSunRenderTest {
    private static final Matrix4f VIEW=new Matrix4f().perspective((float)Math.toRadians(90),2,.05f,100);
    private static float strength(double x,double y,float night){return MapSunRender.place(VIEW,new Vector3f((float)x,(float)y,-1),2,night).w;}
    @Test void theSunStandsWhereThePictureSaysItIs(){
        assertTrue(new Vector3f(0,0,1).equals(direction(180,0),1e-6f));
        assertTrue(new Vector3f(1,0,0).equals(direction(90,0),1e-6f));
        assertTrue(new Vector3f(0,1,0).equals(direction(180,90),1e-6f));
        float half=(float)Math.sqrt(.5);assertTrue(new Vector3f(0,half,-half).equals(direction(0,45),1e-6f));
    }
    private static Vector3f direction(double azimuth,double altitude){return MapSkyRender.direction(JsonParser.parseString("{\"azimuth\":"+azimuth+",\"altitude\":"+altitude+"}").getAsJsonObject());}
    @Test void theLightFollowsTheSunOverTheScreen(){
        var place=MapSunRender.place(VIEW,new Vector3f(1,.5f,-1),2,0);
        assertEquals(1,place.x,1e-5);assertEquals(.5,place.y,1e-5);assertEquals(2,place.z);assertEquals(1,place.w);
    }
    @Test void theLightFadesOutWithoutAJumpBeyondTheEdge(){
        assertEquals(1,strength(1.99,0,0));assertEquals(.5,strength(2.125,0,0),1e-4);assertEquals(0,strength(2.26,0,0));assertEquals(0,strength(0,1.26,0));
        float last=1;for(double x=2;x<2.3;x+=.005){float now=strength(x,0,0);assertTrue(now<=last&&last-now<.04,"at "+x+": "+last+" to "+now);last=now;}
        assertEquals(0,MapSunRender.place(VIEW,new Vector3f(0,0,1),2,0).w);
    }
    @Test void theNightPutsTheLightOut(){assertEquals(.25,strength(0,0,.75f),1e-6);assertEquals(0,strength(0,0,1));}
}
