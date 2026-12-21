package dev.hoi.client.screen.peace;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

public final class PeaceLabels {
    private PeaceLabels() {}
    public static String fill(Map<String, String> labels, String key, Object... pairs) {
        var values = new HashMap<String, String>();
        for (int i = 0; i + 1 < pairs.length; i += 2) values.put((String)pairs[i], String.valueOf(pairs[i + 1]));
        return format(labels.getOrDefault(key, ""), values);
    }
    static String format(String template, Map<String, String> values) {
        var out = new StringBuilder();
        int i = 0;
        while (i < template.length()) {
            char c = template.charAt(i);
            if (c == '$') {
                int name = i + 1;
                while (name < template.length() && (Character.isLetter(template.charAt(name)) && template.charAt(name) < 128 || template.charAt(name) == '_')) name++;
                int close = name == i + 1 || name >= template.length() ? -1 : template.charAt(name) == '$' ? name : template.charAt(name) == '|' ? template.indexOf('$', name + 1) : -1;
                String value = close < 0 ? null : values.get(template.substring(i + 1, name));
                if (value != null) {
                    out.append(colored(value, template.substring(name, close)));
                    i = close + 1;
                    continue;
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }
    private static String colored(String value, String flags) {
        String code = "";
        for (char flag : flags.toCharArray()) {
            code = switch (flag) {
                case 'H', 'Y' -> "§e";
                case 'R' -> "§c";
                case 'G' -> "§a";
                case '-', '+' -> zero(value) ? "" : value.startsWith("-") == (flag == '-') ? "§a" : "§c";
                default -> "";
            };
            if (!code.isEmpty()) break;
        }
        return code.isEmpty() ? value : code + value + "§r";
    }
    private static boolean zero(String value) { return value.replace("%", "").matches("-?0(\\.0+)?"); }
    public static String number(double value, int digits) {
        return BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP).setScale(digits, RoundingMode.DOWN).toPlainString();
    }
    public static String rounded(double value, int digits) {
        return BigDecimal.valueOf(value).setScale(digits, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
