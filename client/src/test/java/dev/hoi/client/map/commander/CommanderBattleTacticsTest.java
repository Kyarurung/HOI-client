package dev.hoi.client.map.commander;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CommanderBattleTacticsTest {
    private static final String ZERO = "§e0%§r";
    @Test void theListChanceRoundsTheEngineFixedPointValueToAWholePercent() {
        assertEquals(24, CommanderBattleTactics.percent(.2397));
        assertEquals(28, CommanderBattleTactics.percent(.28089));
        assertEquals(1, CommanderBattleTactics.percent(.005));
        assertEquals(0, CommanderBattleTactics.percent(.00499));
        assertEquals(0, CommanderBattleTactics.percent(0));
        assertEquals(100, CommanderBattleTactics.percent(1));
    }
    private static List<Boolean> slot(String width, String organization) {
        var effects = List.of("§c-25%§r", "§a-10%§r", width, ZERO, organization, ZERO);
        for (int i : new int[]{0, 1, 3, 5}) assertTrue(CommanderBattleTactics.shown(effects, i));
        return List.of(CommanderBattleTactics.shown(effects, 2), CommanderBattleTactics.shown(effects, 4));
    }
    @Test void theSharedWidthAndAttackerOrganisationSlotDrawsOneReadableValue() {
        assertEquals(List.of(true, false), slot("§e-25%§r", ZERO));
        assertEquals(List.of(true, false), slot(ZERO, ZERO));
        assertEquals(List.of(false, true), slot(ZERO, "§a+5%§r"));
        assertEquals(List.of(true, true), slot("§e+50%§r", "§a+5%§r"));
        assertTrue(CommanderBattleTactics.shown(List.of(ZERO, ZERO, ZERO, ZERO), 2));
    }
}
