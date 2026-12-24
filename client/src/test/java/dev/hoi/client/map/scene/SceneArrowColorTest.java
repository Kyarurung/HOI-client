package dev.hoi.client.map.scene;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SceneArrowColorTest {
    @Test void linesAndArrowsUseTheirOriginalSaturationAndBrightness() {
        assertEquals(0xffd80000,SceneArrowColor.line(0x903030,1));assertEquals(0xff900000,SceneArrowColor.arrow(0x903030,1));
        assertEquals(0xffbfbfbf,SceneArrowColor.line(0x7f7f7f,1));assertEquals(0xffffffff,SceneArrowColor.arrow(0xffffff,1));assertEquals(0xff00ff00,SceneArrowColor.line(0x00ff00,1));
    }
    @Test void emphasisBrightensTheSelectionAndFadesTheRest() {
        assertEquals(0xfff50000,SceneArrowColor.arrow(0x993333,2));assertEquals(0xb36b1212,SceneArrowColor.arrow(0x993333,.5));assertEquals(0x663d2525,SceneArrowColor.arrow(0x993333,0));
    }
    @Test void blinkFadesInTheOriginalRhythm() {
        double period=2*Math.PI/5.5;for(double time=0;time<period;time+=.01){double level=SceneArrowColor.blink(time);assertTrue(level>=0&&level<=1);assertEquals(level,SceneArrowColor.blink(time+period),1e-9);}
        assertEquals(Math.pow(1-.675,2),SceneArrowColor.blink(Math.PI/2/5.5),1e-9);assertEquals(1,SceneArrowColor.blink(3*Math.PI/2/5.5),1e-9);assertEquals(0x40123456,SceneArrowColor.faded(0x80123456,.5));
    }
}
