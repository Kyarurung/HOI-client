package dev.hoi.client.loading;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

record LoadingTexts(List<String> images, List<String> tips, Map<String, String> status) {
    static final LoadingTexts ALL = read();
    private static LoadingTexts read() {
        try (var reader = new InputStreamReader(LoadingTexts.class.getResourceAsStream("/assets/hoi/loading/texts.json"), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, LoadingTexts.class);
        } catch (IOException failure) { throw new UncheckedIOException(failure); }
    }
    static String any(List<String> values) { return values.get(ThreadLocalRandom.current().nextInt(values.size())); }
}
