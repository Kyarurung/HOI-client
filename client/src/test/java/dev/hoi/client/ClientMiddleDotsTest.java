package dev.hoi.client;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

class ClientMiddleDotsTest {
    private static final Pattern LITERAL = Pattern.compile("\"\"\"[\\s\\S]*?\"\"\"|\"(?:\\\\.|[^\"\\\\\\n])*\"|'(?:\\\\.|[^'\\\\\\n])'");
    @Test void playerVisibleStringsNeverGainAnInventedMiddleDot() throws IOException {
        var root = Path.of("").toAbsolutePath().getParent();
        var found = new ArrayList<String>();
        for (String module : List.of("client", "protocol")) try (var files = Files.walk(root.resolve(module + "/src/main/java"))) {
            for (var file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String path = root.relativize(file).toString().replace('\\', '/');
                LITERAL.matcher(Files.readString(file)).results().map(java.util.regex.MatchResult::group)
                        .filter(text -> text.contains("·") || text.toLowerCase(Locale.ROOT).contains("\\u00b7")).forEach(text -> found.add(path + "\t" + text));
            }
        }
        for (String module : List.of("client", "protocol")) {
            var metadata = root.resolve(module + "/src/main/resources/fabric.mod.json");
            if (Files.exists(metadata)) assertFalse(Files.readString(metadata).contains("·"), metadata.toString());
        }
        List<String> allowed;
        try (var input = Objects.requireNonNull(ClientMiddleDotsTest.class.getResourceAsStream("/client-middle-dots.tsv"))) {
            allowed = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().map(line -> line.split("\t", 2)[1]).sorted().toList();
        }
        found.sort(null);
        var added = new ArrayList<>(found); allowed.forEach(added::remove);
        var removed = new ArrayList<>(allowed); found.forEach(removed::remove);
        assertTrue(added.isEmpty() && removed.isEmpty(), "새 가운뎃점 글: " + added + "\nclient-middle-dots.tsv 목록에서 지울 글: " + removed);
    }
}
