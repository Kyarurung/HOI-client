package dev.hoi.client.screen.industry;

import dev.hoi.protocol.industry.IndustryView;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IndustryLogisticsRowsTest {
    @Test void stockKeepsOneDecimalFromAThousandAndNeverRoundsUp() {
        assertEquals("+17.9K", IndustryLogisticsRows.signedStock(17999));
        assertEquals("+9.9K", IndustryLogisticsRows.signedStock(9950));
        assertEquals("+999.9K", IndustryLogisticsRows.signedStock(999999));
        assertEquals("-3.3M", IndustryLogisticsRows.signedStock(-3300000));
        assertEquals("+999", IndustryLogisticsRows.signedStock(999));
    }
    @Test void onlyAcquiredFamiliesAppearWithLatestResearchedImageAndCombinedAmounts() {
        var old = equipment("old", true, 20, "new", "rifles");
        var current = equipment("new", true, 0, "", "rifles");
        var future = equipment("future", false, 5, "", "rifles");
        var hidden = equipment("hidden", false, 0, "", "other");
        var imported = equipment("imported", false, 7, "", "foreign");
        var legacy = equipment("legacy", true, 0, null, null);
        var input = List.of(future, hidden, old, current, imported, legacy);
        var lines = List.of(new IndustryView.Line("line", old.id(), 1, 1, 1, 3.5, 0, 0));
        var rows = IndustryLogisticsRows.create(input, lines, "all");
        assertEquals(1, rows.size());
        var rifles = rows.getFirst();
        assertEquals("image/new", rifles.representative().texture());
        assertEquals(25, rifles.stockpile());
        assertEquals(3.5, rifles.daily());
        assertEquals(List.of(future, old, current), rifles.models());
        assertTrue(IndustryLogisticsRows.create(input, lines, "navy").isEmpty());
        assertEquals(20, old.stockpile(), "Grouping does not convert existing stock");
    }
    @Test void unacquiredFamilyWithOnlyDemandRemainsHidden() {
        var demand = new IndustryView.Equipment("old", "Old model", "image/old", "infantry", false, false, 1, 1,
                Map.of(), 0, 0, 0, 30, "", "rifles", "보병 장비");
        var rows = IndustryLogisticsRows.create(List.of(demand), List.of(), "all");
        assertTrue(rows.isEmpty());
    }
    @Test void inStockSubtractsRequestsAndDailyNeedDrivesBalanceBarAndMarker() {
        var old = new IndustryView.Equipment("old", "old", "image/old", "infantry", false, false, 1, 1,
                Map.of(), 10, 0, 0, 0, "new", "rifles", "보병 장비", 60L);
        var modern = new IndustryView.Equipment("new", "new", "image/new", "infantry", false, true, 1, 1,
                Map.of(), 20, 0, 0, 0, "", "rifles", "보병 장비", 0L);
        var idle = IndustryLogisticsRows.create(List.of(old, modern), List.of(), "all").getFirst();
        assertEquals(60, idle.demand());
        assertEquals(-30, idle.inStock());
        assertEquals("-30", IndustryLogisticsRows.signedStock(idle.inStock()));
        assertEquals(0, idle.coverage());
        assertEquals(0, idle.marker());
        assertEquals("0.0", IndustryLogisticsRows.signedAmount(idle.balance()));
        var line = new IndustryView.Line("line", "new", 1, 1, 1, 10, 0, 0);
        var ledger = new IndustryView.EquipmentLedger("old", 2.5, 30, 100, List.of(-30L), List.of());
        var producing = IndustryLogisticsRows.create(List.of(old, modern), List.of(line), "all", List.of(ledger)).getFirst();
        assertEquals(2.5, producing.need());
        assertEquals("+7.5", IndustryLogisticsRows.signedAmount(producing.balance()));
        assertEquals(0, IndustryLogisticsRows.create(List.of(old, modern), List.of(line), "all", List.of(new IndustryView.EquipmentLedger("old", 10 + 1e-9, 30, 100, List.of(-30L), List.of()))).getFirst().balance(), "Rounding noise is no difference");
        assertEquals(1, producing.coverage());
        assertEquals(IndustryLogisticsRows.SURPLUS_SHIFT * (2.5 - 10) / 12.5, producing.marker(), 1e-9);
        var consuming = IndustryLogisticsRows.create(List.of(old, modern), List.of(), "all", List.of(ledger)).getFirst();
        assertEquals(0, consuming.coverage());
        assertEquals(IndustryLogisticsRows.BAR, consuming.marker());
        assertEquals("-2.5", IndustryLogisticsRows.signedAmount(consuming.balance()));
        var partial = IndustryLogisticsRows.create(List.of(old, modern), List.of(new IndustryView.Line("line", "new", 1, 1, 1, 1, 0, 0)), "all", List.of(ledger)).getFirst();
        assertEquals(.4, partial.coverage(), 1e-9);
        assertEquals(IndustryLogisticsRows.BAR * 1.5 / 3.5, partial.marker(), 1e-9);
        assertEquals(10, IndustryLogisticsRows.create(List.of(equipment("legacy", true, 10, "", "rifles")), List.of(), "all").getFirst().inStock());
        var covered = IndustryLogisticsRows.create(List.of(modern), List.of(), "all").getFirst();
        assertEquals(20, covered.inStock());
        assertEquals("+20", IndustryLogisticsRows.signedStock(covered.inStock()));
    }
    @Test void productionAndNeedsKeepOneDecimalBelowTenThousand() {
        String decision = "사용자 결정 2026-09-12, 원본(정수 K)과 일부러 다름";
        assertEquals("1K", IndustryLogisticsRows.amount(1000), decision);
        assertEquals("1K", IndustryLogisticsRows.amount(1099.9), decision);
        assertEquals("1.1K", IndustryLogisticsRows.amount(1100), decision);
        assertEquals("1.2K", IndustryLogisticsRows.amount(1234), decision);
        assertEquals("9.9K", IndustryLogisticsRows.amount(9999.9), decision);
        assertEquals("10K", IndustryLogisticsRows.amount(10900), decision);
    }
    @Test void numberFormatsFollowTheOriginalLogisticsColumns() {
        assertEquals("0.0", IndustryLogisticsRows.amount(0));
        assertEquals("9.3", IndustryLogisticsRows.amount(9.3));
        assertEquals("9.3", IndustryLogisticsRows.amount(9.36));
        assertEquals("12.4", IndustryLogisticsRows.amount(12.4));
        assertEquals("99.9", IndustryLogisticsRows.amount(99.99));
        assertEquals("100", IndustryLogisticsRows.amount(100));
        assertEquals("999", IndustryLogisticsRows.amount(999.9));
        assertEquals("+8.1", IndustryLogisticsRows.signedAmount(8.1));
        assertEquals("-0.2", IndustryLogisticsRows.signedAmount(-.2));
        assertEquals("-0.0", IndustryLogisticsRows.signedAmount(-.01));
        assertEquals("+0.0", IndustryLogisticsRows.signedAmount(.01));
        assertEquals("0.0", IndustryLogisticsRows.signedAmount(0));
        assertEquals("-14.6", IndustryLogisticsRows.signedAmount(-14.68));
        assertEquals("-850.0", IndustryLogisticsRows.signedAmount(-850));
        assertEquals("-14.6K", IndustryLogisticsRows.signedAmount(-14680));
        assertEquals("-1.9K", IndustryLogisticsRows.signedStock(-1900));
        assertEquals("+927", IndustryLogisticsRows.signedStock(927));
        assertEquals("0", IndustryLogisticsRows.signedStock(0));
    }
    @Test void acquisitionHistoryKeepsAnExhaustedFamilyVisibleButAnEmptyLineDoesNot() {
        var never = equipment("new", true, 0, "", "rifles");
        var line = new IndustryView.Line("line", "new", 1, 1, 1, 10, 0, 0);
        assertTrue(IndustryLogisticsRows.create(List.of(never),List.of(line),"all").isEmpty());
        var acquired = new IndustryView.Equipment("old","old","image/old","infantry",false,false,1,1,
                Map.of(),0,0,0,0,"new","rifles","보병 장비",0L,true);
        var rows = IndustryLogisticsRows.create(List.of(acquired,never),List.of(line),"all");
        assertEquals(1,rows.size());
        assertEquals("image/new",rows.getFirst().representative().texture());
        assertEquals(0,rows.getFirst().stockpile());
    }
    @Test void combatShipRowsStayHiddenWhileSupplyLandAndAirQuantitiesArePreserved() {
        var convoy = branchEquipment("convoy", "navy", true, "convoy", 580, 20, 0, 30);
        var harbor = branchEquipment("harbor", "navy", true, "floating_harbor_equipment", 3, 1, 0, 2);
        var train = branchEquipment("train", "infantry", false, "train", 200, 0, 0, 0);
        var truck = branchEquipment("truck", "infantry", false, "truck", 1500, 10, 90, 360);
        var rifle = branchEquipment("rifle", "infantry", false, "infantry", 100, 5, 25, 80);
        var plane = branchEquipment("plane", "air", false, "naval_bomber", 50, 0, 100, 20);
        var input = new ArrayList<>(List.of(convoy, harbor, train, truck, rifle, plane));
        for (String family : List.of("destroyer", "light_cruiser", "heavy_cruiser", "battlecruiser", "battleship", "carrier", "submarine"))
            input.add(branchEquipment("custom/" + family, "navy", true, family, 12, 3, 7, 4));
        var snapshot = List.copyOf(input);
        var lines = List.of(new IndustryView.Line("convoy-line", "convoy", 2, 2, .5, 1.25, 0, 0),
                new IndustryView.Line("ship-line", "custom/destroyer", 3, 3, .7, 5, 0, 0));
        var rows = IndustryLogisticsRows.create(snapshot, lines, "all");
        assertEquals(List.of("convoy", "harbor", "train", "truck", "rifle", "plane"), rows.stream().map(r -> r.representative().id()).toList());
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i); var item = snapshot.get(i);
            assertEquals(item.stockpile(), row.stockpile());
            assertEquals(item.reserved(), row.reserved());
            assertEquals(item.deployed(), row.deployed());
            assertEquals((long) item.demand(), row.demand());
            assertEquals(item.stockpile() - item.demand(), row.inStock());
        }
        assertEquals(1.25, rows.getFirst().daily());
        assertEquals(List.of("convoy", "harbor"), IndustryLogisticsRows.create(snapshot, lines, "navy").stream().map(r -> r.representative().id()).toList());
        assertEquals(List.of(plane), IndustryLogisticsRows.create(snapshot, lines, "air").getFirst().models());
        assertEquals(input, snapshot);
        assertEquals(12, snapshot.get(6).stockpile());
        assertEquals(7, snapshot.get(6).deployed());
        assertEquals(2, lines.size());
    }
    @Test void unknownNavalFamiliesAndLegacyMissingFamiliesAreNotGuessedFromNames() {
        var legacy = branchEquipment("legacy", "navy", true, null, 10, 0, 0, 0);
        var unknown = branchEquipment("destroyer", "navy", true, "unknown_support", 5, 0, 0, 0);
        assertEquals(List.of(legacy, unknown), IndustryLogisticsRows.create(List.of(legacy, unknown), List.of(), "all")
                .stream().map(IndustryLogisticsRows.IndustryLogisticsRow::representative).toList());
    }
    private static IndustryView.Equipment branchEquipment(String id, String group, boolean naval, String family, long stock, long reserved, long deployed, long demand) {
        return new IndustryView.Equipment(id, id, "image/" + id, group, naval, true, 1, 10,
                Map.of(), stock, reserved, deployed, 0, "", family, id, demand, true);
    }
    private static IndustryView.Equipment equipment(String id, boolean unlocked, long stock, String replacement, String family) {
        return new IndustryView.Equipment(id, id, "image/" + id, "infantry", false, unlocked, 1, 1,
                Map.of(), stock, 0, 0, 0, replacement, family);
    }
}
