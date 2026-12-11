package dev.hoi.client.ui.tooltip;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;

public final class TooltipWrap {
    private static final String COMMAS = ",，、", SEMICOLONS = ";；", COLONS = ":：", TRAILING = ".,:;!?，、；：", CLOSERS = "\"'”’」』)]", QUOTES = "\"'“”‘’「」『』()[]", DEPENDENT = "수것등때중간뿐채줄바데적듯및후뒤전내외", LINKED = "해여어아워와줘봐져쳐춰려켜혀겨뎌셔펴껴", VALUES = "0123456789+-−±";
    private static final String[] CLAUSE = {"며", "지만", "으나", "거나", "면서", "아서", "어서", "해서", "여서", "해도", "어도", "아도", "으니", "이니", "니까", "는데", "은데", "인데", "므로", "듯이", "으면", "하면", "되면", "다면", "라면", "려면", "르면", "하고", "되고", "이고", "있고", "없고", "않고", "리고", "지고", "키고", "우고", "내고", "들고", "르고", "주고", "나고", "치고", "가고", "더라도", "지라도", "아니라", "가운데"};
    private static final String[] PHRASE = {"하여", "되어", "위해", "통해", "따라", "인해", "의해", "때문에", "덕분에", "동안", "경우", "이후", "로써"};
    private static final String[] TIGHT = {"의", "적", "한", "할", "된", "될", "던", "하는", "있는", "없는", "되는", "않는"};
    private static final String[] AUXILIARY = {"있", "없", "않", "싶", "못", "왔", "나서", "말았"};
    private static final String[] ADNOMINAL = {"적인", "중인", "로운", "러운", "까운", "려운", "거운", "놀라운", "다운", "두운", "모든", "만든", "많은", "같은", "높은", "않은", "좋은", "깊은", "붉은", "젊은", "받은", "얻은", "낡은", "넓은", "잃은", "짧은", "낮은", "있을", "않을", "없을", "했을", "지난", "어난", "청난", "끝난", "어진", "가진", "려진", "해진", "겨진", "러진", "라진", "빠진", "워진", "버린", "열린", "어린", "른", "떤", "랜", "런", "친", "힌", "킨", "낸", "춘", "온", "긴", "룬", "끈", "뀐", "이라는", "하라는", "하려는", "키려는", "으려는", "보이는", "들이는", "시키는", "지키는", "어지는", "해지는", "가오는", "여주는", "아가는", "어가는", "나가는", "빛나는", "만드는", "맞서는", "싸우는", "끄는", "르는", "불리는"};
    private static final String[] HELPERS = {"있", "주었", "주는", "주고", "주지", "주기", "주길", "주어", "주겠", "주시", "주십", "주세", "주던", "주며", "주면", "줘", "줬", "드리", "드린", "드릴", "드렸", "드려", "버리", "버린", "버릴", "버렸", "버려", "두는", "두고", "두지", "두었", "두어", "두기", "두겠", "뒀", "놓", "보는", "보지", "보기", "보았", "봤", "보시", "보신", "보십", "보세", "보겠", "보아", "봐", "보이", "보였", "왔", "오는", "오고", "오던", "오지", "오기", "오면", "오며", "와서", "가는", "가고", "갔", "가며", "가면", "가던", "가기", "가겠", "내는", "내고", "냈", "내지", "내기", "내었", "내겠"};
    private static final Set<String> CONJUNCTIONS = Set.of("그리고", "그러나", "하지만", "그래서", "따라서", "그러므로", "그런데", "또한", "그렇지만", "그러면", "다만"), JOINERS = Set.of("또는", "혹은", "및");
    private static final Set<String> MODIFIERS = Set.of("남은", "살아남은", "작은", "입은", "나은", "검은", "여러", "어느", "무슨", "온갖", "각종", "해당", "다음", "이번", "주요", "번째");
    private static final Set<String> POSTPOSITIONS = Set.of("대한", "관한", "의한", "따른", "대해", "관해", "의해", "따라", "위한", "위해", "통한", "통해", "인한", "인해", "대하여", "관하여", "의하여", "위하여", "통하여", "인하여", "대해서", "관해서", "비해", "비하여", "향한", "향해", "걸친", "걸쳐", "관련된", "관련한", "불구하고");
    private static final Set<String> HELPER_WORDS = Set.of("온", "올", "간", "갈", "둔", "둘", "본", "볼", "준", "줄", "낸", "낼");
    private TooltipWrap() {}
    public static List<FormattedCharSequence> split(Font font, FormattedText text, int width) {
        var lines = font.split(text, width);
        String raw = text.getString();
        int hard = 1;
        for (int i = 0; i < raw.length(); i++) if (raw.charAt(i) == '\n') hard++;
        if (lines.size() <= hard) return lines;
        var plain = new StringBuilder(raw.length());
        var styles = new Style[raw.length()];
        int[] owner = new int[raw.length()], offset = new int[raw.length()];
        var parts = new ArrayList<StringBuilder>();
        var partStyles = new ArrayList<Style>();
        text.visit((partStyle, part) -> {
            int number = parts.size();
            parts.add(new StringBuilder(part));
            partStyles.add(partStyle);
            StringDecomposer.iterateFormatted(part, 0, partStyle, Style.EMPTY, (index, style, code) -> {
                for (int unit = 0, units = Character.charCount(code); unit < units; unit++) {
                    int at = plain.length() + unit;
                    styles[at] = style;
                    owner[at] = number;
                    offset[at] = index + unit;
                }
                plain.appendCodePoint(code);
                return true;
            });
            return Optional.empty();
        }, Style.EMPTY);
        var splitter = font.getSplitter();
        int length = plain.length();
        for (int start = 0; start <= length;) {
            int end = plain.indexOf("\n", start);
            if (end < 0) end = length;
            String line = plain.substring(start, end);
            float[] advance = new float[line.length()];
            for (int i = 0; i < advance.length; i += Character.charCount(line.codePointAt(i))) advance[i] = splitter.stringWidth(FormattedCharSequence.codepoint(line.codePointAt(i), styles[start + i]));
            String wrapped = wrap(line, advance, width);
            for (int i = 0, j = 0; j < wrapped.length(); i++, j++) {
                if (wrapped.charAt(j) != '\n') continue;
                parts.get(owner[start + i]).setCharAt(offset[start + i], '\n');
                while (i + 1 < line.length() && line.charAt(i + 1) == ' ') {
                    i++;
                    parts.get(owner[start + i]).setCharAt(offset[start + i], '\0');
                }
            }
            start = end + 1;
        }
        var result = Component.empty();
        for (int i = 0; i < parts.size(); i++) result.append(Component.literal(parts.get(i).toString().replace("\0", "")).withStyle(partStyles.get(i)));
        return font.split(result, width);
    }
    static String wrap(String line, float[] advance, float limit) {
        int length = line.length(), count = 0, index = 0;
        float[] sum = new float[length + 1];
        for (int i = 0; i < length; i++) sum[i + 1] = sum[i] + advance[i];
        int[] from = new int[length / 2 + 1], to = new int[length / 2 + 1];
        while (index < length && line.charAt(index) == ' ') index++;
        while (index < length) {
            int end = line.indexOf(' ', index);
            if (end < 0) end = length;
            from[count] = index;
            to[count++] = end;
            index = end;
            while (index < length && line.charAt(index) == ' ') index++;
        }
        if (count < 2 || sum[to[count - 1]] <= limit) return line;
        int[] gap = new int[count], cost = new int[count + 1], lines = new int[count + 1], next = new int[count];
        for (int i = 0; i + 1 < count; i++) gap[i] = cost(line.substring(from[i], to[i]), line.substring(from[i + 1], to[i + 1]));
        for (int i = count - 1; i >= 0; i--) {
            float left = i == 0 ? 0 : sum[from[i]];
            int interior = 9;
            cost[i] = Integer.MAX_VALUE;
            for (int j = i; j < count; j++) {
                float width = sum[to[j]] - left;
                if (j > i && width > limit) break;
                if (j > i) interior = Math.min(interior, gap[j - 1]);
                boolean last = j == count - 1;
                int value = cost[j + 1] + (last ? 0 : gap[j]) + (width * 4 >= limit ? 0 : last ? 1 : 4) + (!last && interior <= 1 && interior < gap[j] ? 2 : 0);
                if (value < cost[i] || value == cost[i] && lines[j + 1] + 1 <= lines[i]) {
                    cost[i] = value;
                    lines[i] = lines[j + 1] + 1;
                    next[i] = j;
                }
            }
        }
        var result = new StringBuilder(length);
        for (int i = 0; i < count; i = next[i] + 1) {
            if (i > 0) result.append('\n');
            result.append(line, i == 0 ? 0 : from[i], to[next[i]]);
        }
        return result.toString();
    }
    static int cost(String word, String next) {
        String bare = trimEnd(word, CLOSERS), core = trim(trimEnd(bare, TRAILING)), following = trim(trimEnd(next, TRAILING));
        char last = bare.isEmpty() ? ' ' : bare.charAt(bare.length() - 1);
        if (SEMICOLONS.indexOf(last) >= 0) return 0;
        boolean clause = clause(core), phrase = core.length() == 1 ? "때후뒤".contains(core) : ends(core, PHRASE);
        if (COMMAS.indexOf(last) >= 0) return clause || phrase ? 0 : 2;
        if (CONJUNCTIONS.contains(following)) return 1;
        if (clause || phrase) return starts(following, AUXILIARY) ? 4 : clause ? 1 : 2;
        if (COLONS.indexOf(last) >= 0) return !next.isEmpty() && VALUES.indexOf(next.charAt(0)) >= 0 ? 4 : 2;
        if (word.endsWith(")") || word.endsWith("]") || next.startsWith("(") || next.startsWith("[")) return 2;
        if (CONJUNCTIONS.contains(core) || JOINERS.contains(core) || core.length() == 1 || following.length() == 1 && DEPENDENT.contains(following) || ends(core, TIGHT) || adnominal(core) || following.startsWith("것") || POSTPOSITIONS.contains(following) || helper(core, following)) return 4;
        return !core.isEmpty() && !following.isEmpty() && core.charAt(core.length() - 1) < 128 && Character.isLetterOrDigit(core.charAt(core.length() - 1)) && hangul(following.charAt(0)) ? 4 : 3;
    }
    private static boolean clause(String core) {
        int length = core.length();
        if (length < 2 || !hangul(core.charAt(length - 1)) || !hangul(core.charAt(length - 2)) || CONJUNCTIONS.contains(core)) return false;
        return ends(core, CLAUSE) || core.charAt(length - 1) == '고' && (core.charAt(length - 2) - 0xAC00) % 28 == 20;
    }
    private static boolean adnominal(String core) {
        int length = core.length();
        if (length < 2) return false;
        if (MODIFIERS.contains(core) || ends(core, ADNOMINAL) || core.charAt(length - 1) == '는' && batchim(core.charAt(length - 2))) return true;
        return length > 2 && core.endsWith("다는") && (batchim(core.charAt(length - 3)) || core.charAt(length - 3) == '하');
    }
    private static boolean helper(String core, String following) {
        int length = core.length();
        if (length < 2 || !hangul(core.charAt(length - 2))) return false;
        if (core.charAt(length - 1) == '지') return starts(following, AUXILIARY);
        return LINKED.indexOf(core.charAt(length - 1)) >= 0 && (HELPER_WORDS.contains(following) || starts(following, HELPERS));
    }
    private static boolean batchim(char value) {
        return hangul(value) && (value - 0xAC00) % 28 != 0;
    }
    private static boolean hangul(char value) {
        return value >= 0xAC00 && value <= 0xD7A3;
    }
    private static boolean ends(String value, String[] endings) {
        for (String ending : endings) if (value.endsWith(ending)) return true;
        return false;
    }
    private static boolean starts(String value, String[] prefixes) {
        for (String prefix : prefixes) if (value.startsWith(prefix)) return true;
        return false;
    }
    private static String trimEnd(String value, String marks) {
        int end = value.length();
        while (end > 0 && marks.indexOf(value.charAt(end - 1)) >= 0) end--;
        return value.substring(0, end);
    }
    private static String trim(String value) {
        int start = 0, end = value.length();
        while (start < end && QUOTES.indexOf(value.charAt(start)) >= 0) start++;
        while (end > start && QUOTES.indexOf(value.charAt(end - 1)) >= 0) end--;
        return value.substring(start, end);
    }
}
