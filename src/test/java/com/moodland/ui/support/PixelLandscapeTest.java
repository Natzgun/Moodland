package com.moodland.ui.support;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PixelLandscapeTest {

    private static final int WIDTH = 480;
    private static final int HEIGHT = 270;

    @Test
    void fillsEveryPixelOpaque() {
        var pixels = PixelLandscape.render(WIDTH, HEIGHT, 7);

        assertEquals(WIDTH * HEIGHT, pixels.length);
        assertTrue(Arrays.stream(pixels).allMatch(argb -> argb >>> 24 == 0xFF));
    }

    @Test
    void isDeterministicForTheSameSeed() {
        assertArrayEquals(PixelLandscape.render(WIDTH, HEIGHT, 7), PixelLandscape.render(WIDTH, HEIGHT, 7));
    }

    @Test
    void hasSkyOnTopAndGroundAtTheBottom() {
        var pixels = PixelLandscape.render(WIDTH, HEIGHT, 7);

        assertTrue(isSky(pixels[WIDTH / 2]), "top row should be sky");
        assertTrue(!isSky(pixels[(HEIGHT - 1) * WIDTH + WIDTH / 2]), "bottom row should be ground");
    }

    @Test
    void isBrightEnoughToNotLookLikeABlackScreen() {
        var pixels = PixelLandscape.render(WIDTH, HEIGHT, 7);

        var average = Arrays.stream(pixels).mapToDouble(PixelLandscapeTest::luminance).average().orElse(0);
        assertTrue(average > 0.35, "average luminance was " + average);
    }

    private static boolean isSky(int argb) {
        return blue(argb) > red(argb) && blue(argb) > green(argb);
    }

    private static double luminance(int argb) {
        return (0.2126 * red(argb) + 0.7152 * green(argb) + 0.0722 * blue(argb)) / 255.0;
    }

    private static int red(int argb) {
        return argb >> 16 & 0xFF;
    }

    private static int green(int argb) {
        return argb >> 8 & 0xFF;
    }

    private static int blue(int argb) {
        return argb & 0xFF;
    }
}
