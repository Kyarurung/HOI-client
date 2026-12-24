package dev.hoi.client.map;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MapModeToggleTest {
    private static final List<MapModeToggle> FIRST=on();
    @TempDir Path folder;
    private static List<MapModeToggle> on(){return Arrays.stream(MapModeToggle.values()).filter(MapModeToggle::on).toList();}
    private static void only(List<MapModeToggle> wanted){for(var toggle:MapModeToggle.values())if(toggle.on()!=wanted.contains(toggle))toggle.flip();}
    private static Properties read(Path file) throws IOException {var saved=new Properties();try(var reader=Files.newBufferedReader(file)){saved.load(reader);}return saved;}
    @AfterEach void restore(){MapModeToggle.load(folder.resolve("restored"));only(FIRST);}
    @Test void theMapStartsLikeTheOriginal(){assertEquals(List.of(),FIRST);}
    @Test void onlyTheChoicesTheOriginalKeepsAreSaved() throws IOException {
        var file=folder.resolve("hoi-map.properties");MapModeToggle.load(file);only(Arrays.asList(MapModeToggle.values()));
        assertEquals(Map.of("counter_colors","true","allied_plans","true","day_night","true"),read(file));
        MapModeToggle.load(folder.resolve("other"));only(List.of());MapModeToggle.load(file);
        assertEquals(List.of(MapModeToggle.COUNTRY_COLORS,MapModeToggle.ALLIED_PLANS,MapModeToggle.NIGHT),on());
        MapModeToggle.ALLIED_PLANS.flip();assertEquals(Map.of("counter_colors","true","allied_plans","false","day_night","true"),read(file));
    }
    @Test void aFileThatCannotBeReadIsLeftAlone() throws IOException {
        var file=folder.resolve("hoi-map.properties");String broken="counter_colors=true\nallied_plans=\\u12";Files.writeString(file,broken);
        MapModeToggle.load(file);assertEquals(FIRST,on());MapModeToggle.COUNTRY_COLORS.flip();assertTrue(MapModeToggle.COUNTRY_COLORS.on());assertEquals(broken,Files.readString(file));
    }
}
