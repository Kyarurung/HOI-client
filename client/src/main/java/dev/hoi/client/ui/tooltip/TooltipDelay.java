package dev.hoi.client.ui.tooltip;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.util.Util;

public final class TooltipDelay {
    public static final char MARK = dev.hoi.protocol.ProtocolTooltip.DELAYED.charAt(0);
    public static final long DELAY = 1000;
    private static final Pattern CHANGING = Pattern.compile("§.|[-+0-9.,%]");
    private static final Map<Tooltip, Detail> FULL = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<String, long[]> HOVERS = new HashMap<>();
    private record Detail(Tooltip full, String key) {}
    private TooltipDelay() {}
    public static boolean delayed(String text) { return text != null && text.indexOf(MARK) >= 0; }
    public static String summary(String text) {
        int at = text.indexOf(MARK);
        return at < 0 ? text : text.substring(0, at).replaceAll("(?:\\n(?:§[0-9A-Za-z!])*)+$", "");
    }
    public static String full(String text) { return text.replace(String.valueOf(MARK), ""); }
    public static String visible(String text) { return delayed(text) ? visible(key(text), text) : text; }
    public static String visible(String key, String text) { return !delayed(text) ? text : ready(key) ? full(text) : summary(text); }
    private static String key(String text) { return CHANGING.matcher(text).replaceAll(""); }
    private static boolean ready(String key) {
        long now = Util.getMillis();
        HOVERS.values().removeIf(hover -> now - hover[1] > 250);
        var hover = HOVERS.computeIfAbsent(key, id -> new long[]{now, now});
        hover[1] = now;
        return now - hover[0] >= DELAY;
    }
    static Tooltip pair(String text, Tooltip summary, Tooltip full) { FULL.put(summary, new Detail(full, key(text))); return summary; }
    public static Tooltip full(Tooltip summary) {
        var detail = summary == null ? null : FULL.get(summary);
        return detail == null ? null : detail.full();
    }
    public static Tooltip visible(Tooltip summary, String place) {
        var detail = FULL.get(summary);
        return detail != null && ready(place + detail.key()) ? detail.full() : summary;
    }
}
