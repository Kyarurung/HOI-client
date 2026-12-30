package dev.hoi.client.ui;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import static dev.hoi.client.ui.UiDiplomacyAssets.*;
import static org.junit.jupiter.api.Assertions.*;

class UiDiplomacyAssetsTest {
    @Test void sourceDisabledEffectUsesLuminanceWithoutDarkeningAlpha() {
        assertEquals(0x80363636, shade(0x80FF0000, Effect.BUTTON_STATE, State.DISABLED, 0));
        assertEquals(0xFFB6B6B6, shade(0xFF00FF00, Effect.BUTTON_STATE, State.DISABLED, 0));
        assertEquals(0xFF121212, shade(0xFF0000FF, Effect.NO_DOWN, State.DISABLED, 0));
        assertEquals(0x804080C0, shade(0x804080C0, Effect.NONE, State.DISABLED, 1));
    }
    @Test void originalNonMonotonicButtonTimingAndDifferentRatesArePreserved() {
        assertEquals(0f, mix(Effect.BUTTON_STATE, State.OVER, 0));
        assertEquals(.0975f, mix(Effect.BUTTON_STATE, State.OVER, .125f), .000001f);
        assertEquals(-.0975f, mix(Effect.BUTTON_STATE, State.DOWN, .03125f), .000001f);
        assertEquals(.1215f, mix(Effect.BUTTON_STATE, State.OVER, .225f), .000001f);
        assertEquals(.12f, mix(Effect.BUTTON_STATE, State.OVER, .25f), .000001f);
        assertEquals(.12f, mix(Effect.BUTTON_STATE, State.OVER, 100), .000001f);
        assertEquals(0f, mix(Effect.BUTTON_STATE, State.OVER, -1));
        assertEquals(0xFF0F0F0F, shade(0xFF000000, Effect.BUTTON_STATE, State.OVER, .225f));
        assertEquals(0xFFDADADA, shade(0xFFFFFFFF, Effect.BUTTON_STATE, State.DOWN, .03125f));
    }
    @Test void noDownEffectAddsPointOneAndLeavesPressedPixelsUnchanged() {
        assertEquals(0x805A9ADA, shade(0x804080C0, Effect.NO_DOWN, State.OVER, 0));
        assertEquals(0x804080C0, shade(0x804080C0, Effect.NO_DOWN, State.DOWN, 10));
        assertEquals(0x80FFFFFF, shade(0x80F0F0F0, Effect.NO_DOWN, State.OVER, 10));
    }
    @Test void linearClampSamplingOccursBeforeShaderAdjustmentAndOutputClamping() {
        var image = new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0xFF000000);
        image.setRGB(1, 0, 0xFFFFFFFF);
        assertEquals(0xFF808080, sample(image, .5f, .5f, Effect.BUTTON_STATE, State.UP, 0));
        assertEquals(0xFF9E9E9E, sample(image, .5f, .5f, Effect.BUTTON_STATE, State.OVER, .1215f));
        assertEquals(0xFF000000, sample(image, 0, .5f, Effect.BUTTON_STATE, State.UP, 0));
        assertEquals(0xFFFFFFFF, sample(image, 1, .5f, Effect.BUTTON_STATE, State.UP, 0));
        assertEquals(0xFFFFFFFF, sample(image, .5f, .5f, Effect.NO_DOWN, State.UP, 0));
    }
    @Test void controlsMaintainIndependentTimesAndResetOnStateOrSpriteChanges() {
        try (var assets = new UiDiplomacyAssets()) {
            assertEquals(0f, assets.animation("a", "one", Effect.BUTTON_STATE, State.OVER, 100));
            assertEquals(.2f, assets.animation("a", "one", Effect.BUTTON_STATE, State.OVER, 200_000_100), .000001f);
            assertEquals(0f, assets.animation("b", "one", Effect.BUTTON_STATE, State.OVER, 200_000_100));
            assertEquals(0f, assets.animation("a", "one", Effect.BUTTON_STATE, State.DOWN, 200_000_100));
            assertEquals(0f, assets.animation("a", "two", Effect.BUTTON_STATE, State.DOWN, 400_000_100));
            assets.close();
            assertEquals(0f, assets.animation("a", "two", Effect.BUTTON_STATE, State.DOWN, 600_000_100));
            resourcesReloaded();
            assertEquals(0f, assets.animation("a", "two", Effect.BUTTON_STATE, State.DOWN, 800_000_100));
        }
    }
    @Test void actualTexturePixelsRetainSixtyFourPixelBordersAndRepeatTheSixtyTwoPixelCenter() {
        var tiles = tiles(375, 501, 190, 190, 64, 64, 1);
        var firstCenter = tiles.stream().filter(tile -> tile.x0() == 64 && tile.y0() == 64).findFirst().orElseThrow();
        assertEquals(126, firstCenter.x1());
        assertEquals(126, firstCenter.y1());
        assertEquals(64f / 190, firstCenter.u0());
        assertEquals(126f / 190, firstCenter.u1());
        var lastCenter = tiles.stream().filter(tile -> tile.x0() == 250 && tile.y0() == 436).findFirst().orElseThrow();
        assertEquals(311, lastCenter.x1());
        assertEquals(437, lastCenter.y1());
        assertEquals(125f / 190, lastCenter.u1());
        assertEquals(65f / 190, lastCenter.v1());
        assertCoveredOnce(375, 501, tiles);
    }
    @Test void scrollbarHasNoHorizontalBorderAndKeepsBothFiftyTwoPixelCaps() {
        var tiles = tiles(18, 300, 18, 156, 0, 52, 1);
        assertEquals(6, tiles.size());
        assertTrue(tiles.stream().allMatch(tile -> tile.x0() == 0 && tile.x1() == 18 && tile.u0() == 0 && tile.u1() == 1));
        assertEquals(52, tiles.getFirst().y1());
        assertEquals(248, tiles.getLast().y0());
        assertEquals(104f / 156, tiles.getLast().v0());
        assertCoveredOnce(18, 300, tiles);
        assertCoveredOnce(12, 180, tiles(12, 180, 12, 12, 4, 4, 1));
        assertCoveredOnce(40, 30, tiles(40, 30, 190, 190, 64, 64, 1));
    }
    @Test void invalidTileGeometryCannotProduceQuads() {
        assertTrue(tiles(100, 100, 190, 190, -1, 64, 1).isEmpty());
        assertTrue(tiles(100, 100, 190, 190, 64, 64, Double.NaN).isEmpty());
        assertTrue(tiles(100, 0, 190, 190, 64, 64, 1).isEmpty());
    }
    @Test void bordersReachingHalfTheSourceStillFillThePlace() {
        assertCoveredOnce(100, 100, tiles(100, 100, 190, 190, 95, 64, 1));
        for (int[] frame : new int[][]{{605, 80, 350, 16}, {16, 16, 16, 16}, {10, 10, 14, 14}, {44, 230, 22, 12}, {460, 66, 228, 66}, {484, 128, 70, 70}, {794, 41, 61, 21},
                {363, 96, 52, 52}, {190, 27, 14, 19}, {317, 444, 64, 222}, {60, 23, 20, 12}, {120, 23, 20, 12}}) {
            for (int[] place : new int[][]{{frame[0], frame[1]}, {1306, 48}, {300, 250}}) {
                assertCoveredOnce(place[0], place[1], tiles(place[0], place[1], frame[0], frame[1], frame[2], frame[3], 1));
                assertCoveredOnce(place[0], place[1], tiles(place[0], place[1], frame[0], frame[1], frame[2], frame[3], .5));
                assertCoveredOnce(place[0], place[1], UiAssets.tiles(place[0], place[1], frame[0], frame[1], frame[2], frame[3], 1, frame[0], frame[1]));
                assertCoveredOnce(place[0], place[1], UiAssets.tiles(place[0], place[1], frame[0], frame[1], frame[2], frame[3], .5, frame[0], frame[1]));
            }
        }
    }
    @Test void windowsLowerThanTwoBordersCutTheCornersInsteadOfShrinkingThem() {
        for (double scale : new double[]{1, .5}) {
            int width = (int)(586 * scale), height = (int)(76 * scale), corner = (int)(64 * scale), half = height / 2;
            var tiles = UiAssets.tiles(width, height, 190, 190, 64, 64, scale, 192, 192);
            var top = tiles.stream().filter(tile -> tile.x0() == 0 && tile.y0() == 0).findFirst().orElseThrow();
            assertEquals(corner, top.x1());
            assertEquals(half, top.y1());
            assertEquals(64f / 190, top.u1(), .0001f);
            assertEquals(38f / 190, top.v1(), .0001f);
            var bottom = tiles.stream().filter(tile -> tile.x0() == 0 && tile.y0() == half).findFirst().orElseThrow();
            assertEquals(154f / 190, bottom.v0(), .0001f);
            assertEquals(1f, bottom.v1(), .0001f);
        }
    }
    @Test void peaceBarKeepsTheRowsOfItsPictureAndPaddedSourcesRepeatAtTheirPaddedSize() {
        var bar = UiAssets.tiles(2631, 96, 363, 96, 52, 52, 1, 364, 96);
        assertFalse(bar.isEmpty());
        for (Tile tile : bar) {
            assertEquals(tile.y0(), tile.v0() * 96, .001f);
            assertEquals(tile.y1(), tile.v1() * 96, .001f);
        }
        assertEquals(java.util.List.of(52, 312, 572), bar.stream().filter(tile -> tile.y0() == 0 && tile.x0() > 0).map(Tile::x0).limit(3).toList());
        assertEquals(java.util.List.of(64, 128, 192), UiAssets.tiles(340, 290, 190, 190, 64, 64, 1, 192, 192).stream().filter(tile -> tile.y0() == 0 && tile.x0() > 0).map(Tile::x0).limit(3).toList());
    }
    @Test void twoPixelMiddlesAreOnePieceInsteadOfThousands() {
        var tiles = UiAssets.tiles(135, 33, 26, 26, 12, 12, .5, 0, 0);
        assertEquals(9, tiles.size());
        assertCoveredOnce(135, 33, tiles);
    }
    private static void assertCoveredOnce(int width, int height, java.util.List<Tile> tiles) {
        var coverage = new byte[width * height];
        for (Tile tile : tiles) {
            assertTrue(tile.u0() >= 0 && tile.u1() <= 1 && tile.v0() >= 0 && tile.v1() <= 1);
            for (int y = tile.y0(); y < tile.y1(); y++) for (int x = tile.x0(); x < tile.x1(); x++) coverage[y * width + x]++;
        }
        for (byte count : coverage) assertEquals(1, count);
    }
}
