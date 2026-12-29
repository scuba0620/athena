package com.limelight.binding.input.virtual_controller.cover;

/**
 * Converts between spots on a foldable's cover screen and the same spots as the player sees them
 * through the device.
 *
 * The cover screen faces away from the player, so left and right are mirrored, and the inner and
 * cover displays each have their own rotation.
 *
 * Coordinates are fractions (0-1). Rotations are Surface.ROTATION_* values. This class has no
 * Android dependencies so that it can be unit tested on its own.
 */
public final class CoverTriggerMapper {
    public static final int NONE = 0;
    public static final int LB = 1;
    public static final int RB = 2;
    public static final int LT = 4;
    public static final int RT = 8;

    private static final int ROTATION_90 = 1;
    private static final int ROTATION_180 = 2;
    private static final int ROTATION_270 = 3;

    private CoverTriggerMapper() {}

    /** From a display's upright orientation to how it is at this rotation. */
    private static float[] rotate(float x, float y, int rotation) {
        switch (rotation) {
            case ROTATION_90:
                return new float[]{y, 1 - x};
            case ROTATION_180:
                return new float[]{1 - x, 1 - y};
            case ROTATION_270:
                return new float[]{1 - y, x};
            default:
                return new float[]{x, y};
        }
    }

    private static float[] unrotate(float x, float y, int rotation) {
        // Turning by the rest of a full circle gets back to upright
        return rotate(x, y, (4 - rotation) % 4);
    }

    /** From the cover display to the player's view. */
    public static float[] toPlayer(float x, float y, int coverRotation, int innerRotation) {
        float[] upright = unrotate(x, y, coverRotation);
        return rotate(1 - upright[0], upright[1], innerRotation);
    }

    /** From the player's view to the cover display. */
    public static float[] toCover(float x, float y, int coverRotation, int innerRotation) {
        float[] upright = unrotate(x, y, innerRotation);
        return rotate(1 - upright[0], upright[1], coverRotation);
    }

    public static String label(int button) {
        switch (button) {
            case LB: return "LB";
            case RB: return "RB";
            case LT: return "LT";
            case RT: return "RT";
            default: return "";
        }
    }

    /**
     * The part of the inner screen that the cover screen is behind, as {left, top, right, bottom}.
     * Book-style foldables have it behind the left half when they are held upright.
     */
    public static float[] coveredPart(int innerRotation) {
        switch (innerRotation) {
            case ROTATION_90:
                return new float[]{0, 0.5f, 1, 1};
            case ROTATION_180:
                return new float[]{0.5f, 0, 1, 1};
            case ROTATION_270:
                return new float[]{0, 0, 1, 0.5f};
            default:
                return new float[]{0, 0, 0.5f, 1};
        }
    }

    /** With the cover screen behind the bottom half, the index fingers can't reach it. */
    public static boolean isCoverBehindBottomHalf(int innerRotation) {
        return innerRotation == ROTATION_90;
    }
}
