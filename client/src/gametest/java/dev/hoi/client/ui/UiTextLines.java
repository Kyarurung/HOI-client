package dev.hoi.client.ui;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

public final class UiTextLines {
    private UiTextLines() {}
    public static void separated(Path screenshot,double left,double top,double right,double bottom,int light,int lines) {
        var rows=rows(screenshot,left,top,right,bottom,light);
        if(rows.size()!=lines || java.util.stream.IntStream.range(1,lines).anyMatch(i->rows.get(i)[0]-rows.get(i-1)[1]<2) || rows.stream().anyMatch(row->row[1]-row[0]<5))throw new AssertionError(lines+" text lines must stay apart in "+screenshot.getFileName()+": "+rows.stream().map(java.util.Arrays::toString).toList());
    }
    public static void scrolled(Path rest,Path later,double left,double top,double right,double bottom,int light,int lines) {
        separated(rest,left,top,right,bottom,light,lines);
        separated(later,left,top,right,bottom,light,lines);
        try {
            var before=ImageIO.read(rest.toFile());var after=ImageIO.read(later.toFile());
            for(int y=(int)Math.round(top);y<bottom;y++)for(int x=(int)Math.round(left);x<right;x++)if(before.getRGB(x,y)!=after.getRGB(x,y))return;
        } catch(IOException error) {throw new java.io.UncheckedIOException(error);}
        throw new AssertionError("A name wider than its cell must scroll on one line: "+later.getFileName());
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
