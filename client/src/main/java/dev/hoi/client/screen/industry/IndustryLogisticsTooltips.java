package dev.hoi.client.screen.industry;

import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.industry.IndustryEquipmentDesigns;
import dev.hoi.protocol.ProtocolNumberBounds;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.industry.IndustryView;
import java.util.*;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class IndustryLogisticsTooltips {
    private static final List<String> KEYS = List.of("EFFICIENCY", "EQUIPMENT_TYPE", "PRODUCED", "STATUS", "NEEDS", "BALANCE", "IN_STOCK", "RESOURCES");
    private static final Pattern VALUE = Pattern.compile("\\$([A-Z_]+)(?:\\|([^$]*))?\\$");
    static final int HISTORY_DAYS = 30;
    private IndustryLogisticsTooltips() {}
    static String text(String key) { return IndustryEquipmentDesigns.tooltip(key); }
    static String plain(String key) { return text(key).replaceAll("£[A-Za-z0-9_]+(?:\\|\\d+)?\\s*", "").replaceAll("§.", "").strip(); }
    static String format(String key, Map<String,Object> values) {
        Matcher matcher = VALUE.matcher(text(key));
        var out = new StringBuilder();
        while (matcher.find()) {
            Object value = values.get(matcher.group(1));
            matcher.appendReplacement(out, Matcher.quoteReplacement(value == null ? matcher.group() : value(value, matcher.group(2) == null ? "" : matcher.group(2))));
        }
        return matcher.appendTail(out).toString();
    }
    private static String value(Object value, String flags) {
        double number = value instanceof Number n ? n.doubleValue() : 0;
        String body = String.valueOf(value);
        if (value instanceof Number) {
            var digits = flags.replaceAll("[^0-9]", "");
            int decimals = digits.isEmpty() ? value instanceof Long || value instanceof Integer ? 0 : 2 : Integer.parseInt(digits.substring(0, 1));
            boolean abbreviated = Math.abs(number) >= 1000;
            body = flags.contains("%") ? ProtocolNumberBounds.truncatedPercent(number, decimals)
                    : abbreviated && flags.contains("*") ? ProtocolNumberBounds.abbreviated((long) number, Math.max(1, decimals), "G")
                    : flags.contains("^") ? IndustryLogisticsRows.shortened(number, decimals)
                    : ProtocolNumberBounds.truncated(number, decimals);
            if (flags.contains("=") && number > 0) body = "+" + body;
        }
        String color = flags.contains("+") ? number > 0 ? "§a" : number < 0 ? "§c" : "§e" : flags.contains("G") ? "§a" : flags.contains("R") ? "§c" : flags.matches(".*[YHT].*") ? "§e" : "";
        return color.isEmpty() ? body : color + body + "§f";
    }
    static String stockKey(String key, long stock) { return key + (Math.abs(stock) < 1000 ? "_HIGH_VALUE" : "_LOW_VALUE"); }
    private static String measured(String key, double limit, String argument, double value, String equipment) {
        return format(key + (Math.abs(value) < limit ? "_LOW_VALUE" : "_HIGH_VALUE"), Map.of("EQUIPMENT", equipment, argument, value));
    }
    static String header(int column) {
        String key = "LOGISTICS_" + KEYS.get(column);
        String title = "§e" + text(key + "_LABEL") + "§f";
        String description = column == 1 ? "" : text(key + (column == 2 ? "_LABEL_DESC" : "_DESC"));
        String sort = column == 2 ? "" : text(key + "_SORT_BY");
        return ProtocolTooltip.delayed(title, "\n\n", dev.hoi.client.ui.tooltip.TooltipText.sections(description, sort));
    }
    static String row(IndustryLogisticsRows.IndustryLogisticsRow row, int column, List<IndustryView.Line> lines, UnaryOperator<String> resourceName) {
        String name = row.name();
        return switch (column) {
            case 0 -> {
                String unused = unused(row);
                yield ProtocolTooltip.delayed(format("LOGISTICS_AVERAGE_EFFICIENCY", Map.of("EQUIPMENT", name, "EFFICIENCY", row.efficiency() == null ? 0.0 : row.efficiency())),
                        "\n\n", unused.isEmpty() ? text("LOGISTICS_AVERAGE_EFFICIENCY_DELAYED") : unused);
            }
            case 1 -> format("LOGISTICS_EQUIPMENT_VALUE", Map.of("EQUIPMENT", name));
            case 2 -> ProtocolTooltip.delayed(produced(row, lines), "\n\n", unused(row));
            case 3 -> ProtocolTooltip.delayed(measured("LOGISTICS_STATUS", 100, "NEED", row.need(), name), "\n\n", difference(row, 100));
            case 4 -> measured("LOGISTICS_NEED", 100, "NEED", row.need(), name) + (row.need() <= 0 ? ""
                    : "\n" + measured(row.aircraft() ? "LOGISTICS_NEED_AIR_REINFORCEMENTS" : "LOGISTICS_NEED_ARMY_REINFORCEMENTS", 100, "NEED", row.need(), name));
            case 5 -> balance(row, lines, resourceName);
            case 6 -> inStock(row);
            default -> throw new IllegalArgumentException("Unknown logistics column");
        };
    }
    private static String unused(IndustryLogisticsRows.IndustryLogisticsRow row) {
        if (row.efficiency() == null || row.efficiency() <= 0 || row.efficiency() >= 1 - 1e-9 || row.daily() <= 0) return "";
        double additional = row.daily() / row.efficiency() - row.daily();
        return format("LOGISTICS_EFFICIENCY_NOT_HUNDRED" + (additional < 100 ? "_LOW_VALUE" : "_HIGH_VALUE"), Map.of("EQUIPMENT", row.name(), "EFFICIENCY", row.efficiency(), "ADDITIONAL", additional));
    }
    private static String produced(IndustryLogisticsRows.IndustryLogisticsRow row, List<IndustryView.Line> lines) {
        String name = row.name();
        var out = new StringBuilder(measured("LOGISTICS_ACQUIRED_TOTAL", 100, "PRODUCED", row.daily(), name));
        if (row.daily() <= 0) return out.toString();
        out.append("\n").append(measured("LOGISTICS_GAINED_PRODUCTION", 100, "GAINED", row.daily(), name))
                .append("\n").append(format("LOGISTICS_PRODUCING", Map.of("PRODUCING", row.daily() * 7)));
        for (var model : row.models()) {
            double speed = lines.stream().filter(line -> line.equipment().equals(model.id())).mapToDouble(IndustryView.Line::daily).sum() * 7;
            if (speed > 0) out.append("\n  - ").append(format("LOGISTICS_VARIANT_SPEED", Map.of("VARIANT", model.name(), "SPEED", speed)));
        }
        return out.toString();
    }
    private static String difference(IndustryLogisticsRows.IndustryLogisticsRow row, double limit) {
        double balance = row.balance();
        return balance == 0 ? "" : measured(balance > 0 ? "LOGISTICS_SURPLUS" : "LOGISTICS_DEFICIT", limit, "BALANCE", balance, row.name());
    }
    private static String balance(IndustryLogisticsRows.IndustryLogisticsRow row, List<IndustryView.Line> lines, UnaryOperator<String> resourceName) {
        long days = row.ledger() == null || row.ledger().needDays() == 0 ? HISTORY_DAYS : row.ledger().needDays();
        var detail = new ArrayList<>(List.of(difference(row, 1), missing(row, lines, resourceName)));
        detail.removeIf(String::isEmpty);
        return ProtocolTooltip.delayed(format("LOGISTICS_BALANCE", Map.of("DAYS", days, "EQUIPMENT", row.name(), "BALANCE", row.balance())), "\n\n", String.join("\n", detail));
    }
    private static String missing(IndustryLogisticsRows.IndustryLogisticsRow row, List<IndustryView.Line> lines, UnaryOperator<String> resourceName) {
        var ids = row.models().stream().map(IndustryView.Equipment::id).toList();
        var names = row.resources().keySet().stream().filter(resource -> lines.stream().anyMatch(line -> ids.contains(line.equipment()) && line.missingResources().contains(resource))).map(resourceName).toList();
        if (names.isEmpty()) return "";
        String listed = names.size() == 1 ? names.getFirst() : String.join(", ", names.subList(0, names.size() - 1)) + " " + UiCommandLabels.text("AND", "") + " " + names.getLast();
        return format("LOGISTICS_LOW_ON_RESOURCE", Map.of("EQUIPMENT", row.name(), "RESOURCES", listed));
    }
    private static String inStock(IndustryLogisticsRows.IndustryLogisticsRow row) {
        long stock = row.inStock();
        String name = row.name();
        String head = strip(stock == 0 ? format("LOGISTICS_INSTOCK_BALANCED", Map.of("EQUIPMENT", name))
                : format(stockKey(stock > 0 ? "LOGISTICS_INSTOCK_SURPLUS" : "LOGISTICS_INSTOCK_DEFICIT", stock), Map.of("EQUIPMENT", name, "INSTOCK", stock)));
        head += storage("PRODUCTION_POOL", row.stockpile()) + storage("DEPLOYMENT", -row.deploying())
                + storage(row.aircraft() ? "AIR_REINFORCEMENT" : "ARMY_REINFORCEMENT", row.deploying() - row.demand());
        return ProtocolTooltip.delayed(head, "\n\n", stock >= 0 ? "" : row.daily() <= 0 ? format("LOGISTICS_ESTIMATED_NO_PRODUCTION", Map.of("EQUIPMENT", name))
                : format("LOGISTICS_ESTIMATED_NO_SHORTAGE", Map.of("EQUIPMENT", name, "DAYS", (long) Math.ceil(-stock / row.daily()))));
    }
    private static String storage(String kind, long amount) { return amount == 0 ? "" : "\n" + format("LOGISTICS_STORAGE_" + kind, Map.of("AMOUNT", amount)); }
    private static String strip(String text) { return text.replaceAll("^\\n+|\\n+$", ""); }
    static String resource(IndustryLogisticsRows.IndustryLogisticsRow row, String resource, String resourceName, List<IndustryView.Line> lines, Map<String, IndustryView.Equipment> equipment) {
        var ids = row.models().stream().map(IndustryView.Equipment::id).toList();
        var parts = new ArrayList<String>();
        parts.add(strip(format("LOGISTICS_RESOURCE", Map.of("EQUIPMENT", row.name(), "RESOURCE", resourceName))));
        long others = lines.stream().filter(line -> !ids.contains(line.equipment()) && line.operatingFactories() > 0 && uses(line, resource, equipment.get(line.equipment()))).count();
        if (others > 0) parts.add(format("LOGISTICS_RESOURCE_OTHER_LINES", Map.of("EQUIPMENT", row.name(), "LINES", others, "RESOURCE", resourceName)));
        if (lines.stream().anyMatch(line -> ids.contains(line.equipment()) && line.missingResources().contains(resource)))
            parts.add(format("LOGISTICS_RESOURCE_SHORTAGE", Map.of("EQUIPMENT", row.name(), "RESOURCE", resourceName)));
        return String.join("\n", parts);
    }
    private static boolean uses(IndustryView.Line line, String resource, IndustryView.Equipment equipment) {
        var resources = line.conversion() != null && line.conversion().source() != null ? line.conversion().resources() : equipment == null ? Map.<String,Double>of() : equipment.resources();
        return resources.getOrDefault(resource, 0.0) > 0;
    }
    static String shortage(String resourceName, double have, double need, Map<String,Double> branches) {
        var parts = new ArrayList<String>();
        parts.add(format("LOGISTICS_RESOURCES_SUMMERY", Map.of("HAVE", rounded(have), "RESOURCE", resourceName, "NEED", rounded(need))));
        var detail = new ArrayList<String>();
        for (var branch : List.of("LAND", "NAVAL", "AIR")) {
            double value = branches.getOrDefault(branch, 0.0);
            if (value > 0) detail.add(format("LOGISTICS_RESOURCES_" + branch, Map.of("NEED", rounded(value), "RESOURCE", resourceName)));
        }
        if (!detail.isEmpty()) parts.add(String.join("\n", detail));
        parts.add(format("LOGISTICS_RESOURCE_NEED_SUMMERY", Map.of("NEED", rounded(Math.max(0, need - have)), "RESOURCE", resourceName)));
        return String.join("\n\n", parts);
    }
    private static String rounded(double value) { return ProtocolNumberBounds.fixed(value, value == Math.rint(value) ? 0 : 1); }
    static String variant(IndustryView.Equipment equipment, List<IndustryView.Line> lines) {
        var producing = lines.stream().filter(line -> line.equipment().equals(equipment.id())).toList();
        double weekly = producing.stream().mapToDouble(IndustryView.Line::daily).sum() * 7;
        var text = new StringBuilder("§e").append(equipment.name()).append("§f");
        IndustryProductionTooltips.appendStats(text, equipment);
        text.append(ProtocolTooltip.DELAYED).append("\n\n").append(format("LOGISTICS_AMOUNT_PRODUCTION_LINES", Map.of("NUMBER", (long) producing.size(), "AMOUNT", weekly)));
        return text.toString();
    }
    static String deleteTitle() { return text("LOGISTICS_DELETE_EQUIPMENT_CONFIRM_TITLE"); }
    static String deleteBody(String equipment, long days) { return strip(format("LOGISTICS_DELETE_EQUIPMENT_CONFIRM_DESC", Map.of("EQUIPMENT", equipment, "NUM_DAYS", days))); }
    static String percent(double value) { return ProtocolNumberBounds.percent(value, 0); }
}
