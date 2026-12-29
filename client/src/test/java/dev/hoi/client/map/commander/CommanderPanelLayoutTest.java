package dev.hoi.client.map.commander;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CommanderPanelLayoutTest {
    private static float[] widths(int count,float width){var widths=new float[count];Arrays.fill(widths,width);return widths;}
    @Test void summaryStartsAtTheSourceColumnWithTheSourceSpacing(){
        assertArrayEquals(new float[0],CommanderPanels.summaryCenters(new float[0]));
        assertArrayEquals(new float[]{94.5f},CommanderPanels.summaryCenters(widths(1,7)));
        assertArrayEquals(new float[]{94.5f,125.5f,156.5f},CommanderPanels.summaryCenters(widths(3,7)),.001f);
        assertArrayEquals(new float[]{94.5f,125.5f,156.5f,187.5f,218.5f,249.5f},CommanderPanels.summaryCenters(widths(6,14)),.001f);
    }
    @Test void crowdedSummaryKeepsTheSourceRunLength(){
        for(int count:new int[]{7,8,9}){
            var centers=CommanderPanels.summaryCenters(widths(count,7));
            assertEquals(255.5f,centers[count-1],.01f);
            for(int n=1;n<count;n++)assertEquals(161f/(count-1),centers[n]-centers[n-1],.01f);
        }
    }
    @Test void wideNumbersNeverOverlapAndOnlyTheirOwnGapsGrow(){
        var mixed=new float[]{40,40,7,7,7,7,7,7};var centers=CommanderPanels.summaryCenters(mixed);
        assertEquals(255.5f,centers[7],.01f);
        assertEquals(45,centers[1]-centers[0],.01f);
        for(int n=1;n<mixed.length;n++)assertTrue(centers[n]-centers[n-1]>=(mixed[n]+mixed[n-1])/2+4.99f);
        var wide=CommanderPanels.summaryCenters(widths(8,30));
        for(int n=1;n<8;n++)assertEquals(35,wide[n]-wide[n-1],.01f);
    }
    @Test void tenTypesWithTwoDigitCountsKeepTheSourceWidth(){
        var centers=CommanderPanels.summaryCenters(new float[]{22,22,10,10,10,10,10,10,10,10});
        assertEquals(255.5f,centers[9],.01f);
        for(int n=1;n<10;n++)assertTrue(centers[n]-centers[n-1]>=(n==1?27:n==2?21:15)-.01f);
    }
    @Test void volunteerRowsKeepElevenTypesInsideTheirOwnSourceWidth(){
        assertArrayEquals(new float[]{299.5f,330.5f,361.5f},CommanderPanels.summaryCenters(new float[]{22,10,10},299.5f,171),.001f);
        var centers=CommanderPanels.summaryCenters(widths(11,10),299.5f,171);
        assertEquals(470.5f,centers[10],.01f);
        for(int n=1;n<11;n++)assertTrue(centers[n]-centers[n-1]>=15);
    }
    private static void assertHullCells(int[] lefts,float[] widths){for(int n=0;n<widths.length;n++)assertTrue(lefts[n+1]-lefts[n]>=28+widths[n],n+" "+Arrays.toString(lefts));}
    @Test void hullsKeepTheSourceSpacingWhileTheirCountsFit(){
        assertArrayEquals(new int[]{75},CommanderPanels.hullLefts(new float[0],75,443));
        assertArrayEquals(new int[]{75,121},CommanderPanels.hullLefts(widths(1,10),75,443));
        assertArrayEquals(new int[]{75,121,167,213,259,305,351,397},CommanderPanels.hullLefts(widths(7,10),75,443));
        assertArrayEquals(new int[]{10,56,102,148},CommanderPanels.hullLefts(widths(3,10),10,445));
    }
    @Test void twoDigitHullCountsAreNeverCutInTheHeaderOrTheRows(){
        for(int[] row:new int[][]{{75,443},{10,445}}){
            var widths=widths(7,22);var lefts=CommanderPanels.hullLefts(widths,row[0],row[1]);assertHullCells(lefts,widths);
            assertTrue(lefts[6]+34+22<=row[1],Arrays.toString(lefts));
            var mixed=new float[]{22,10,10,22,22,10,22};lefts=CommanderPanels.hullLefts(mixed,row[0],row[1]);assertHullCells(lefts,mixed);
            assertTrue(lefts[6]+34+22<=row[1],Arrays.toString(lefts));
        }
    }
    @Test void threeDigitHullCountsStayWholeAndOnlyTakeTheRoomTheyNeed(){
        var widths=widths(6,34);var lefts=CommanderPanels.hullLefts(widths,10,445);assertHullCells(lefts,widths);
        assertTrue(lefts[5]+34+34<=445,Arrays.toString(lefts));
        var one=new float[]{10,34,10};lefts=CommanderPanels.hullLefts(one,75,443);assertHullCells(lefts,one);
        assertEquals(46,lefts[1]-lefts[0]);assertEquals(63,lefts[2]-lefts[1]);
    }
    @Test void typeIsMarkedOnlyWhenEveryDivisionOfItIsSelected(){
        var divisions=List.of("a1","a2");
        assertTrue(CommanderPanels.summarySelected(divisions,Set.of("unit/a1","unit/a2","unit/b1")));
        assertFalse(CommanderPanels.summarySelected(divisions,Set.of("unit/a1","unit/b1")));
        assertFalse(CommanderPanels.summarySelected(divisions,Set.of()));
    }
    @Test void stretchedFramesCoverTheirLengthOnce(){
        for(int length:new int[]{1,33,64,127,128,129,190,316,1050}){
            int at=0;
            for(int[] tile:CommanderPanels.sourceTiles(length)){assertEquals(at,tile[0]);assertTrue(tile[1]>=0&&tile[1]+tile[2]<=190);at+=tile[2];}
            assertEquals(length,at);
        }
    }
}
