package dev.hoi.client.map.scene;

import dev.hoi.protocol.map.MapAtlasScene.Box;
import dev.hoi.protocol.map.MapAtlasScene.Material;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SceneMeshTest {
    @Test void colocatedOrdinaryAndMissionMovementKeepSeparateTexturesAndIdenticalUvs() {
        var ordinary=new dev.hoi.protocol.commander.CommanderHudPayloads.MovementQuad(1,64,1,2,4,0,.125f,.5f,1,1);
        var mission=new dev.hoi.protocol.commander.CommanderHudPayloads.MovementQuad(1,64,1,2,4,0,.125f,.5f,1,1,dev.hoi.protocol.commander.CommanderHudPayloads.Arrow.MISSION);
        var tiles=SceneMesh.build("hoi:army",List.of(),List.of(ordinary,mission)).tiles();
        assertEquals(2,tiles.size());assertTrue(tiles.stream().allMatch(SceneMesh.SceneTile::movement));
        assertEquals(dev.hoi.protocol.commander.CommanderHudPayloads.Arrow.MOVE,tiles.getFirst().arrow());assertEquals(dev.hoi.protocol.commander.CommanderHudPayloads.Arrow.MISSION,tiles.getLast().arrow());
        assertArrayEquals(tiles.getFirst().vertices(),tiles.getLast().vertices());
        var retreat=new dev.hoi.protocol.commander.CommanderHudPayloads.MovementQuad(1,64,1,2,4,0,.125f,.5f,1,1,dev.hoi.protocol.commander.CommanderHudPayloads.Arrow.RETREAT);
        var third=SceneMesh.build("hoi:army",List.of(),List.of(ordinary,mission,retreat)).tiles();
        assertEquals(3,third.size());assertArrayEquals(third.getFirst().vertices(),third.getLast().vertices());
        assertEquals("hoi:textures/gui/map/retreat_arrow.png",SceneRenderer.movementTexture(third.getLast().arrow()).toString());
    }
    @Test void cubeFacesKeepTheirWindingUvAndNormals() {
        var mesh = SceneMesh.build("hoi:army", List.of(new Box(2, 3, 5, 7, 11, 13, 0, Material.BLACK)));
        var vertices = mesh.tiles().getFirst().vertices();
        assertArrayEquals(new float[]{2, 14, 5, 0, 0, 0, 1, 0, 2, 14, 18, 0, 1, 0, 1, 0,
                9, 14, 18, 1, 1, 0, 1, 0, 9, 14, 5, 1, 0, 0, 1, 0}, Arrays.copyOf(vertices, 32));
        assertEquals(24 * 8, vertices.length);
        for (int face = 0; face < 6; face++) {
            float[] normal = switch (face) {
                case 0 -> new float[]{0, 1, 0}; case 1 -> new float[]{0, -1, 0};
                case 2 -> new float[]{0, 0, -1}; case 3 -> new float[]{0, 0, 1};
                case 4 -> new float[]{-1, 0, 0}; default -> new float[]{1, 0, 0};
            };
            for (int vertex = 0; vertex < 4; vertex++)
                assertArrayEquals(normal, Arrays.copyOfRange(vertices, (face * 4 + vertex) * 8 + 5, (face * 4 + vertex) * 8 + 8));
        }
    }
    @Test void stripesDrawOnlyUpwardQuadsSplitAtStripeTilesWithTileUvs() {
        var vertices=SceneMesh.build("hoi:army",List.of(new Box(-3,64.03f,5,12,.015f,1,0,Material.STRIPES,0x23ffff00))).tiles().getFirst().vertices();
        float y=64.03f+.015f;
        assertArrayEquals(new float[]{-3,y,5,.875f,5/24f,0,1,0,-3,y,6,.875f,.25f,0,1,0,0,y,6,1,.25f,0,1,0,0,y,5,1,5/24f,0,1,0,
                0,y,5,0,5/24f,0,1,0,0,y,6,0,.25f,0,1,0,9,y,6,.375f,.25f,0,1,0,9,y,5,.375f,5/24f,0,1,0},vertices,1e-5f);
    }
    @Test void stripesOfDifferentColoursInOneCellKeepTheirOwnTileAndColour() {
        var tiles=SceneMesh.build("hoi:navy",List.of(new Box(1,64.03f,1,2,.015f,1,0,Material.STRIPES,0x59ffff00),new Box(4,64.03f,1,2,.015f,1,0,Material.STRIPES,0x72ff0000),
                new Box(1,64.03f,3,2,.015f,1,0,Material.STRIPES,0x59ffff00),new Box(6,64.03f,3,2,.015f,1,0,Material.BLACK))).tiles();
        assertEquals(Map.of(0x59ffff00,64,0x72ff0000,32,0,24*8),tiles.stream().collect(java.util.stream.Collectors.toMap(SceneMesh.SceneTile::color,tile->tile.vertices().length)));
        var highlighted=tiles.getFirst().colored(0xffffffff);
        assertEquals(0xffffffff,highlighted.color());assertSame(tiles.getFirst().vertices(),highlighted.vertices());
    }
    @Test void stripesFollowTheOriginalOccupationMaskAtFourMapPixelsPerBlock() {
        double cyclesX=4*Math.cos(Math.PI/8)*6000/5632/(2*Math.PI),cyclesZ=4*Math.sin(Math.PI/8)*6000/2048/(2*Math.PI);
        int size=SceneMesh.STRIPE_TEXELS,alongX=0,alongZ=0,lit=0,max=0,min=255;
        for(int i=0;i<size;i++){
            if(SceneMesh.stripeAlpha(i,0)>0&&SceneMesh.stripeAlpha(Math.floorMod(i-1,size),0)==0)alongX++;
            if(SceneMesh.stripeAlpha(0,i)>0&&SceneMesh.stripeAlpha(0,Math.floorMod(i-1,size))==0)alongZ++;
            for(int j=0;j<size;j++){int alpha=SceneMesh.stripeAlpha(i,j);if(alpha>0)lit++;max=Math.max(max,alpha);min=Math.min(min,alpha);if(i+17<size&&j>=15)assertEquals(alpha,SceneMesh.stripeAlpha(i+17,j-15));}
        }
        assertEquals(Math.round(cyclesX*SceneMesh.STRIPE_TILE),alongX);assertEquals(Math.round(cyclesZ*SceneMesh.STRIPE_TILE),alongZ);
        assertEquals(.5,lit/(double)(size*size),.02);assertEquals(255,max);assertEquals(0,min);
    }
    @Test void ruinsFollowTheMovingRedStripesOfTheKoreanMapShader() {
        var tile=SceneMesh.build("hoi:army",List.of(new Box(100,64.03f,50,30,.015f,1,0,Material.RUINS,0xd8f20c0c))).tiles().getFirst();var vertices=tile.vertices();
        assertEquals(0xd8f20c0c,tile.color());assertEquals(32,vertices.length);
        for(int i=0;i<32;i+=8) {
            double u=4*vertices[i]/5632d,v=-4*vertices[i+2]/2048d,angle=Math.toRadians(-30);
            assertEquals(300*(u*Math.cos(angle)+v*Math.sin(angle)),vertices[i+3],5e-3);
        }
        int lit=0;for(int column=0;column<SceneMesh.RUIN_TEXELS;column++)if(SceneMesh.ruinAlpha(column)>127)lit++;
        assertEquals(.31,lit/(double)SceneMesh.RUIN_TEXELS,.002);assertEquals(255,SceneMesh.ruinAlpha(0));assertEquals(0,SceneMesh.ruinAlpha(SceneMesh.RUIN_TEXELS/2));
        assertEquals(0,SceneMesh.ruinShift(0),1e-6);assertEquals(-300*.004*.25,SceneMesh.ruinShift(250),1e-4);assertEquals(SceneMesh.ruinShift(250),SceneMesh.ruinShift(2750),1e-4);
        assertEquals(0xc2f20c0c,SceneMesh.ruinColor(0xd8f20c0c,0));assertEquals(0xd7f20c0c,SceneMesh.ruinColor(0xd8f20c0c,524));assertEquals(0xacf20c0c,SceneMesh.ruinColor(0xd8f20c0c,1571));
    }
    @Test void indexedSelectionMatchesFullScanIncludingLargeRotatedAndNegativeTiles() {
        var boxes=new ArrayList<Box>();
        for(int i=-100;i<=100;i++)boxes.add(new Box(i*32,70,i%3*32,2,3,4,i*.1f,Material.BLACK));
        boxes.add(new Box(-512,70,8,1024,1,1,.3f,Material.GRAY));
        var scene=SceneMesh.build("hoi:army",boxes);
        for(var camera:List.of(new Vec3(-16,100,-16),new Vec3(0,140,0),new Vec3(3000,70,0))) {
            var selected=new ArrayList<SceneMesh.SceneTile>();
            int examined=scene.collect(camera,selected);
            var expected=scene.tiles().stream().filter(tile->tile.bounds().distanceToSqr(camera)<=4096).toList();
            assertEquals(new HashSet<>(expected),new HashSet<>(selected));
            assertEquals(selected.size(),new HashSet<>(selected).size());
            assertTrue(examined<scene.tiles().size()/4);
        }
    }
    @Test void cityModelsStaySeparateAndEmittedVerticesRemainWithinTileBounds() {
        var city=new Box(-1,70,-1,3,2,4,0,Material.CITY);
        var scene=SceneMesh.build("hoi:army",List.of(city,
                new Box(1,70,1,2,3,4,.7f,Material.FOREST),new Box(1,70,1,2,3,4,.7f,Material.BLACK)));
        var cityTile=scene.tiles().stream().filter(t->t.material()==Material.CITY).findFirst().orElseThrow();
        assertEquals(List.of(city),cityTile.cities());assertEquals(0,cityTile.vertices().length);
        for(var tile:scene.tiles()) {
            var v=tile.vertices();
            if(tile.material()==Material.FOREST)assertEquals(16*8,v.length);
            if(tile.material()==Material.BLACK)assertEquals(24*8,v.length);
            for(int i=0;i<v.length;i+=8)assertTrue(tile.bounds().inflate(.00001).contains(v[i],v[i+1],v[i+2]));
        }
    }
}
