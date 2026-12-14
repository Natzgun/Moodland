package com.moodland.ui.support;

/**
 * Procedural, blocky landscape (sky, clouds, hills, grass, dirt and stone) drawn pixel by pixel.
 * It is Moodland's own artwork, used as a background when the game's panorama is not installed,
 * so a fresh machine does not show a black screen. Pure Java: no JavaFX, easy to test.
 */
public final class PixelLandscape {

    private static final int TEXELS_PER_BLOCK = 8;
    private static final int SKY_TOP = 0x78A7FF;
    private static final int SKY_HORIZON = 0xC9E4FF;
    private static final int HILLS = 0x8DB8A4;
    private static final int GRASS = 0x5FA83E;
    private static final int DIRT = 0x8A6240;
    private static final int STONE = 0x86837F;
    private static final int ORE = 0x4FC6C0;
    private static final int CLOUD = 0xF7FAFF;
    private static final int SUN = 0xFFF3A8;

    private PixelLandscape() {
    }

    /** ARGB pixels, row by row; the same seed always draws the same landscape. */
    public static int[] render(int width, int height, long seed) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Size must be positive: " + width + "x" + height);
        }
        var texel = Math.max(1, height / 144);
        var columns = (width + texel - 1) / texel;
        var rows = (height + texel - 1) / texel;
        var texels = new Scene(columns, rows, seed);

        var pixels = new int[width * height];
        for (var y = 0; y < height; y++) {
            for (var x = 0; x < width; x++) {
                pixels[y * width + x] = 0xFF000000 | texels.colorAt(x / texel, y / texel);
            }
        }
        return pixels;
    }

    /** The landscape in texel units: each block is {@value #TEXELS_PER_BLOCK} texels wide. */
    private record Scene(int columns, int rows, long seed) {

        int colorAt(int x, int y) {
            var block = x / TEXELS_PER_BLOCK;
            var ground = surface(block, 0.62, 0.10, 0);
            if (y >= ground) {
                return shade(groundColor(x, y, y - ground), x, y, 0.10);
            }
            if (y >= surface(block, 0.50, 0.14, 1)) {
                return shade(HILLS, x, y, 0.03);
            }
            return sky(x, y);
        }

        /** Height of a terrain layer for one block column, snapped to whole blocks. */
        private int surface(int block, double level, double amplitude, int layer) {
            var phase = hash(layer, 0, 0) * Math.TAU;
            var wave = Math.sin(block * 0.35 + phase) * 0.6 + Math.sin(block * 0.13 + phase * 2) * 0.4;
            var texelHeight = rows * (level - wave * amplitude);
            return (int) Math.round(texelHeight / TEXELS_PER_BLOCK) * TEXELS_PER_BLOCK;
        }

        private int groundColor(int x, int y, int depth) {
            if (depth < 2 || depth < 4 && hash(x, 7, 0) < 0.5) {
                return GRASS;
            }
            if (depth < TEXELS_PER_BLOCK * 3) {
                return DIRT;
            }
            var block = hash(x / TEXELS_PER_BLOCK, y / TEXELS_PER_BLOCK, 3);
            return block < 0.04 && hash(x, y, 4) < 0.35 ? ORE : STONE;
        }

        private int sky(int x, int y) {
            if (isSun(x, y)) {
                return SUN;
            }
            if (isCloud(x, y)) {
                return CLOUD;
            }
            return mix(SKY_TOP, SKY_HORIZON, Math.min(1, (double) y / (rows * 0.6)));
        }

        private boolean isSun(int x, int y) {
            var size = Math.max(TEXELS_PER_BLOCK, rows / 9);
            var left = (int) (columns * 0.78);
            var top = (int) (rows * 0.10);
            return x >= left && x < left + size && y >= top && y < top + size;
        }

        /** Clouds are flat rectangles made of blocks, drifting in a band near the top. */
        private boolean isCloud(int x, int y) {
            var band = y / 4;
            var firstBand = (int) (rows * 0.12) / 4;
            if (band < firstBand || band > firstBand + 5) {
                return false;
            }
            var cell = x / (TEXELS_PER_BLOCK * 2);
            return hash(cell, band, 5) < 0.22 && hash(cell / 3, band / 2, 6) < 0.6;
        }

        /** Small per-texel brightness changes so surfaces look like textured blocks. */
        private int shade(int rgb, int x, int y, double strength) {
            var factor = 1 + (hash(x, y, 9) - 0.5) * 2 * strength;
            return channel(rgb >> 16, factor) << 16 | channel(rgb >> 8, factor) << 8 | channel(rgb, factor);
        }

        private double hash(int x, int y, int salt) {
            var h = seed * 0x9E3779B97F4A7C15L + x * 0xC2B2AE3D27D4EB4FL + y * 0x165667B19E3779F9L + salt * 0x27D4EB2F165667C5L;
            h ^= h >>> 31;
            h *= 0x7FB5D329728EA185L;
            h ^= h >>> 27;
            return (h >>> 11) * 0x1.0p-53;
        }
    }

    private static int channel(int value, double factor) {
        return Math.clamp(Math.round((value & 0xFF) * factor), 0, 255);
    }

    private static int mix(int from, int to, double amount) {
        var red = (int) Math.round((from >> 16 & 0xFF) + ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)) * amount);
        var green = (int) Math.round((from >> 8 & 0xFF) + ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)) * amount);
        var blue = (int) Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * amount);
        return red << 16 | green << 8 | blue;
    }
}
