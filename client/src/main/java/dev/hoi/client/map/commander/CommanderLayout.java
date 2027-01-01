package dev.hoi.client.map.commander;

import dev.hoi.client.ui.UiUnits;

final class CommanderLayout {
    private CommanderLayout() {}
    record Cell(int x,int y,int width,int height) {}
    record BadgeRow(float first,float step,boolean compressed) {float x(int index){return compressed?first+index*step:(float)Math.ceil(first+index*step);}}
    static BadgeRow navalBadges(UiUnits u,int slots,int width,float lastRight,float normalFirst,double pixelsPerGui){
        float step=u.length(15.5),first=u.length(normalFirst);if(slots<2||first+(slots-1)*step+lastRight+u.length(7.5)<=width)return new BadgeRow(first,step,false);
        double available=(width-u.length(1)-u.length(7.5)-lastRight-u.length(3.5))*pixelsPerGui;long pixels=Math.max(1,Math.round(available/(slots-1)));double remainder=available-pixels*(slots-1);return new BadgeRow((float)((Math.round(u.length(3.5)*pixelsPerGui)+Math.floor(remainder/2))/pixelsPerGui),(float)(pixels/pixelsPerGui),true);
    }
    private static final double[] ARMY_LEFT={6.5,21.5,39,56.5,78,96.5,112,135.5,154,171,193.5,211.5,234.5,252.5,274.5,297};
    private static final double[] ARMY_RIGHT={21,39,56.5,73,94,112,128,152,170.5,187.5,210,228,251,269,291,313.5};
    private static final int[] ICON_X={14,44,79,114,157,194,225,272,309,343,388,424,470,506,550,595};
    private static final int[] ICON_Y={36,31,32,33,34,32,34,34,32,34,34,34,34,34,33,34};
    static float iconX(UiUnits units,int index){return units.length(ICON_X[index]*.5);}
    static float iconY(UiUnits units,int index){return units.length(ICON_Y[index]*.5);}
    static Cell armyCell(UiUnits units,int x,int y,int index){int left=x+units.size(ARMY_LEFT[index]),right=x+units.size(ARMY_RIGHT[index]);return new Cell(left,y+units.size(16),right-left,units.size(17));}
    static UiUnits units(int width,int height){return new UiUnits(width,height,1);}
    record Rows(int perRow,int count,boolean trailing) {
        int slots(){return count+(trailing?2:1);}
        int size(){return Math.ceilDiv(slots(),perRow);}
        int row(int slot){return slot/perRow;}
        int first(int row){return Math.clamp(row*perRow-1,0,count);}
        int end(int row){return Math.min(count,(row+1)*perRow-1);}
        int[] lefts(int[] offsets,int slot,int margin,int screen){
            int rows=size(),widest=0;var widths=new int[rows];
            for(int row=0;row<rows;row++){widths[row]=offsets[end(row)]-offsets[first(row)]+(row==0?slot:0)+(trailing&&row==rows-1?slot:0);widest=Math.max(widest,widths[row]);}
            int left=Math.max(margin,(screen-widest)/2);var lefts=new int[rows];java.util.Arrays.fill(lefts,left);lefts[rows-1]=left+(widest-widths[rows-1])/2;return lefts;
        }
    }
    static Rows rows(UiUnits units,int count,boolean trailing){return new Rows(Math.max(3,(units.width()-units.size(100))/units.size(40)),count,trailing);}
    private static int raised;
    static void raise(int height){raised=height;}
    static int cardsBottom(UiUnits units){return units.height();}
    static int commandLeft(UiUnits units,boolean navy){return (units.width()-units.size(navy?266:308))/2;}
    static int commandTop(UiUnits units,boolean navy){return cardsBottom(units)-raised-units.size(122.5)-(navy?units.size(1):0);}
    static int popupBottom(UiUnits units,boolean navy){return commandTop(units,navy)-units.size(navy?4:28);}
}
