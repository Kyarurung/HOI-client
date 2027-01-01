package dev.hoi.client.map;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MapBlastRenderTest {
    @TempDir Path folder;
    private MapBlastRender.Table read(String table) throws IOException {
        var file=folder.resolve("assets/hoi/fx/nuclear_blast.json");Files.createDirectories(file.getParent());if(table!=null)Files.writeString(file,table);
        try(var manager=new MultiPackResourceManager(PackType.CLIENT_RESOURCES,List.of(new PathPackResources(new PackLocationInfo("test",Component.literal("test"),PackSource.BUILT_IN,Optional.empty()),folder)))){return MapBlastRender.read(manager);}
    }
    private static MapBlastRender.Look at(float seconds){return MapBlastRender.Look.at(seconds,true);}
    @Test void aBlastFlashesTwiceAndTheSecondLightLastsLonger(){
        assertTrue(at(.06f).flash()>.95f);assertEquals(0,at(.13f).flash());assertTrue(at(.52f).flash()>.99f);assertEquals(0,at(1.6f).flash());
        int peaks=0,bright=0;
        for(int tick=1;tick<1000;tick++){float before=at((tick-1)/200f).light(),now=at(tick/200f).light(),after=at((tick+1)/200f).light();if(now>before&&now>=after)peaks++;if(now>.5f)bright++;}
        assertEquals(2,peaks);assertTrue(bright>120,"half as bright for "+bright/200f+" s");
    }
    @Test void everyOtherBlastLightsUpOnce(){
        for(int tick=1;tick<=20;tick++)assertTrue(MapBlastRender.Look.at(tick/200f,false).light()<.01f);
        assertEquals(at(.6f),MapBlastRender.Look.at(.6f,false));
    }
    @Test void theWaveOutrunsTheCloudAndEverythingIsGoneWithTheModel(){
        float before=-1;for(int tick=0;tick<=100;tick++){float now=at(tick/20f).shock();assertTrue(now>before);before=now;}
        assertEquals(22,before,1e-4);assertEquals(0,at(.7f).cloud());assertEquals(1,at(1.4f).cloud(),1e-4);assertEquals(0,at(1).dust());assertTrue(at(2.9f).dust()>.99f);
        var end=at(5);assertEquals(0,end.light()+end.flash()+end.dazzle()+end.ring()+end.cloud()+end.heat()+end.dust());
    }
    @Test void aBlastFarAwayOrBehindTheViewIsWeaker(){
        float near=MapBlastRender.Seen.reach(40,40),far=MapBlastRender.Seen.reach(200,200),behind=MapBlastRender.Seen.reach(-40,40);
        assertTrue(near>.85f&&far<.3f&&behind<near*.4f&&behind>.2f,near+" "+far+" "+behind);
    }
    @Test void theTimesComeFromThePackTable() throws IOException {
        assertNull(read(null));assertNull(read("{}"));
        var table=read("{\"durationTicks\":10,\"scale\":6,\"frames\":[{\"startTick\":0,\"endTickExclusive\":4,\"modelId\":\"hoi:fx/a\"},{\"startTick\":4,\"endTickExclusive\":10,\"modelId\":\"hoi:fx/b\"}]}");
        assertEquals(new MapBlastRender.Frame(4,10),table.frames().get(Identifier.parse("hoi:fx/b")));assertEquals(6,table.size());
    }
    @Test void theAgeFollowsTheShownModelFromWhereTheViewerJoins(){
        var blast=new MapBlastRender.Blast(null,1);blast.show(new MapBlastRender.Frame(40,42),7);
        assertEquals(40,blast.age(7));assertEquals(41.5f,blast.age(8.5f));blast.show(new MapBlastRender.Frame(42,44),10);assertEquals(43,blast.age(10));
        assertEquals(47,blast.age(30));blast.show(new MapBlastRender.Frame(44,46),30);assertEquals(47,blast.age(30));assertEquals(49,blast.age(90));
        blast.show(new MapBlastRender.Frame(0,1),95);assertEquals(0,blast.age(95));
    }
}
