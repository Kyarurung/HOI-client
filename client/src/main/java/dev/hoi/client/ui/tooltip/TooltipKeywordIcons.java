package dev.hoi.client.ui.tooltip;

import com.google.gson.JsonParser;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

public final class TooltipKeywordIcons {
    static final FontDescription FONT = new FontDescription.Resource(Identifier.fromNamespaceAndPath("hoi", "keywords"));
    static final FontDescription FLAGS = new FontDescription.Resource(Identifier.fromNamespaceAndPath("hoi", "decision_flags"));
    private static final FontDescription SMALL_FLAGS = new FontDescription.Resource(Identifier.fromNamespaceAndPath("hoi", "native_flags"));
    private record TooltipIconBinding(String label, String glyph) {}
    private static List<TooltipIconBinding> bindings;
    private static Map<String,String> tokens=Map.of(),flags;
    private static final java.util.regex.Pattern TOKENS = java.util.regex.Pattern.compile("£([A-Za-z0-9_]+(?:\\|[0-9]+)?)(?:(?<=\\|[0-9]{1,4})\\.+)?£?|\\[([A-Z][A-Z0-9]{2})\\.GetFlag\\]|@([A-Z][A-Z0-9]{2})(?![A-Za-z0-9_])");
    private TooltipKeywordIcons() {}
    public static boolean picture(FontDescription font) { return FONT.equals(font) || FLAGS.equals(font); }
    public static boolean smallFlag(FontDescription font) { return SMALL_FLAGS.equals(font); }
    public static Component smallFlags(Component text) {
        var result = Component.empty();
        text.visit((style, part) -> {
            result.append(Component.literal(part).withStyle(FLAGS.equals(style.getFont()) ? style.withFont(SMALL_FLAGS) : style));
            return Optional.empty();
        }, net.minecraft.network.chat.Style.EMPTY);
        return result;
    }
    public static void clear() { bindings = null; tokens=Map.of(); flags=null; }
    public static String plain(String text) { return TOKENS.matcher(text).replaceAll("").replaceAll("^\\s+", ""); }
    public static boolean tokens(String text) { return (text.contains("£")||text.contains("@")||text.contains(".GetFlag]"))&&TOKENS.matcher(text).find(); }
    public static Component decorateLines(Component text) {
        return decorateLines(text, true);
    }
    public static Component decorateLines(Component text, boolean inferIcons) {
        var result = Component.empty();
        var line = new net.minecraft.network.chat.MutableComponent[]{Component.empty()};
        text.visit((style, part) -> {
            String[] parts = part.split("\\R", -1);
            for (int i = 0; i < parts.length; i++) {
                if (i > 0) {
                    result.append(decorateSource(line[0], inferIcons)).append("\n");
                    line[0] = Component.empty();
                }
                line[0].append(Component.literal(parts[i]).withStyle(style));
            }
            return Optional.empty();
        }, net.minecraft.network.chat.Style.EMPTY);
        return Tooltips.sourceSpacing(result.append(decorateSource(line[0], inferIcons)));
    }
    private static Component decorateSource(Component text, boolean inferIcons) {
        if(!tokens(text.getString()))return inferIcons ? decorate(text) : text;
        if(bindings==null)bindings=load();
        if(flags==null)flags=flags();
        var result=Component.empty();
        var matcher=TOKENS.matcher(text.getString());
        int start=0;
        while(matcher.find()) {
            appendRange(result,text,start,matcher.start());
            String country=matcher.group(2)!=null?matcher.group(2):matcher.group(3);
            if(country!=null) {
                String flag=flags.get(country);
                if(flag!=null)result.append(Component.literal(flag).withStyle(s->s.withFont(FLAGS).withColor(0xFFFFFF).withBold(false).withItalic(false)));
                else if(matcher.group(3)!=null)appendRange(result,text,matcher.start(),matcher.end());
                start=matcher.end();
                continue;
            }
            String token=matcher.group(1).replaceFirst("^GFX_","");
            if(token.matches("flag_[A-Z][A-Z0-9]{2}.*")) {
                String flag=flags.get(token.substring(5,8));
                if(flag!=null)result.append(Component.literal(flag).withStyle(s->s.withFont(FLAGS).withColor(0xFFFFFF).withBold(false).withItalic(false)));
                start=token.length()>8?matcher.start(1)+8:matcher.end();
                continue;
            }
            String glyph=tokens.get(token.equals("pol_power_icon")?"pol_power":token);
            if(glyph!=null)result.append(Component.literal(glyph).withStyle(s->s.withFont(FONT).withColor(0xFFFFFF).withBold(false).withItalic(false)));
            start=matcher.end();
        }
        appendRange(result,text,start,text.getString().length());
        return result;
    }
    private static void appendRange(net.minecraft.network.chat.MutableComponent result,Component text,int start,int end) {
        int[] position={0};
        text.visit((style,part)->{
            int from=Math.max(0,start-position[0]),to=Math.min(part.length(),end-position[0]);
            if(from<to)result.append(Component.literal(part.substring(from,to)).withStyle(style));
            position[0]+=part.length();
            return Optional.empty();
        },net.minecraft.network.chat.Style.EMPTY);
    }
    public static Component decorate(Component text) {
        if(text.visit((style,part)->FONT.equals(style.getFont())?Optional.of(true):Optional.empty(),net.minecraft.network.chat.Style.EMPTY).isPresent())return text;
        if (bindings == null) bindings = load();
        String label = text.getString().replaceAll("§.", "").stripLeading();
        if (label.matches("에너지 농장[:：]?") || label.contains("자원 사보타주:")) return text;
        for (var binding : bindings) {
            if (!label.startsWith(binding.label())) continue;
            int end = binding.label().length();
            if (label.length() > end && !Character.isWhitespace(label.charAt(end)) && label.charAt(end) != ':' && label.charAt(end) != '：') continue;
            var trimmed = Component.empty();
            boolean[] leading = {true};
            text.visit((style, part) -> {
                String value = leading[0] ? part.stripLeading() : part;
                if (!value.isEmpty()) leading[0] = false;
                trimmed.append(Component.literal(value).withStyle(style));
                return Optional.empty();
            }, net.minecraft.network.chat.Style.EMPTY);
            return Component.empty().append(Component.literal(binding.glyph()).withStyle(s -> s.withFont(FONT).withColor(0xFFFFFF).withBold(false).withItalic(false)))
                    .append(Component.literal(" ")).append(trimmed);
        }
        return text;
    }
    private static Map<String,String> flags() {
        var resource = Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("hoi", "ui/decision_flags.json"));
        if (resource.isEmpty()) return Map.of();
        try (var input = resource.get().open()) {
            byte[] data = input.readNBytes(262145);
            if (data.length > 262144) return Map.of();
            var root = JsonParser.parseString(new String(data, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            if (root.get("version").getAsInt() != 1 || !(root.get("flags") instanceof com.google.gson.JsonObject entries)) return Map.of();
            var result = new HashMap<String,String>();
            for (var entry : entries.entrySet()) {
                String glyph = entry.getValue().getAsString();
                if (entry.getKey().matches("[A-Z][A-Z0-9]{2}") && glyph.length() == 1 && glyph.charAt(0) >= 0xe000 && glyph.charAt(0) <= 0xf8ff) result.put(entry.getKey(), glyph);
            }
            return Map.copyOf(result);
        } catch (Exception invalidPack) { return Map.of(); }
    }
    private static List<TooltipIconBinding> load() {
        var resource = Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("hoi", "ui/keyword_icons.json"));
        if (resource.isEmpty()) return List.of();
        try (var input = resource.get().open()) {
            byte[] data = input.readNBytes(1048577);
            if (data.length > 1048576) return List.of();
            var root = JsonParser.parseString(new String(data, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            if (root.get("version").getAsInt() != 1) return List.of();
            var result = new ArrayList<TooltipIconBinding>();
            var sourceTokens=new HashMap<String,String>();
            for (var value : root.getAsJsonArray("bindings")) {
                var row = value.getAsJsonObject(); String glyph = row.get("glyph").getAsString();
                if (glyph.length() != 1 || glyph.charAt(0) < 0xe000 || glyph.charAt(0) > 0xf8ff) return List.of();
                if(row.has("icon"))sourceTokens.put(row.get("icon").getAsString(),glyph);
                if(!row.has("source_key")||!row.get("source_key").getAsString().startsWith("STAT_"))continue;
                for (var item : row.getAsJsonArray("labels")) {
                    String label = item.getAsString();
                    if (label.isBlank() || label.length() > 80 || result.size() >= 1024) return List.of();
                    result.add(new TooltipIconBinding(label, glyph));
                }
            }
            result.sort(Comparator.comparingInt((TooltipIconBinding b) -> b.label().length()).reversed());
            tokens=Map.copyOf(sourceTokens);
            return List.copyOf(result);
        } catch (Exception invalidPack) { return List.of(); }
    }
}
