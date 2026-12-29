package dev.hoi.client.screen.agency;

import dev.hoi.protocol.agency.AgencyView;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AgencyOperationRowTest {
    @Test void buttonsFollowTheOriginalStates() {
        String button = "agency/operations/gfx_launch_operation_button_anim/frame_";
        assertEquals(button + 0, AgencyOperationRow.buttonFrame(""));
        assertEquals(List.of(button + 0, button + 1, button + 1, button + 1), AgencyView.Operation.STAGES.stream().map(AgencyOperationRow::buttonFrame).toList());
        assertFalse(AgencyOperationRow.moving(""));
        assertEquals(List.of(true, false, true, false), AgencyView.Operation.STAGES.stream().map(AgencyOperationRow::moving).toList());
    }
}
