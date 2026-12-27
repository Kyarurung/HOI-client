package dev.hoi.client.map;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MapSkyRenderTest {
    @TempDir Path folder;
    private MapSkyRender.Pictures read(String colors) throws IOException {
        var file=folder.resolve("assets/hoi/fx/sky.json");Files.createDirectories(file.getParent());if(colors!=null)Files.writeString(file,colors);
        try(var manager=new MultiPackResourceManager(PackType.CLIENT_RESOURCES,List.of(new PathPackResources(new PackLocationInfo("test",Component.literal("test"),PackSource.BUILT_IN,Optional.empty()),folder)))){return MapSkyRender.read(manager);}
    }
    @AfterEach void day(){MapNight.set(0);}
    @Test void theDistantFogRunsFromTheDayHorizonToTheNightHorizon(){
        var fog=new MapSkyRender.Fog(new Vector3f(.6f,.8f,1),new Vector3f(.2f,.4f,.5f));
        assertTrue(new Vector3f(.6f,.8f,1).equals(fog.at(0),1e-6f));assertTrue(new Vector3f(.4f,.6f,.75f).equals(fog.at(.5f),1e-6f));assertTrue(new Vector3f(.2f,.4f,.5f).equals(fog.at(1),1e-6f));
    }
    @Test void aPackWithoutTheWholeSkyKeepsTheOrdinarySky() throws IOException {
        assertNull(read(null));
        assertNull(read("{\"fog\":{\"day\":\"#969baa\",\"night\":\"#465769\"}}"));
        assertNull(read("{\"fog\":{\"day\":\"#969baa\"}}"));
        assertNull(read("{"));
    }
    @Test void outsideTheMapNothingChanges(){assertEquals(0,MapNight.amount());assertFalse(MapSkyRender.shown(null));assertNull(MapSkyRender.fog(null));}
}
