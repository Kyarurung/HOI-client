package dev.hoi.client.map;

import dev.hoi.protocol.map.MapFogPayloads.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapFogSightTest {
    private static Ground ground(int width,int depth,int[] regions,List<Integer> reliefs) {
        var runs=new ArrayList<Run>();
        for(int cell=0,start=0;cell<=regions.length;cell++)if(cell==regions.length||regions[cell]!=regions[start]){runs.add(new Run(regions[start],cell-start));start=cell;}
        return new Ground(width,depth,66,reliefs,runs);
    }
    private static int[] seen(int width,int depth,int[] regions,List<Integer> reliefs,int[] values,int[] countries) {
        var sizes=new int[8];for(int region:regions)sizes[countries[region]]++;var colors=new int[regions.length];
        for(int cell=0;cell<regions.length;cell++) {
            int x=cell%width,z=cell/width,region=regions[cell],sum=0;double nearest=Double.MAX_VALUE;
            for(int other=0;other<regions.length;other++)if(countries[regions[other]]!=countries[region])nearest=Math.min(nearest,Math.hypot(Math.max(0,Math.abs(other%width-x)*4-2),Math.max(0,Math.abs(other/width-z)*4-2)));
            for(int row=4*z-1;row<4*z+5;row++)for(int column=4*x-1;column<4*x+5;column++)sum+=values[regions[Math.clamp(row>>2,0,depth-1)*width+Math.clamp(column>>2,0,width-1)]];
            double band=5+(Math.clamp(sizes[countries[region]]*16.,300,9000)-300)/8700*20,strength=nearest<=2?255-Math.floor(nearest):255-Math.floor((nearest-2)/band*255)-2;
            colors[cell]=0xFF000000|Math.round(255-sum/36f)<<16|(region==0?0:reliefs.get(region-1)+1)<<8|(region==0?255:(int)Math.clamp(strength-8,0,255));
        }
        return colors;
    }
    @Test void everyCellMatchesTheOriginalFormulasAfterEveryChange() {
        var random=new Random(12);
        for(int round=0;round<6;round++) {
            int width=29+random.nextInt(8),depth=23+random.nextInt(8),count=12;var regions=new int[width*depth];int reach=round<3?5:40;
            var middles=IntStream.range(0,count*2).map(i->random.nextInt(i%2==0?width:depth)).toArray();
            for(int cell=0;cell<regions.length;cell++){int x=cell%width,z=cell/width,best=0,near=reach*reach;for(int i=0;i<count;i++){int far=(int)(Math.pow(x-middles[2*i],2)+Math.pow(z-middles[2*i+1],2));if(far<near){near=far;best=i+1;}}regions[cell]=best;}
            var reliefs=IntStream.range(0,count).mapToObj(i->i%3).toList();var values=new int[count+1];var countries=new int[count+1];values[0]=255;
            var sight=new MapFogSight(ground(width,depth,regions,reliefs));
            for(int step=0;step<12;step++) {
                var changes=new ArrayList<Change>();
                for(int region=1;region<=count;region++)if(step==0||random.nextInt(5)==0){values[region]=random.nextInt(256);countries[region]=1+random.nextInt(step<8?3:1);changes.add(new Change(region,values[region],countries[region]));}
                if(!changes.isEmpty())sight.accept(new Sight(changes));
                assertArrayEquals(seen(width,depth,regions,reliefs,values,countries),sight.colors(),"round "+round+" step "+step);
            }
        }
    }
    @Test void aLandWithoutBordersHasNoBand() {
        var sight=new MapFogSight(ground(40,40,IntStream.range(0,1600).map(i->1).toArray(),List.of(2)));sight.accept(new Sight(List.of(new Change(1,0,7))));
        for(int color:sight.colors())assertEquals(0xFFFF0300,color);
        sight.accept(new Sight(List.of(new Change(1,255,7))));for(int color:sight.colors())assertEquals(0xFF000300,color);
    }
    @Test void aRegionOutsideTheGroundChangesNothing() {
        var sight=new MapFogSight(ground(4,2,new int[]{0,0,1,1,0,0,1,1},List.of(0)));sight.accept(new Sight(List.of(new Change(1,40,3))));var before=sight.colors();
        assertThrows(IllegalArgumentException.class,()->sight.accept(new Sight(List.of(new Change(1,255,3),new Change(2,0,3)))));assertArrayEquals(before,sight.colors());
    }
}
