package dev.hoi.client.screen.decision;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

final class DecisionPanelBand {
    private static final int COLUMNS=32,NEAR=4,OUTSIDE=-100;
    private static final double EDGE=12,TALLEST=3.4;
    private final Map<String,double[][]> pictures=new HashMap<>();
    void clear() { pictures.clear(); }
    double[] around(String path,double from,double to,List<int[]> spans,double height,double middle,double ink) {
        var rows=pictures.computeIfAbsent(path,DecisionPanelBand::brightness);
        if(rows.length==0 || height<=0 || middle<0 || middle>=height)return null;
        int first=Math.clamp((int)Math.floor(from*COLUMNS),0,COLUMNS-1),last=Math.clamp((int)Math.ceil(to*COLUMNS),first+1,COLUMNS);
        var shade=new double[rows.length];
        for(int row=0;row<rows.length;row++) {
            for(int column=first;column<last;column++)shade[row]+=rows[row][column];
            shade[row]/=last-first;
        }
        return around(shade,spans,height,middle,ink);
    }
    static double[] around(double[] shade,List<int[]> spans,double height,double middle,double ink) {
        int at=source(spans,shade.length,height,middle);
        if(at<0)return new double[0];
        if(shade[at]<0)return spans==null?between(shade,at,height/shade.length,ink):new double[0];
        int[] inside=inside(shade,at);
        double top=middle,bottom=middle,step=spans==null?height/shade.length:1;
        if(spans==null) {top=inside[0]*step;bottom=inside[1]*step;}
        else {
            top=Math.floor(middle);bottom=top+1;
            while(top>0 && within(inside,source(spans,shade.length,height,top-.5)))top--;
            while(bottom<height && within(inside,source(spans,shade.length,height,bottom+.5)))bottom++;
        }
        return bottom-top<ink-1e-6 || bottom-top>TALLEST*ink?null:new double[]{top,bottom};
    }
    private static double[] between(double[] shade,int at,double step,double ink) {
        int top=at,bottom=at;
        while(top>=0 && shade[top]<0)top--;
        while(bottom<shade.length && shade[bottom]<0)bottom++;
        double height=(bottom-top-1)*step;
        return top<0 || bottom==shade.length || height<ink || height>TALLEST*ink?new double[0]:new double[]{(top+1)*step,bottom*step};
    }
    private static boolean within(int[] inside,int row) { return row>=inside[0] && row<inside[1]; }
    private static int source(List<int[]> spans,int rows,double height,double at) {
        if(spans==null)return Math.clamp((int)Math.floor(at/height*rows),0,rows-1);
        int found=-1;
        for(var span:spans)if(at>=span[0] && at<span[1])found=(int)Math.floor(span[2]+(at-span[0])*(span[3]-span[2])/(span[1]-span[0]));
        return found<rows?found:-1;
    }
    static int[] inside(double[] shade,int at) {
        int top=at,bottom=at+1;
        while(top>0 && Math.abs(shade[top-1]-mean(shade,top,Math.min(bottom,top+NEAR)))<EDGE)top--;
        while(bottom<shade.length && Math.abs(shade[bottom]-mean(shade,Math.max(top,bottom-NEAR),bottom))<EDGE)bottom++;
        return new int[]{top,bottom};
    }
    private static double mean(double[] shade,int from,int to) {
        double sum=0;
        for(int row=from;row<to;row++)sum+=shade[row];
        return sum/(to-from);
    }
    private static double[][] brightness(String path) {
        var identifier=Identifier.tryParse("hoi:textures/gui/"+path+".png");
        var resource=identifier==null?java.util.Optional.<net.minecraft.server.packs.resources.Resource>empty():Minecraft.getInstance().getResourceManager().getResource(identifier);
        if(resource.isPresent())try(var input=resource.get().open();var image=com.mojang.blaze3d.platform.NativeImage.read(input)) {
            var rows=new double[image.getHeight()][COLUMNS];
            for(int row=0;row<rows.length;row++)for(int column=0;column<COLUMNS;column++) {
                int from=column*image.getWidth()/COLUMNS,to=Math.max(from+1,(column+1)*image.getWidth()/COLUMNS);
                for(int x=from;x<to;x++) {
                    int color=image.getPixel(x,row),alpha=color>>>24;
                    rows[row][column]+=alpha<128?OUTSIDE:Math.max(color>>16&255,Math.max(color>>8&255,color&255))*alpha/255.0;
                }
                rows[row][column]/=to-from;
            }
            return rows;
        } catch(IOException ignored) { }
        return new double[0][];
    }
}
