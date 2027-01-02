package dev.hoi.client.screen.research;

import dev.hoi.protocol.research.ResearchPayloads;
import dev.hoi.protocol.research.ResearchView;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResearchSourceLayoutTest {
    private List<ResearchView.Tech> catalog() throws Exception {
        try (var in = getClass().getResourceAsStream("/tfr-research-view.json")) {
            return new ResearchPayloads.Response(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).view().technologies();
        }
    }
    private ResearchLayout.ResearchNode node(ResearchLayout layout, String id) {
        return layout.nodes().stream().filter(n -> n.tech().source().id().equals(id)).findFirst().orElseThrow();
    }
    private static int headingHeight(String category) {
        return category.equals("ENGINEERING") || category.equals("INDUSTRY") ? 9 : 13;
    }
    @Test void electronicsAndIndustryKeepOriginalHeadingAnchors() throws Exception {
        for (String category : List.of("ENGINEERING", "INDUSTRY")) {
            var layout = ResearchLayout.create(catalog(), category, "");
            var labels = ResearchTreeLabels.create(layout, String::length, String::length, 9);
            for (var anchor : ResearchSourceLayout.headings(layout)) {
                var actual = labels.stream().filter(l -> !l.year() && l.text().equals(anchor.text())).findFirst().orElseThrow();
                assertEquals(Math.max(2, anchor.x() - anchor.text().length() / 2), actual.x(), category + ": " + anchor.text());
            }
        }
    }
    @Test void yearsStayOnTheirRowsWhenTheWindowIsNarrow() throws Exception {
        for (String category : List.of("ARMOR", "ARTILLERY", "AIR", "ENGINEERING", "INDUSTRY")) for (int viewport : List.of(640, 1280)) {
            var layout = ResearchSourceLayout.fit(ResearchLayout.create(catalog(), category, ""), viewport);
            var years = ResearchTreeLabels.create(layout, text -> text.length() * 6, text -> text.length() * 11, headingHeight(category)).stream().filter(ResearchTreeLabels.ResearchLabel::year).toList();
            assertEquals(ResearchSourceLayout.yearLabels(layout).stream().map(ResearchSourceLayout.ResearchSourceLabel::y).toList(),
                    years.stream().map(ResearchTreeLabels.ResearchLabel::y).toList(), category + " " + viewport);
        }
    }
    @Test void noConnectionRunsThroughAYearOrAHeading() throws Exception {
        for (String category : List.of("INFANTRY", "SUPPORT", "ARMOR", "ARTILLERY", "NAVY", "NAVAL_SUPPORT", "AIR", "ENGINEERING", "INDUSTRY")) for (int viewport : List.of(640, 1280)) {
            var layout = ResearchSourceLayout.fit(ResearchLayout.create(catalog(), category, ""), viewport);
            var crossed = new java.util.TreeSet<String>();
            for (var label : ResearchTreeLabels.create(layout, text -> text.length() * 6, text -> text.chars().map(c -> c < 128 ? 7 : 11).sum(), headingHeight(category)))
                for (var connection : ResearchSourceLayout.connections(layout)) for (var s : connection.segments())
                    if (Math.max(s.x1(), s.x2()) + 3 > label.x() && Math.min(s.x1(), s.x2()) - 3 < label.x() + label.width()
                            && Math.max(s.y1(), s.y2()) + 3 > label.y() && Math.min(s.y1(), s.y2()) - 3 < label.y() + label.height()) crossed.add(label.text());
            assertEquals(java.util.Set.of(), crossed, category + " " + viewport);
        }
    }
    @Test void constructionKeepsItsOwnLaneAndSearchDoesNotReflowTheSource() throws Exception {
        var catalog = catalog();
        var layout = ResearchLayout.create(catalog, "INDUSTRY", "");
        assertEquals(60, layout.nodes().size());
        var construction = node(layout, "construction1");
        var rubber = node(layout, "rubber_processing");
        assertEquals(construction.tech().source().x(), rubber.tech().source().x());
        assertEquals(construction.tech().source().y(), rubber.tech().source().y());
        assertTrue(construction.x() < node(layout, "excavation1").x());
        assertTrue(node(layout, "excavation1").x() < node(layout, "oil_processing").x());
        assertEquals(construction.x(), node(layout, "construction9").x());
        assertEquals(node(layout, "concentrated_industry").y(), construction.y());
        var filtered = ResearchLayout.create(catalog, "INDUSTRY", "construction1");
        assertEquals(construction, filtered.nodes().getFirst());
        assertEquals(layout.width(), filtered.width());
        assertEquals(layout.height(), filtered.height());
    }
    @Test void allReferenceCardsRemainDistinctAndConnectionsDoNotCutThroughCards() throws Exception {
        var catalog = catalog();
        for (var category : List.of("INFANTRY", "SUPPORT", "ARMOR", "ARTILLERY", "NAVY", "NAVAL_SUPPORT", "AIR", "ENGINEERING", "INDUSTRY")) for (int viewport : List.of(407, 780, 1100, 1260)) {
            var layout = ResearchSourceLayout.fit(ResearchLayout.create(catalog, category, ""), viewport);
            assertTrue(ResearchSourceLayout.applies(layout));
            double margin = 7 * .3125 * ResearchSourceLayout.scale(layout);
            assertEquals(catalog.stream().filter(t -> t.source().parentTechnology().isEmpty() && ResearchLayout.category(t).equals(category)).count() + (category.equals("SUPPORT") ? 1 : 0), layout.nodes().size());
            for (var a : layout.nodes()) {
                assertNotNull(ResearchSourceLayout.position(a.tech()), a.tech().id());
                assertSame(a, layout.at(a.x() + a.width() / 2.0, a.y() + a.height() / 2.0));
                for (var b : layout.nodes()) if (a != b) assertFalse(a.x() + margin < b.x() + b.width() - margin && a.x() + a.width() - margin > b.x() + margin
                        && a.y() + margin < b.y() + b.height() - margin && a.y() + a.height() - margin > b.y() + margin, a.tech().id() + " overlaps " + b.tech().id());
            }
            var ids = layout.nodes().stream().map(n -> n.tech().id()).collect(java.util.stream.Collectors.toSet());
            int expected = layout.nodes().stream().mapToInt(n -> (int)ResearchLayout.parents(n.tech()).stream().filter(ids::contains).count()).sum();
            var connections = ResearchSourceLayout.connections(layout);
            assertEquals(expected, connections.size());
            for (var connection : connections) for (var s : connection.segments()) {
                assertTrue(s.x1() == s.x2() || s.y1() == s.y2());
                for (var n : layout.nodes()) {
                    boolean cuts = s.x1() == s.x2()
                            ? s.x1() > n.x() && s.x1() < n.x() + n.width() && Math.max(s.y1(), s.y2()) > n.y() && Math.min(s.y1(), s.y2()) < n.y() + n.height()
                            : s.y1() > n.y() && s.y1() < n.y() + n.height() && Math.max(s.x1(), s.x2()) > n.x() && Math.min(s.x1(), s.x2()) < n.x() + n.width();
                    assertFalse(cuts, connection.parent().id() + " line cuts " + n.tech().id() + ": " + s);
                }
            }
        }
    }
    @Test void theInnerSupportBoxStaysInsideTheOuterOneLikeTheOriginal() throws Exception {
        assertEquals(List.of(new ResearchSourceLayout.ResearchGroup(90, 250, 419, 172, ""), new ResearchSourceLayout.ResearchGroup(93, 362, 413, 56, "")),
                ResearchSourceLayout.groups(ResearchLayout.create(catalog(), "SUPPORT", "")));
        assertEquals(new ResearchSourceLayout.ResearchGroup(14, 228, 310, 63, ""), ResearchSourceLayout.groups(ResearchLayout.create(catalog(), "AIR", "")).getFirst());
        for (int viewport : new int[]{620, 1260}) {
            var air = ResearchSourceLayout.fit(ResearchLayout.create(catalog(), "AIR", ""), viewport);
            var box = ResearchSourceLayout.groups(air).getFirst();
            var labels = ResearchTreeLabels.create(air, text -> text.length() * 6, text -> text.length() * 11, 13);
            int left = ResearchTreeLabels.clearLeft(box, labels);
            var year = labels.stream().filter(label -> label.year() && label.text().equals("2032")).findFirst().orElseThrow();
            assertTrue(left > year.x() + year.width() - 1, "The box starts right of the year");
            assertTrue(left < air.nodes().stream().mapToInt(ResearchLayout.ResearchNode::x).min().orElseThrow(), "The box still surrounds the cards");
        }
    }
    @Test void theTruckCardStandsInTheInfantryAndTheSupportTreeLikeTheOriginal() throws Exception {
        var support = ResearchLayout.create(catalog(), "SUPPORT", "");
        var truck = node(support, "motorised_infantry"); var above = node(support, "tech_maintenance_company"); var below = node(support, "tech_field_hospital2");
        assertEquals(above.x() + above.width() / 2 + below.x() + below.width() / 2, 2 * (truck.x() + truck.width() / 2), 1);
        assertEquals(above.y() + above.height() / 2 + below.y() + below.height() / 2, 2 * (truck.y() + truck.height() / 2));
        assertTrue(ResearchSourceLayout.connections(support).stream().noneMatch(c -> c.child().equals(truck.tech()) || c.parent().equals(truck.tech())));
        assertEquals(ResearchSourcePlacements.POSITIONS.get("motorised_infantry"), ResearchSourceLayout.position(node(ResearchLayout.create(catalog(), "INFANTRY", ""), "motorised_infantry").tech()));
    }
    @Test void aSmallCardUnderAShipIsJoinedByOneStraightLine() throws Exception {
        for (int viewport : List.of(480, 1280)) {
            var layout = ResearchSourceLayout.fit(ResearchLayout.create(catalog(), "NAVY", ""), viewport);
            for (var pair : Map.of("sonar", "early_ship_hull_light", "basic_submarine_snorkel", "basic_ship_hull_submarine").entrySet()) {
                var child = node(layout, pair.getKey()); var parent = node(layout, pair.getValue());
                var line = ResearchSourceLayout.connections(layout).stream().filter(c -> c.child().equals(child.tech()) && c.parent().equals(parent.tech())).findFirst().orElseThrow().segments();
                assertEquals(List.of(new ResearchSourceLayout.ResearchSegment(child.x() + child.width() / 2, parent.y() + parent.height(), child.x() + child.width() / 2, child.y())), line);
            }
        }
    }
    @Test void everyCardHasTheSizeOfItsOriginalPictureAtTheReferenceScale() throws Exception {
        var catalog = catalog();
        for (var category : List.of("INFANTRY", "SUPPORT", "ARMOR", "ARTILLERY", "NAVY", "NAVAL_SUPPORT", "AIR", "ENGINEERING", "INDUSTRY"))
            for (var node : ResearchSourceLayout.fit(ResearchLayout.create(catalog, category, ""), 1280).nodes()) {
                var art = ResearchCardArt.of(node.tech());
                assertEquals(art.width / 2.0, node.width(), 2, node.tech().id());
                assertEquals(art.height / 2.0, node.height(), 1, node.tech().id());
            }
        var naval = ResearchLayout.create(catalog, "NAVY", "");
        assertSame(ResearchCardArt.NAVAL, ResearchCardArt.of(node(naval, "early_ship_hull_light").tech()));
        assertSame(ResearchCardArt.SMALL, ResearchCardArt.of(node(ResearchLayout.create(catalog, "NAVAL_SUPPORT", ""), "mtg_landing_craft").tech()));
        assertSame(ResearchCardArt.WIDE, ResearchCardArt.of(node(ResearchLayout.create(catalog, "INFANTRY", ""), "infantry_weapons1").tech()));
    }
    @Test void armorUsesSideConnectionsAndSeparateHullAndAmmunitionTimelines() throws Exception {
        var layout = ResearchLayout.create(catalog(), "ARMOR", "");
        var hull = node(layout, "gwtank_chassis");
        var module = node(layout, "legacy_armor_designs");
        assertTrue(module.x() < hull.x());
        assertEquals(module.y() + module.height() / 2, hull.y() + hull.height() / 2);
        assertTrue(hull.width() > module.width());
        assertTrue(ResearchSourceLayout.iconOnly(module.tech()));
        var sameRow = ResearchSourceLayout.connections(layout).stream().filter(c -> c.parent().equals(hull.tech()))
                .filter(c -> c.segments().size() == 1 && c.segments().getFirst().y1() == c.segments().getFirst().y2()).toList();
        assertEquals(1, sameRow.size());
        var labels = ResearchSourceLayout.yearLabels(layout);
        assertTrue(labels.stream().anyMatch(l -> l.text().equals("2018") && l.x() == 4));
        assertTrue(labels.stream().anyMatch(l -> l.text().equals("2000") && l.x() > 700));
        var reversed = new ArrayList<>(catalog()); Collections.reverse(reversed);
        assertEquals(layout, ResearchLayout.create(reversed, "ARMOR", ""));
    }
}
