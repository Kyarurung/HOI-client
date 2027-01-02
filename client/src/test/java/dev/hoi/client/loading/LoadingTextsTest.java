package dev.hoi.client.loading;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class LoadingTextsTest {
    @Test void everyPictureOpens() throws Exception {
        assertEquals(56, LoadingTexts.ALL.images().size());
        assertEquals(56, Set.copyOf(LoadingTexts.ALL.images()).size());
        for (String name : LoadingTexts.ALL.images()) try (var input = LoadingTexts.class.getResourceAsStream("/assets/hoi/loading/" + name + ".jpg")) {
            assertNotNull(input, name);
            var image = ImageIO.read(input);
            assertTrue(image.getWidth() >= 1024 && image.getHeight() >= 576, name + " " + image.getWidth() + "x" + image.getHeight());
        }
    }
    @Test void fontsHoldEveryLetter() throws Exception {
        assertEquals(245, LoadingTexts.ALL.tips().size());
        covered("native_vcr02_16", LoadingTexts.ALL.tips().stream());
        assertEquals(Set.of("LOADING_DATABASES", "LOADING_GUI", "LOADING_HISTORY", "LOADING_MAP_SPRITES"), LoadingTexts.ALL.status().keySet());
        covered("native_vcr02_24", LoadingTexts.ALL.status().values().stream());
    }
    private static void covered(String font, Stream<String> texts) throws Exception {
        var letters = new HashSet<Integer>(List.of((int)'\n'));
        try (var reader = new InputStreamReader(LoadingTexts.class.getResourceAsStream("/assets/hoi/ui/native_fonts.json"), StandardCharsets.UTF_8)) {
            JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject(font).getAsJsonObject("glyphs").entrySet().forEach(shape -> shape.getValue().getAsString().codePoints().forEach(letters::add));
        }
        texts.forEach(text -> text.codePoints().forEach(code -> assertTrue(letters.contains(code), () -> font + " " + Character.toString(code) + ": " + text)));
    }
}
