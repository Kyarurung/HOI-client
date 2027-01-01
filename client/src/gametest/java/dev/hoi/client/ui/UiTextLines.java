package dev.hoi.client.ui;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public final class UiTextLines {
    private UiTextLines() {}
    public static void separated(Path screenshot,double left,double top,double right,double bottom,int light,int lines) {
        var rows=rows(screenshot,left,top,right,bottom,light);
        if(rows.size()!=lines || java.util.stream.IntStream.range(1,lines).anyMatch(i->rows.get(i)[0]-rows.get(i-1)[1]<2) || rows.stream().anyMatch(row->row[1]-row[0]<5))throw new AssertionError(lines+" text lines must stay apart in "+screenshot.getFileName()+": "+rows.stream().map(java.util.Arrays::toString).toList());
    }
    public static void scrolled(Path rest,Path later,double left,double top,double right,double bottom,int light,int lines) {
        separated(rest,left,top,right,bottom,light,lines);
        separated(later,left,top,right,bottom,light,lines);
        if(!differs(rest,later,left,top,right,bottom))throw new AssertionError("A name wider than its cell must scroll on one line: "+later.getFileName());
    }
    public static Path flows(ClientGameTestContext context,Path rest,String name,double left,double top,double right,double bottom) {
        context.runOnClient(client->UiText.holdMarquee(false));context.waitTicks(30);
        var later=context.takeScreenshot(name);
        context.runOnClient(client->UiText.holdMarquee(true));
        if(!differs(rest,later,left,top,right,bottom))throw new AssertionError("Text wider than its cell must flow inside it: "+name);
        return later;
    }
    public static void fits(ClientGameTestContext context,Path rest,String name,double left,double top,double right,double bottom) {
        context.runOnClient(client->UiText.holdMarquee(false));context.waitTicks(30);
        var later=context.takeScreenshot(name);
        context.runOnClient(client->UiText.holdMarquee(true));
        still(rest,later,left,top,right,bottom);
    }
    public static void still(Path rest,Path later,double left,double top,double right,double bottom) {
        if(differs(rest,later,left,top,right,bottom))throw new AssertionError("Nothing may move beside the flowing text: "+later.getFileName());
    }
    private static boolean differs(Path rest,Path later,double left,double top,double right,double bottom) {
        try {
            var before=ImageIO.read(rest.toFile());var after=ImageIO.read(later.toFile());
            for(int y=(int)Math.round(top);y<bottom;y++)for(int x=(int)Math.round(left);x<right;x++)if(before.getRGB(x,y)!=after.getRGB(x,y))return true;
            return false;
        } catch(IOException error) {throw new java.io.UncheckedIOException(error);}
    }
    public static boolean[] columns(Path screenshot,double left,double top,double right,double bottom,int light) {
        try {
            var image=ImageIO.read(screenshot.toFile());int first=(int)Math.round(left);
            var columns=new boolean[(int)Math.round(right)-first];
            for(int x=0;x<columns.length;x++)for(int y=(int)Math.round(top);y<bottom;y++) {
                int color=image.getRGB(first+x,y);
                columns[x]|=Math.min(color>>16&255,Math.min(color>>8&255,color&255))>=light;
            }
            return columns;
        } catch(IOException error) {throw new java.io.UncheckedIOException(error);}
    }
    public static List<int[]> rows(Path screenshot,double left,double top,double right,double bottom,int light) {
        try {
            var image=ImageIO.read(screenshot.toFile());
            var rows=new ArrayList<int[]>();
            for(int y=(int)Math.round(top);y<bottom;y++) {
                boolean ink=false;
                for(int x=(int)Math.round(left);x<right && !ink;x++) {
                    int color=image.getRGB(x,y);
                    ink=Math.min(color>>16&255,Math.min(color>>8&255,color&255))>=light;
                }
                if(!ink)continue;
                if(!rows.isEmpty() && rows.getLast()[1]==y-1)rows.getLast()[1]=y;else rows.add(new int[]{y,y});
            }
            return rows;
        } catch(IOException error) {throw new java.io.UncheckedIOException(error);}
    }
}
