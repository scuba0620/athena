package com.limelight.ui.glass;

/** A fast blur for small images. Three passes look close to a Gaussian blur. */
final class BoxBlur {
    private BoxBlur() {}

    static void blur(int[] pixels, int width, int height, int radius) {
        int[] other = new int[pixels.length];
        for (int pass = 0; pass < 3; pass++) {
            // Each run also swaps rows and columns, so two runs blur both ways and swap back
            run(pixels, other, width, height, radius);
            run(other, pixels, height, width, radius);
        }
    }

    private static void run(int[] in, int[] out, int width, int height, int radius) {
        int window = 2 * radius + 1;
        for (int y = 0; y < height; y++) {
            int row = y * width;
            int r = 0, g = 0, b = 0;
            for (int i = -radius; i <= radius; i++) {
                int p = in[row + clamp(i, width - 1)];
                r += (p >> 16) & 0xFF;
                g += (p >> 8) & 0xFF;
                b += p & 0xFF;
            }
            for (int x = 0; x < width; x++) {
                out[x * height + y] = 0xFF000000 | (r / window) << 16 | (g / window) << 8 | (b / window);
                int add = in[row + clamp(x + radius + 1, width - 1)];
                int drop = in[row + clamp(x - radius, width - 1)];
                r += ((add >> 16) & 0xFF) - ((drop >> 16) & 0xFF);
                g += ((add >> 8) & 0xFF) - ((drop >> 8) & 0xFF);
                b += (add & 0xFF) - (drop & 0xFF);
            }
        }
    }

    private static int clamp(int value, int max) {
        return Math.max(0, Math.min(max, value));
    }
}
