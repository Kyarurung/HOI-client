package dev.hoi.client.screen.decision;

import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.protocol.decision.DecisionPayloads;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class DecisionRowAlignment {
    static final double EVENT=16.5,CATEGORY=33;
    static final String TRACK="decision/ui/track_decision/frame_",SELECT="decision/ui/select/frame_",TRACK_CATEGORY="decision/ui/track_category/frame_";
    private static final double ROW=19,CLOCK=16.5;
    private DecisionRowAlignment() {}
    static double row(DecisionPayloads.Row row,double y) { return y+(row.target()==null?ROW:ROW-1); }
    static double top(String path,double center) { return center-UiAssets.visibleCenter(path); }
    static void art(GuiGraphicsExtractor g,UiMenuStyle.Frame at,String path,double x,double center) { at.art(g,path,x,top(path,center)); }
    static void timer(GuiGraphicsExtractor g,UiMenuStyle.Frame at,double x,double center,double scale) {
        int[] size=UiAssets.imageSize("decision/timer");
        at.art(g,"decision/timer",x-size[0]*scale/2,center-CLOCK*scale,size[0]*scale,size[1]*scale);
    }
}
