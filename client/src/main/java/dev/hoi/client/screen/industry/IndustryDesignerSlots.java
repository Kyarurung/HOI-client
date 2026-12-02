package dev.hoi.client.screen.industry;

import dev.hoi.protocol.industry.IndustryView;

final class IndustryDesignerSlots {
    private IndustryDesignerSlots() {}
    static String mode(IndustryView.Template t,int slot,boolean control,boolean shift) {
        int column=slot/5,row=slot%5,size=t.columnSize(column);
        if(row<size)return shift&&!control?"REMOVE":control&&!shift&&row==0?"REMOVE_REGIMENT":"";
        if(row>0)return control==shift?"":control?"FILL_ABOVE":"COPY_ABOVE";
        if(control&&!shift)return "FILL_PICK";
        return shift&&column>0&&!t.lineUnit((column-1)*5).isEmpty()?control?"FILL_LEFT":"COPY_LEFT":"";
    }
    static boolean keepsBattalion(IndustryView.Template t,int slot,String mode) {
        return switch(mode) {case "REMOVE" -> t.line().size()>1;case "REMOVE_REGIMENT" -> t.line().size()>t.columnSize(slot/5);default -> true;};
    }
}
