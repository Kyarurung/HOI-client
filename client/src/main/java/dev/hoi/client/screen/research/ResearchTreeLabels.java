package dev.hoi.client.screen.research;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;
import java.util.function.ToIntFunction;

public final class ResearchTreeLabels {
    public record ResearchLabel(String text, int x, int y, int width, int height, boolean year) {}
    private record ResearchLabelBox(int x, int y, int width, int height) {
        boolean overlaps(ResearchLabelBox other, int side, int gap) {
            return x < other.x + other.width + side && x + width + side > other.x
                    && y < other.y + other.height + gap && y + height + gap > other.y;
        }
    }
    static final int LINE = 9;
    private ResearchTreeLabels() {}
    static int clearLeft(ResearchSourceLayout.ResearchGroup group, List<ResearchLabel> labels) {
        return labels.stream().filter(label -> label.year() && label.x() < group.x() + group.width() / 2 && label.x() + label.width() >= group.x()
                        && label.y() < group.y() + group.height() && label.y() + label.height() > group.y())
                .mapToInt(label -> label.x() + label.width() + 1).max().orElse(group.x());
    }
    public static List<ResearchLabel> create(ResearchLayout layout, ToIntFunction<String> yearWidth, ToIntFunction<String> headingWidth, int headingHeight) {
        var occupied = new ArrayList<ResearchLabelBox>();
        for (var node : layout.nodes()) occupied.add(new ResearchLabelBox(node.x(), node.y(), node.width(), node.height()));
        var result = new ArrayList<ResearchLabel>();
        place(ResearchSourceLayout.yearLabels(layout), true, layout.vertical(), yearWidth, LINE, occupied, result, 4);
        place(centeredHeadings(layout).stream().map(label -> new ResearchSourceLayout.ResearchSourceLabel(label.text(), label.x(), label.y() - (headingHeight - LINE) / 2)).toList(),
                false, false, headingWidth, headingHeight, occupied, result,
                layout.nodes().isEmpty() || java.util.Set.of("ENGINEERING", "INDUSTRY").contains(layout.nodes().getFirst().tech().category()) ? 4 : 2);
        return List.copyOf(result);
    }
    private static List<ResearchSourceLayout.ResearchSourceLabel> centeredHeadings(ResearchLayout layout) {
        var headings = ResearchSourceLayout.headings(layout);
        if (layout.nodes().isEmpty() || java.util.Set.of("ENGINEERING", "INDUSTRY")
                .contains(layout.nodes().getFirst().tech().category())) return headings;
        double reach = 90 * ResearchSourceLayout.scale(layout);
        return headings.stream().map(label -> layout.nodes().stream()
                .filter(node -> node.y() >= label.y() && node.y() - label.y() <= reach
                        && label.x() >= node.x() && label.x() <= node.x() + node.width())
                .min(Comparator.<ResearchLayout.ResearchNode>comparingDouble(node ->
                        Math.abs(node.x() + node.width() / 2 - label.x()) + node.y() - label.y()))
                .map(node -> new ResearchSourceLayout.ResearchSourceLabel(label.text(), node.x() + node.width() / 2, label.y()))
                .orElse(label)).toList();
    }
    private static void place(List<ResearchSourceLayout.ResearchSourceLabel> anchors, boolean year, boolean left, ToIntFunction<String> textWidth,
                              int lineHeight, List<ResearchLabelBox> occupied, List<ResearchLabel> result, int gap) {
        for (var anchor : anchors) {
            int width = textWidth.applyAsInt(anchor.text());
            int x = Math.max(2, left ? Math.min(anchor.x(), occupied.stream().mapToInt(ResearchLabelBox::x).filter(card -> card > anchor.x()).min().orElse(Integer.MAX_VALUE) - width - 2) : anchor.x() - width / 2);
            var candidates = new TreeSet<Integer>(Comparator.<Integer>comparingInt(y -> Math.abs(y - anchor.y()))
                    .thenComparingInt(Integer::intValue));
            candidates.add(Math.max(2, anchor.y()));
            candidates.add(2);
            for (var box : occupied) {
                if (box.y() - lineHeight - gap >= 2) candidates.add(box.y() - lineHeight - gap);
                candidates.add(box.y() + box.height() + gap);
            }
            int y = candidates.stream().filter(top -> year || top <= Math.max(2, anchor.y())).filter(top -> occupied.stream()
                    .noneMatch(box -> box.overlaps(new ResearchLabelBox(x, top, width, lineHeight), left ? 2 : gap, gap))).findFirst().orElseThrow();
            occupied.add(new ResearchLabelBox(x, y, width, lineHeight));
            result.add(new ResearchLabel(anchor.text(), x, y, width, lineHeight, year));
        }
    }
}
