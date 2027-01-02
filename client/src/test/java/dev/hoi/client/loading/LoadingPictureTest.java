package dev.hoi.client.loading;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LoadingPictureTest {
    @Test void sameShapeFillsTheScreen() { assertEquals(new LoadingPicture.Fit(0, 720), LoadingPicture.fit(1280, 720, 1920, 1080)); }
    @Test void wideScreenCropsTopAndBottomEqually() { assertEquals(new LoadingPicture.Fit(-180, 1080), LoadingPicture.fit(1920, 720, 1920, 1080)); }
    @Test void tallScreenStretchesTheHeight() { assertEquals(new LoadingPicture.Fit(0, 800), LoadingPicture.fit(1000, 800, 1920, 1080)); }
}
