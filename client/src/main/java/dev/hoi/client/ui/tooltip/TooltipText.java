package dev.hoi.client.ui.tooltip;

import java.math.BigDecimal;
import java.util.regex.Pattern;

public final class TooltipText {
    private static final Pattern NUMBER = Pattern.compile("(?:(?<![A-Za-z0-9_:/.§-])|(?<=§[0-9a-fA-F]))[+-]?\\d+(?:,\\d{3})*(?:\\.\\d+)?(?![A-Za-z0-9_:/.-])");
    static final Pattern COLORS = Pattern.compile("(?i)§(#[0-9a-f]{6}|[0-9a-fk-or])");
    private static final Pattern CODES = Pattern.compile("§(?:#[0-9a-fA-F]{6}|.)");
    private static final Pattern SEPARATOR = Pattern.compile("[\\p{Pd}─━═ㅡᅳ−_=~～]{3,}");
    private TooltipText() {}
    public static String sections(String... paragraphs) {
        return java.util.Arrays.stream(paragraphs).filter(value->value!=null&&!value.isBlank()).collect(java.util.stream.Collectors.joining("\n\n"));
    }
    public static String sourceSpacing(String text) {
        var lines=java.util.Arrays.stream(text.split("\\R",-1)).map(line->blank(line)?"":line).toList();
        return String.join("\n",collapseBlankLines(lines,String::isEmpty));
    }
    public static <T> java.util.List<T> collapseBlankLines(java.util.List<T> lines,java.util.function.Predicate<T> blank) {
        int first=0,last=lines.size()-1;
        while(first<=last&&blank.test(lines.get(first)))first++;
        while(last>=first&&blank.test(lines.get(last)))last--;
        var result=new java.util.ArrayList<T>();
        boolean previous=false;
        for(int i=0;i<lines.size();i++) {
            boolean empty=blank.test(lines.get(i));
            if(!empty||!previous||i<=first||i>=last)result.add(lines.get(i));
            previous=empty;
        }
        return java.util.List.copyOf(result);
    }
    public static java.util.List<String> colorLines(String text) {
        var lines=new java.util.ArrayList<String>();
        String active="";
        for(String line:greys(text).split("\\R",-1)) {
            lines.add(line.isEmpty()||line.startsWith("[image:")||line.startsWith("[caption:")?line:active+line);
            var codes=COLORS.matcher(line);
            while(codes.find()) {
                String code=codes.group(1);
                if(code.equalsIgnoreCase("r"))active="";
                else if(code.startsWith("#")||code.matches("(?i)[0-9a-f]"))active=codes.group();
                else active+=codes.group();
            }
        }
        return java.util.List.copyOf(lines);
    }
    public static String uncolored(String text) { return CODES.matcher(text).replaceAll(""); }
    public static String greys(String text) { return text.replace("§g","§#B0B0B0").replace("§L","§#A2B9CF"); }
    public static String outerColors(String text) {
        var codes=CODES.matcher(text).results().toList();
        var closed=new java.util.BitSet();int closes=0;
        for(int i=codes.size()-1;i>=0;i--) {
            if(codes.get(i).group().equals("§!"))closes++;
            else if(closes>0){closed.set(i);closes--;}
        }
        var open=new java.util.ArrayDeque<String>();var result=new StringBuilder();int end=0;
        for(int i=0;i<codes.size();i++) {
            String code=codes.get(i).group();
            if(code.equals("§!")) {open.poll();if(!open.isEmpty())code=open.peek();}
            else if(closed.get(i))open.push(code);
            else open.clear();
            result.append(text,end,codes.get(i).start()).append(code);end=codes.get(i).end();
        }
        return result.append(text,end,text.length()).toString();
    }
    public static boolean blank(String line) { String plain=CODES.matcher(line).replaceAll("").replaceAll("(?U)\\s","");return plain.isEmpty()||SEPARATOR.matcher(plain).matches(); }
    public static boolean visible(String line) {
        String plain=CODES.matcher(line).replaceAll("").strip();
        if(plain.isEmpty())return false;
        if(plain.startsWith("[image:") || plain.contains("/") || plain.matches(".*\\d{4}[-.]\\d.*"))return true;
        var values=NUMBER.matcher(plain);
        boolean found=false;
        while(values.find()) {
            found=true;
            if(new BigDecimal(values.group().replace(",", "")).signum()!=0)return true;
        }
        return !found;
    }
    public static String spacing(String text) {
        var result=new StringBuilder();
        boolean separator=false;
        for(String line:text.split("\\R",-1)) {
            if(blank(line)){separator=!result.isEmpty();continue;}
            if(!result.isEmpty())result.append(separator?"\n\n":"\n");
            result.append(line);separator=false;
        }
        return result.toString();
    }
    public static String format(String text) {
        boolean space=false,terrain=text.contains("이 지형 유형에서의 이동 비용")||text.contains("보급 경로:")||text.contains("민간인 인구");
        var result=new StringBuilder();
        for(String line:text.split("\\R",-1)) {
            if(blank(line)){space=!result.isEmpty();continue;}
            if(text.contains("보급 경로:")&&CODES.matcher(line).replaceAll("").replaceAll("£[A-Za-z0-9_]+(?:\\|[0-9]+)?", "").strip().matches("기본:\\s*[+-]?0(?:\\.0+)?"))continue;
            if(!terrain&&!visible(line))continue;
            if(!result.isEmpty())result.append(space?"\n\n":"\n");
            result.append(line);space=false;
        }
        return result.toString();
    }
}
