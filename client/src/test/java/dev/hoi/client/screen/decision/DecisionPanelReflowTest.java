package dev.hoi.client.screen.decision;

import dev.hoi.protocol.decision.DecisionPanelView;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DecisionPanelReflowTest {
    private static final DecisionPanel.Rect ALL = new DecisionPanel.Rect(-1048576, -1048576, 2097152, 2097152);
    private static DecisionPanel.Draw draw(String name, String kind, double x, double y, double width, double height) {
        boolean plain = kind.equals("container") || kind.equals("text");
        var element = new DecisionPanelView.Element(name, kind, "korea/interface/test.gui", 1,
                new DecisionPanelView.Layout(x, y, null, null, null, null, null, null, null, null, null, null),
                plain ? null : "GFX_" + name, null, null, kind.equals("text") ? new DecisionPanelView.Text(name, true) : null, null, true, null, List.of());
        return new DecisionPanel.Draw(element, new DecisionPanel.Rect(x, y, width, height), ALL, null, "", 1, 15, null);
    }
    private static List<DecisionPanel.Draw> reflow(Map<String, DecisionPanel.Ink> inks, DecisionPanel.Draw... draws) {
        return DecisionPanel.reflow(List.of(draws), draw -> inks.get(draw.element().name()));
    }
    private static Map<String, DecisionPanel.Rect> flow(Map<String, DecisionPanel.Ink> inks, DecisionPanel.Draw... draws) {
        var result = new HashMap<String, DecisionPanel.Rect>();
        for (var draw : reflow(inks, draws)) result.put(draw.element().name(), draw.bounds());
        return result;
    }
    @Test void largerInkPushesWhatStartsBelowItAndGrowsTheContainerAroundTheCut() {
        var result = flow(Map.of("upper", new DecisionPanel.Ink(0, 200, 20, 7.5, 0), "lower", new DecisionPanel.Ink(0, 150, 18, 7.5, 0)),
                draw("root", "container", 0, 0, 500, 100), draw("upper", "text", 10, 10, 300, 15), draw("lower", "text", 10, 25, 300, 15),
                draw("tall", "icon", 400, 0, 50, 60), draw("picture", "icon", 20, 60, 40, 20));
        assertEquals(new DecisionPanel.Rect(10, 10, 300, 15), result.get("upper"));
        assertEquals(new DecisionPanel.Rect(10, 30, 300, 15), result.get("lower"));
        assertEquals(new DecisionPanel.Rect(20, 65, 40, 20), result.get("picture"));
        assertEquals(new DecisionPanel.Rect(400, 0, 50, 60), result.get("tall"));
        assertEquals(new DecisionPanel.Rect(0, 0, 500, 105), result.get("root"));
    }
    @Test void overlapsAlreadyInTheSourceRowsAndDrawsBesideTheInkStay() {
        var result = flow(Map.of("first", new DecisionPanel.Ink(0, 300, 45, 22.5, 0), "second", new DecisionPanel.Ink(0, 150, 18, 7.5, 0), "label", new DecisionPanel.Ink(0, 50, 20, 7.5, 0)),
                draw("first", "text", 10, 10, 300, 30), draw("second", "text", 10, 25, 300, 15),
                draw("label", "text", 10, 100, 100, 15), draw("beside", "icon", 100, 110, 20, 20));
        assertEquals(new DecisionPanel.Rect(10, 25, 300, 15), result.get("second"));
        assertEquals(new DecisionPanel.Rect(100, 110, 20, 20), result.get("beside"));
    }
    @Test void blankTextDoesNotPushTheTextAboveIt() {
        var result = flow(Map.of("upper", new DecisionPanel.Ink(0, 200, 20, 7.5, 0)),
                draw("upper", "text", 10, 10, 300, 15), draw("empty", "text", 10, 25, 300, 15));
        assertEquals(new DecisionPanel.Rect(10, 25, 300, 15), result.get("empty"));
    }
    @Test void leadingBlankRowsAndInkBesideTheLabelDoNotCollide() {
        var blank = flow(Map.of("tick", new DecisionPanel.Ink(0, 20, 20, 7.5, 0), "note", new DecisionPanel.Ink(0, 300, 60, 7.5, 18)),
                draw("tick", "text", 10, 10, 30, 15), draw("note", "text", 10, 20, 400, 60));
        assertEquals(new DecisionPanel.Rect(10, 20, 400, 60), blank.get("note"));
        var beside = flow(Map.of("tick", new DecisionPanel.Ink(0, 20, 20, 7.5, 0), "narrow", new DecisionPanel.Ink(200, 260, 20, 7.5, 0)),
                draw("tick", "text", 10, 10, 30, 15), draw("narrow", "text", 0, 25, 300, 15));
        assertEquals(new DecisionPanel.Rect(0, 25, 300, 15), beside.get("narrow"));
    }
    @Test void collisionShiftsOnlyAsFarAsTheFirstInkRowNeeds() {
        var result = flow(Map.of("upper", new DecisionPanel.Ink(0, 200, 30, 7.5, 0), "note", new DecisionPanel.Ink(0, 300, 40, 7.5, 12)),
                draw("upper", "text", 10, 10, 300, 15), draw("note", "text", 10, 25, 300, 40));
        assertEquals(new DecisionPanel.Rect(10, 28, 300, 40), result.get("note"));
    }
    @Test void frameAroundTheTextGrowsWhenTheInkPassesItsBottom() {
        var result = flow(Map.of("note", new DecisionPanel.Ink(0, 300, 30, 7.5, 0)),
                draw("root", "container", 0, 0, 500, 100), draw("frame", "background", 0, 0, 500, 60),
                draw("note", "text", 20, 40, 400, 15), draw("badge", "icon", 20, 80, 10, 10));
        assertEquals(new DecisionPanel.Rect(0, 0, 500, 75), result.get("frame"));
        assertEquals(new DecisionPanel.Rect(0, 0, 500, 115), result.get("root"));
        assertEquals(new DecisionPanel.Rect(20, 40, 400, 15), result.get("note"));
        assertEquals(new DecisionPanel.Rect(20, 95, 10, 10), result.get("badge"));
    }
    @Test void frameShorterThanTheTextBoxGrowsOnceAndKeepsTheGapBelowIt() {
        var result = flow(Map.of("note", new DecisionPanel.Ink(0, 200, 90, 7.5, 0), "title", new DecisionPanel.Ink(0, 50, 12, 7.5, 0)),
                draw("panel", "container", 0, 0, 300, 100), draw("frame", "background", 0, 0, 300, 100),
                draw("note", "text", 10, 40, 280, 200), draw("title", "text", 10, 102, 100, 15), draw("portrait", "icon", 10, 120, 50, 60));
        assertEquals(new DecisionPanel.Rect(0, 0, 300, 137.5), result.get("frame"));
        assertEquals(new DecisionPanel.Rect(0, 0, 300, 137.5), result.get("panel"));
        assertEquals(new DecisionPanel.Rect(10, 139.5, 100, 15), result.get("title"));
        assertEquals(new DecisionPanel.Rect(10, 157.5, 50, 60), result.get("portrait"));
    }
    @Test void unpaintedContainersDoNotFrameTheText() {
        var result = flow(Map.of("note", new DecisionPanel.Ink(0, 200, 90, 7.5, 0)),
                draw("panel", "container", 0, 0, 300, 100), draw("note", "text", 10, 40, 280, 200), draw("beside", "icon", 295, 110, 5, 5));
        assertEquals(new DecisionPanel.Rect(0, 0, 300, 100), result.get("panel"));
        assertEquals(new DecisionPanel.Rect(295, 110, 5, 5), result.get("beside"));
    }
    @Test void grownBackgroundsRepeatTheTextureRowAtEachCut() {
        var once = DecisionPanel.split(null, 100, 40, 10);
        assertArrayEquals(new double[]{40, 0, .4, 10, .4, .4, 60, .4, 1}, once, 1e-9);
        assertArrayEquals(new double[]{40, 0, .4, 10, .4, .4, 25, .4, .65, 5, .65, .65, 35, .65, 1}, DecisionPanel.split(once, 110, 75, 5), 1e-9);
        assertArrayEquals(new double[]{10, 0, 0, 100, 0, 1}, DecisionPanel.split(null, 100, 0, 10), 1e-9);
        var frame = reflow(Map.of("note", new DecisionPanel.Ink(0, 300, 30, 7.5, 0)),
                draw("frame", "background", 0, 0, 500, 60), draw("note", "text", 20, 40, 400, 15)).getFirst();
        assertArrayEquals(new double[]{55, 0, 55 / 60.0, 15, 55 / 60.0, 55 / 60.0, 5, 55 / 60.0, 1}, frame.rows(), 1e-9);
    }
}
