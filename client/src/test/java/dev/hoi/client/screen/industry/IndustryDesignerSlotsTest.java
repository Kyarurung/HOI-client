package dev.hoi.client.screen.industry;

import dev.hoi.protocol.industry.IndustryView;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IndustryDesignerSlotsTest {
    private static IndustryView.Template template(List<String> line,List<Integer> columns) {
        return new IndustryView.Template("draft","편제",line,List.of(),List.of(),Map.of(),0,0,columns,Map.of());
    }
    @Test void emptySlotsFollowTheOriginalDesignerModifiers() {
        var t=template(List.of("INFANTRY","ARTILLERY"),List.of(2,0,0,0,0));
        assertEquals("",IndustryDesignerSlots.mode(t,2,false,false));
        assertEquals("COPY_ABOVE",IndustryDesignerSlots.mode(t,2,false,true));
        assertEquals("FILL_ABOVE",IndustryDesignerSlots.mode(t,2,true,false));
        assertEquals("",IndustryDesignerSlots.mode(t,2,true,true));
        assertEquals("",IndustryDesignerSlots.mode(t,5,false,false));
        assertEquals("FILL_PICK",IndustryDesignerSlots.mode(t,5,true,false));
        assertEquals("COPY_LEFT",IndustryDesignerSlots.mode(t,5,false,true));
        assertEquals("FILL_LEFT",IndustryDesignerSlots.mode(t,5,true,true));
        var first=template(List.of(),List.of(0,0,0,0,0));
        assertEquals("FILL_PICK",IndustryDesignerSlots.mode(first,0,true,false));
        assertEquals("",IndustryDesignerSlots.mode(first,0,false,true));
        assertEquals("",IndustryDesignerSlots.mode(first,0,true,true));
    }
    @Test void filledSlotsChangeRemoveOrClearTheRegimentFromItsFirstSlot() {
        var t=template(List.of("INFANTRY","ARTILLERY","INFANTRY"),List.of(2,1,0,0,0));
        assertEquals("",IndustryDesignerSlots.mode(t,1,false,false));
        assertEquals("REMOVE",IndustryDesignerSlots.mode(t,1,false,true));
        assertEquals("REMOVE_REGIMENT",IndustryDesignerSlots.mode(t,0,true,false));
        assertEquals("",IndustryDesignerSlots.mode(t,1,true,false));
        assertEquals("",IndustryDesignerSlots.mode(t,0,true,true));
        assertTrue(IndustryDesignerSlots.keepsBattalion(t,0,"REMOVE_REGIMENT"));
        var single=template(List.of("INFANTRY"),List.of(1,0,0,0,0));
        assertFalse(IndustryDesignerSlots.keepsBattalion(single,0,"REMOVE"));
        assertFalse(IndustryDesignerSlots.keepsBattalion(single,0,"REMOVE_REGIMENT"));
        assertTrue(IndustryDesignerSlots.keepsBattalion(single,1,"COPY_ABOVE"));
    }
}
