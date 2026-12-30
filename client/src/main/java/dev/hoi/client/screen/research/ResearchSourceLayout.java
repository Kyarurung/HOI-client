package dev.hoi.client.screen.research;

import dev.hoi.protocol.research.ResearchView.Tech;
import java.util.*;

public final class ResearchSourceLayout {
    private static final String PREFIX = "hoi:tfr/technology/";
    private static final Map<String, ResearchPosition> ARMOR = armor();
    private static final Map<String, ResearchPosition> INDUSTRY = industry();
    private static final List<Integer> ARMOR_YEARS = List.of(1980, 2018, 2020, 2022, 2024, 2028, 2032);
    private static final List<Integer> AMMUNITION_YEARS = List.of(1980, 2000, 2012, 2020, 2022, 2024, 2026);
    private static final List<Integer> INDUSTRY_YEARS = List.of(2020, 2021, 2023, 2025, 2027, 2029, 2031, 2033, 2035);
    private static final double SOURCE_FLOW = .3125 / .4;
    private static final String SUPPORT_TRUCK = "motorised_infantry";
    private static final ResearchPosition SUPPORT_TRUCK_POSITION = new ResearchPosition(204, 240, true);
    record ResearchPosition(int centerX, int centerY, boolean hull) {}
    public record ResearchSourceLabel(String text, int x, int y) {}
    record ResearchSegment(int x1, int y1, int x2, int y2) {}
    record ResearchConnection(Tech parent, Tech child, List<ResearchSegment> segments) {}
    record ResearchChoice(int x, int y, boolean horizontal) {}
    record ResearchGroup(int x, int y, int width, int height, String caption) {}
    private ResearchSourceLayout() {}
    private static Map<String, ResearchPosition> armor() {
        var p = new LinkedHashMap<String, ResearchPosition>();
        lane(p, 80, false, new int[]{84, 128, 216, 282}, "engine_tech_1", "engine_tech_2", "engine_tech_3", "engine_tech_4");
        lane(p, 202, true, new int[]{40, 84, 172, 216}, "gwtank_chassis", "basic_light_tank_chassis", "improved_light_tank_chassis", "advanced_light_tank_chassis");
        lane(p, 334, true, new int[]{40, 128, 216, 304}, "basic_medium_tank_chassis", "improved_medium_tank_chassis", "advanced_medium_tank_chassis", "main_battle_tank_chassis");
        lane(p, 268, false, new int[]{40, 128, 216}, "auto_loader_tech", "third_gen_nv_tech", "unmanned_turret_tech");
        lane(p, 400, false, new int[]{40, 216}, "blow_out_compartment_tech", "third_gen_thermal_tech");
        lane(p, 136, false, new int[]{40}, "legacy_armor_designs");
        lane(p, 422, true, new int[]{84}, "amphibious_tank_chassis");
        lane(p, 422, false, new int[]{128}, "amphibious_drive");
        lane(p, 570, false, new int[]{40, 84, 194}, "armor_tech_1", "armor_tech_2", "armor_tech_3");
        lane(p, 548, false, new int[]{282}, "armor_tech_4");
        lane(p, 592, false, new int[]{282}, "armor_tech_5");
        lane(p, 700, false, new int[]{62, 106, 172, 216}, "turret_mounted_mg_tech", "turret_mounted_atgm_tech", "auto_cannon_tech", "turret_mounted_manpad_tech");
        lane(p, 744, false, new int[]{62, 106, 172, 216}, "apds_tech", "heat_tech", "apfsds_tech", "heatfs_tech");
        return Map.copyOf(p);
    }
    private static Map<String, ResearchPosition> industry() {
        var p = new LinkedHashMap<String, ResearchPosition>();
        lane(p, 100, false, new int[]{40, 128, 172, 216, 304, 348, 392}, "basic_machine_tools", "improved_machine_tools", "advanced_machine_tools", "assembly_line_production", "industrial_software", "industrial_software2", "industrial_software3");
        lane(p, 78, false, new int[]{260, 436}, "flexible_line", "industrial_software4a");
        lane(p, 122, false, new int[]{260, 436}, "streamlined_line", "industrial_software4b");
        lane(p, 144, false, new int[]{172, 304}, "improved_equipment_conversion", "advanced_equipment_conversion");
        for (int i = 1; i <= 9; i++) {
            p.put("concentrated_industry" + (i == 1 ? "" : i), new ResearchPosition(188, 40 + i * 44, false));
            p.put("dispersed_industry" + (i == 1 ? "" : i), new ResearchPosition(232, 40 + i * 44, false));
            p.put("construction" + i, new ResearchPosition(276, 40 + i * 44, false));
        }
        for (int i = 1; i <= 5; i++) {
            p.put("excavation" + i, new ResearchPosition(320, 84 + (i - 1) * 88, false));
            p.put("fuel_refining" + (i == 1 ? "" : i), new ResearchPosition(540, 84 + (i - 1) * 88, false));
        }
        lane(p, 518, false, new int[]{40}, "fuel_silos");
        lane(p, 474, false, new int[]{84}, "synth_oil_experiments");
        lane(p, 452, false, new int[]{128, 216, 304, 392}, "oil_processing", "improved_oil_processing", "advanced_oil_processing", "modern_oil_processing");
        lane(p, 496, false, new int[]{128, 216, 304, 392}, "rubber_processing", "improved_rubber_processing", "advanced_rubber_processing", "modern_rubber_processing");
        return Map.copyOf(p);
    }
    private static void lane(Map<String, ResearchPosition> positions, int x, boolean hull, int[] rows, String... ids) {
        if (rows.length != ids.length) throw new IllegalArgumentException("Research lane length");
        for (int i = 0; i < ids.length; i++) positions.put(ids[i], new ResearchPosition(x, rows[i], hull));
    }
    private static Map<String, ResearchPosition> positions(String category) {
        return switch (category) { case "ARMOR" -> ARMOR; case "INDUSTRY" -> INDUSTRY; default -> ResearchSourcePlacements.POSITIONS; };
    }
    static ResearchPosition position(Tech tech) { return position(tech, ResearchLayout.category(tech)); }
    private static ResearchPosition position(Tech tech, String category) {
        if (tech.source() == null || !tech.id().equals(PREFIX + tech.source().id())) return null;
        return category.equals("SUPPORT") && tech.source().id().equals(SUPPORT_TRUCK) ? SUPPORT_TRUCK_POSITION : positions(category).get(tech.source().id());
    }
    private static boolean sourceRows(String category) { return category.equals("ARMOR") || category.equals("INDUSTRY"); }
    private static boolean downward(String category) { return Set.of("ARMOR", "INDUSTRY", "ARTILLERY", "AIR", "ENGINEERING").contains(category); }
    private static double flowX(String category, double x) { return downward(category) ? x : 64 + (x - 64) * SOURCE_FLOW; }
    private static double flowY(String category, double y) { return sourceRows(category) || !downward(category) ? y : 40 + (y - 40) * SOURCE_FLOW; }
    static int cardWidth(Tech tech, ResearchPosition position) { return !position.hull() ? 28 : tech.category().equals("NAVY") ? 82 : 64; }
    static boolean applies(ResearchLayout layout) {
        return layout.nodes().stream().anyMatch(n -> position(n.tech()) != null);
    }
    static boolean iconOnly(Tech tech) {
        var position = position(tech);
        return position != null && !position.hull();
    }
    static ResearchLayout create(List<Tech> technologies, String category, String filter) {
        var available = technologies.stream().filter(t -> (t.source()==null || t.source().parentTechnology().isEmpty())
                && (ResearchLayout.category(t).equals(category) || category.equals("SUPPORT") && t.id().equals(PREFIX + SUPPORT_TRUCK))).toList();
        if (available.stream().noneMatch(t -> position(t, category) != null)) return null;
        var nodes = new ArrayList<ResearchLayout.ResearchNode>();
        int width = category.equals("ARMOR") ? 856 : category.equals("INDUSTRY") ? 640 : 160;
        int height = category.equals("ARMOR") ? 346 : category.equals("INDUSTRY") ? 478 : 100;
        int headingSpace = headingSpace(category);
        for (var tech : available) {
            var position = position(tech, category);
            if (position == null) continue;
            int w = cardWidth(tech, position), h = position.hull() ? 32 : 28;
            int centerX = (int)Math.round(flowX(category, position.centerX())), centerY = (int)Math.round(flowY(category, position.centerY())) + headingSpace;
            nodes.add(new ResearchLayout.ResearchNode(tech, centerX - w / 2, centerY - h / 2));
            width = Math.max(width, centerX + w / 2 + 64);
            height = Math.max(height, centerY + h / 2 + 38);
        }
        var extra = ResearchLayout.sourceLayout(available.stream().filter(t -> position(t, category) == null).toList());
        for (var node : extra.nodes()) nodes.add(new ResearchLayout.ResearchNode(node.tech(), node.x(), height + node.y()));
        if (!extra.nodes().isEmpty()) { width = Math.max(width, extra.width()); height += extra.height(); }
        nodes.sort(Comparator.comparingInt(ResearchLayout.ResearchNode::y).thenComparingInt(ResearchLayout.ResearchNode::x).thenComparing(n -> n.tech().id()));
        var fullLayout = new ResearchLayout(nodes, List.of(), width, height);
        for (var label : yearLabels(fullLayout)) height = Math.max(height, label.y() + 24);
        for (var label : headings(fullLayout)) height = Math.max(height, label.y() + 24);
        var visible = nodes.stream().filter(n -> filter.isEmpty() || dev.hoi.client.ui.tooltip.TooltipKeywordIcons.plain(n.tech().name()).toLowerCase(Locale.ROOT).contains(filter)
                || n.tech().id().toLowerCase(Locale.ROOT).contains(filter)).toList();
        return new ResearchLayout(visible, available.stream().map(Tech::year).distinct().sorted().toList(), width, height);
    }
    static double scale(ResearchLayout layout) {
        return layout.nodes().isEmpty() ? 1 : layout.nodes().getFirst().scale();
    }
    static ResearchLayout fit(ResearchLayout layout, int viewport) {
        double scale = Math.clamp(viewport / 800.0, 1, 1.6);
        if (scale == 1 || layout.nodes().isEmpty()) return layout;
        String category = ResearchLayout.category(layout.nodes().getFirst().tech());
        var nodes = layout.nodes().stream().map(n -> {
            var position = position(n.tech(), category);
            double x = position == null ? n.x() + n.width() / 2.0 : flowX(category, position.centerX());
            double y = position == null ? n.y() + n.height() / 2.0 : flowY(category, position.centerY()) + headingSpace(category);
            return new ResearchLayout.ResearchNode(n.tech(), (int)Math.round(x * scale) - (int)Math.round(n.width() * scale) / 2,
                    (int)Math.round(y * scale) - (int)Math.round(n.height() * scale) / 2, scale);
        }).toList();
        return new ResearchLayout(nodes, layout.years(), (int)Math.ceil(layout.width() * scale), (int)Math.ceil(layout.height() * scale));
    }
    private record ResearchAnchor(String text, double x, double y) {}
    private static List<ResearchSourceLabel> scaleAnchors(List<ResearchAnchor> anchors, ResearchLayout layout) {
        double scale = scale(layout);
        return anchors.stream().map(l -> new ResearchSourceLabel(l.text(), (int)Math.round(l.x() * scale), (int)Math.round(l.y() * scale))).toList();
    }
    private static List<ResearchSourceLabel> scaleLabels(List<ResearchSourceLabel> labels, ResearchLayout layout) {
        double scale = scale(layout);
        return labels.stream().map(l -> new ResearchSourceLabel(l.text(), (int)Math.round(l.x() * scale), (int)Math.round(l.y() * scale))).toList();
    }
    public static List<ResearchSourceLabel> yearLabels(ResearchLayout layout) {
        String category = ResearchLayout.category(layout.nodes().getFirst().tech());
        if (!sourceRows(category)) return scaleAnchors(referenceYears(category), layout);
        boolean armor = layout.nodes().stream().anyMatch(n -> n.tech().category().equals("ARMOR"));
        var labels = new ArrayList<ResearchSourceLabel>();
        var years = armor ? ARMOR_YEARS : INDUSTRY_YEARS;
        for (int i = 0; i < years.size(); i++) {
            int y = 36 + (armor || i == 0 ? i : i + 1) * 44;
            labels.add(new ResearchSourceLabel(String.valueOf(years.get(i)), 4, y));
            labels.add(new ResearchSourceLabel(String.valueOf(armor ? AMMUNITION_YEARS.get(i) : years.get(i)), armor ? 808 : 598, y));
        }
        return scaleLabels(labels, layout);
    }
    public static List<ResearchSourceLabel> headings(ResearchLayout layout) {
        String category = ResearchLayout.category(layout.nodes().getFirst().tech());
        if (!sourceRows(category)) return scaleAnchors(referenceHeadings(category).stream()
                .map(label -> new ResearchAnchor(label.text(), flowX(category, label.x()), flowY(category, label.y() + 22) - (label.y() == 74 ? 40 : 22) + headingSpace(category))).toList(), layout);
        return scaleLabels(layout.nodes().stream().anyMatch(n -> n.tech().category().equals("ARMOR"))
                ? List.of(new ResearchSourceLabel("엔진", 80, 2), new ResearchSourceLabel("정찰전차", 202, 2), new ResearchSourceLabel("주력전차", 334, 2),
                    new ResearchSourceLabel("수륙양용", 422, 2), new ResearchSourceLabel("장갑", 570, 2), new ResearchSourceLabel("보조 무기 및 탄약", 722, 2))
                : List.of(new ResearchSourceLabel("생산", 100, 2), new ResearchSourceLabel("산업", 210, 46), new ResearchSourceLabel("건설", 298, 46), new ResearchSourceLabel("합성 석유", 518, 2)), layout);
    }
    private static int headingSpace(String category) {
        return Set.of("INFANTRY", "SUPPORT", "NAVY", "NAVAL_SUPPORT").contains(category) ? 14 : 0;
    }
    static List<ResearchConnection> connections(ResearchLayout layout) {
        var nodes = new LinkedHashMap<String, ResearchLayout.ResearchNode>();
        layout.nodes().forEach(n -> nodes.put(n.tech().id(), n));
        var firstChildTop = new HashMap<String, Integer>();
        var firstChildLeft = new HashMap<String, Integer>();
        for (var child : layout.nodes()) for (var id : ResearchLayout.parents(child.tech())) {
            var parent = nodes.get(id);
            if (parent != null && child.x() > parent.x() + parent.width()) firstChildLeft.merge(id, child.x(), Math::min);
            if (parent != null && child.y() > parent.y() + parent.height()) firstChildTop.merge(id, child.y(), Math::min);
        }
        var result = new ArrayList<ResearchConnection>();
        for (var child : layout.nodes()) for (var id : ResearchLayout.parents(child.tech())) {
            var parent = nodes.get(id);
            if (parent == null) continue;
            int px = parent.x() + parent.width() / 2, py = parent.y() + parent.height() / 2;
            int cx = child.x() + child.width() / 2, cy = child.y() + child.height() / 2;
            var segments = new ArrayList<ResearchSegment>();
            if (!layout.vertical() && py != cy && cx > parent.x() && cx < parent.x() + parent.width()) {
                segment(segments, cx, cy > py ? parent.y() + parent.height() : parent.y(), cx, cy > py ? child.y() : child.y() + child.height());
            } else if (!layout.vertical() && px != cx && py != cy) {
                int start = cx > px ? parent.x() + parent.width() : parent.x();
                int end = cx > px ? child.x() : child.x() + child.width();
                int bus = (start + (cx > px ? firstChildLeft.getOrDefault(id, end) : end)) / 2;
                if (child.tech().source().excludes().stream().map(nodes::get).anyMatch(other -> other != null && other.x() == child.x() && ResearchLayout.parents(other.tech()).contains(id))) bus = end - (int)Math.round(8 * scale(layout));
                segment(segments, start, py, bus, py);
                segment(segments, bus, py, bus, cy);
                segment(segments, bus, cy, end, cy);
            } else if (py == cy) {
                segment(segments, px < cx ? parent.x() + parent.width() : parent.x(), py,
                        px < cx ? child.x() : child.x() + child.width(), cy);
            } else if (cy > py) {
                int start = parent.y() + parent.height(), end = child.y();
                int bus = (start + firstChildTop.getOrDefault(id, end)) / 2;
                if (child.tech().source() != null && child.tech().source().excludes().stream().map(nodes::get)
                        .anyMatch(other -> other != null && other.y() == child.y() && ResearchLayout.parents(other.tech()).contains(id)))
                    bus = end - (int)Math.round(8 * scale(layout));
                segment(segments, px, start, px, bus);
                segment(segments, px, bus, cx, bus);
                segment(segments, cx, bus, cx, end);
            } else {
                int start = parent.y(), end = child.y() + child.height(), bus = (start + end) / 2;
                segment(segments, px, start, px, bus);
                segment(segments, px, bus, cx, bus);
                segment(segments, cx, bus, cx, end);
            }
            if (segments.stream().anyMatch(line -> ResearchRoutes.blocked(line, layout.nodes())))
                segments = new ArrayList<>(ResearchRoutes.around(parent, child, layout));
            result.add(new ResearchConnection(parent.tech(), child.tech(), List.copyOf(segments)));
        }
        return List.copyOf(result);
    }
    static void segment(List<ResearchSegment> segments, int x1, int y1, int x2, int y2) {
        if (x1 != x2 || y1 != y2) segments.add(new ResearchSegment(x1, y1, x2, y2));
    }
    static List<ResearchChoice> choices(ResearchLayout layout) {
        var nodes = new HashMap<String, ResearchLayout.ResearchNode>();
        layout.nodes().forEach(n -> nodes.put(n.tech().id(), n));
        var result = new ArrayList<ResearchChoice>();
        for (var node : layout.nodes()) if (node.tech().source() != null) for (var id : node.tech().source().excludes()) {
            var other = nodes.get(id);
            if (other == null || node.tech().id().compareTo(id) >= 0 || Set.of("energy_farms3", "nuclear_reactors3", "power_plants4").contains(node.tech().source().id())) continue;
            int nx = node.x() + node.width()/2, ny = node.y() + node.height()/2;
            int ox = other.x() + other.width()/2, oy = other.y() + other.height()/2;
            int gap = (int)Math.round(8 * scale(layout));
            if (layout.vertical() && ny == oy) result.add(new ResearchChoice((nx + ox)/2, Math.min(node.y(), other.y()) - gap, true));
            if (!layout.vertical() && nx == ox) result.add(new ResearchChoice(Math.min(node.x(), other.x()) - gap, (ny + oy)/2, false));
        }
        return List.copyOf(result);
    }
    static List<ResearchGroup> groups(ResearchLayout layout) {
        var result = new ArrayList<ResearchGroup>();
        addGroup(result, layout, "이 기술 중 하나만 연구할 수 있습니다.", 63, 55, 63, 55, Set.of("energy_farms3", "nuclear_reactors3", "power_plants4"));
        addGroup(result, layout, "", 125, 108, 140, 92, Set.of("modern_small_airframe", "modern_medium_airframe", "modern_large_airframe"));
        addGroup(result, layout, "", 122.5, 60, 122.5, 60, Set.of("early_ship_hull_nuclear_submarine", "advanced_ship_hull_nuclear_submarine"));
        addGroup(result, layout, "", 127.5, 80, 92.5, 70, Set.of("tech_field_hospital", "tech_field_hospital2", "tech_field_hospital3", "tech_field_hospital4", "tech_logistics_company", "tech_logistics_company2", "tech_logistics_company3", "tech_logistics_company4", "tech_signal_company", "tech_signal_company2", "tech_signal_company3", "tech_signal_company4"));
        addGroup(result, layout, "", 117.5, 80, 82.5, 60, Set.of("tech_signal_company", "tech_signal_company2", "tech_signal_company3", "tech_signal_company4"));
        return List.copyOf(result);
    }
    private static void addGroup(List<ResearchGroup> groups, ResearchLayout layout, String caption, double left, double top, double right, double bottom, Set<String> ids) {
        var nodes=layout.nodes().stream().filter(n->n.tech().source()!=null&&ids.contains(n.tech().source().id())).toList();
        if(nodes.isEmpty()) return;
        double unit=.4*scale(layout),unitX=layout.vertical()?unit:unit*SOURCE_FLOW,unitY=layout.vertical()?unit*SOURCE_FLOW:unit;
        int x=(int)Math.round(nodes.stream().mapToDouble(n->n.x()+n.width()/2.).min().orElseThrow()-left*unitX);
        int y=(int)Math.round(nodes.stream().mapToDouble(n->n.y()+n.height()/2.).min().orElseThrow()-top*unitY);
        int endX=(int)Math.round(nodes.stream().mapToDouble(n->n.x()+n.width()/2.).max().orElseThrow()+right*unitX);
        int endY=(int)Math.round(nodes.stream().mapToDouble(n->n.y()+n.height()/2.).max().orElseThrow()+bottom*unitY);
        groups.add(new ResearchGroup(x,y,endX-x,endY-y,caption));
    }
    private static List<ResearchAnchor> referenceYears(String category) {
        int[] years, coordinates;
        switch (category) {
            case "INFANTRY" -> { years = new int[]{2000,2006,2012,2018,2021,2024,2027,2030,2033,2036}; coordinates = new int[]{0,210,420,630,840,1050,1260,1470,1680,1890}; }
            case "SUPPORT" -> { years = new int[]{2018,2020,2024,2028,2032}; coordinates = new int[]{0,210,490,910,1330}; }
            case "NAVY" -> { years = new int[]{2000,2020,2024,2028}; coordinates = new int[]{70,490,910,1330}; }
            case "NAVAL_SUPPORT" -> { years = new int[]{1980,2020,2028,2032}; coordinates = new int[]{0,420,840,1260}; }
            case "ARTILLERY" -> { years = new int[]{2000,2006,2012,2018,2021,2024,2027,2030,2033,2036}; coordinates = new int[]{0,140,280,420,560,700,840,980,1120,1260}; }
            case "AIR" -> { years = new int[]{2000,2020,2024,2028,2032,2040}; coordinates = new int[]{0,140,280,420,700,840}; }
            default -> { years = new int[]{2015,2019,2021,2023,2025,2027,2029,2031,2033,2035}; coordinates = new int[]{0,240,360,480,600,720,840,960,1080,1200}; }
        }
        var result = new ArrayList<ResearchAnchor>();
        for (int i=0;i<years.length;i++) {
            double coordinate = coordinates[i]*.4, y = flowY(category, 40+coordinate);
            result.add(downward(category) ? new ResearchAnchor(String.valueOf(years[i]), 4, y) : new ResearchAnchor(String.valueOf(years[i]), flowX(category, 64+coordinate), 4));
            if (category.equals("ARTILLERY")) result.add(new ResearchAnchor(String.valueOf(years[i]), 680, y));
            if (category.equals("AIR")) result.add(new ResearchAnchor(String.valueOf(i==5?2036:years[i]), 534, y));
        }
        return result;
    }
    private static List<ResearchSourceLabel> referenceHeadings(String category) {
        return switch (category) {
            case "INFANTRY" -> List.of(new ResearchSourceLabel("화기 & 장비",64,22),new ResearchSourceLabel("특수부대",64,448));
            case "SUPPORT" -> List.of(new ResearchSourceLabel("열차",64,426),new ResearchSourceLabel("다목적 / 공격 헬리콥터",120,608));
            case "ARTILLERY" -> List.of(new ResearchSourceLabel("자주대공포",64,74),new ResearchSourceLabel("대공포",176,74),new ResearchSourceLabel("자주포",260,74),new ResearchSourceLabel("야포",344,20),new ResearchSourceLabel("로켓포",428,74),new ResearchSourceLabel("대전차포",512,74),new ResearchSourceLabel("ATGM 탑재",624,74));
            case "NAVY" -> List.of(new ResearchSourceLabel("초계함",96,52),new ResearchSourceLabel("구축함",96,150),new ResearchSourceLabel("방어력",96,210),new ResearchSourceLabel("미사일 순양함",96,288),new ResearchSourceLabel("항공모함",96,380),new ResearchSourceLabel("잠수함",96,472));
            case "NAVAL_SUPPORT" -> List.of(new ResearchSourceLabel("무장",64,22),new ResearchSourceLabel("어뢰",64,238),new ResearchSourceLabel("피해 통제",64,354),new ResearchSourceLabel("사격 통제 방식",64,408),new ResearchSourceLabel("수송선",64,466),new ResearchSourceLabel("기뢰전",64,522));
            case "AIR" -> List.of(new ResearchSourceLabel("기체",166,20),new ResearchSourceLabel("엔진",668,20),new ResearchSourceLabel("폭장",820,20),new ResearchSourceLabel("공대공 미사일",900,74),new ResearchSourceLabel("공대지 미사일",1060,74));
            case "ENGINEERING" -> List.of(new ResearchSourceLabel("전자공학",150,12),new ResearchSourceLabel("전력 생산",382,12));
            default -> List.of();
        };
    }
}
