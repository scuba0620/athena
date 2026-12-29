package com.limelight.binding.input.virtual_controller.cover;

/**
 * Works out which shoulder button a touch on a foldable's cover screen belongs to.
 *
 * The cover screen faces away from the player, so left and right are mirrored, and the inner and
 * cover displays each have their own rotation. Touches are converted from the cover display to the
 * device's natural orientation, mirrored, then converted to the way the player is holding the inner
 * display.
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

    /** Each hand gets this share of the width. The strip in between ignores touches. */
    public static final float SIDE_FRACTION = 0.35f;

    private static final int ROTATION_90 = 1;
    private static final int ROTATION_180 = 2;
    private static final int ROTATION_270 = 3;

    private CoverTriggerMapper() {}

    public static int zoneAt(float x, float y, int coverRotation, int innerRotation,
                             boolean swapShoulders, boolean swapSides) {
        // Cover display -> cover in its natural (upright) orientation
        float naturalX, naturalY;
        switch (coverRotation) {
            case ROTATION_90:
                naturalX = 1 - y;
                naturalY = x;
                break;
            case ROTATION_180:
                naturalX = 1 - x;
                naturalY = 1 - y;
                break;
            case ROTATION_270:
                naturalX = y;
                naturalY = 1 - x;
                break;
            default:
                naturalX = x;
                naturalY = y;
                break;
        }

        // Seen through the device from the inner screen's side
        float frontX = 1 - naturalX;
        float frontY = naturalY;

        // Natural orientation -> the way the player is holding the inner display
        float playerX, playerY;
        switch (innerRotation) {
            case ROTATION_90:
                playerX = frontY;
                playerY = 1 - frontX;
                break;
            case ROTATION_180:
                playerX = 1 - frontX;
                playerY = 1 - frontY;
                break;
            case ROTATION_270:
                playerX = 1 - frontY;
                playerY = frontX;
                break;
            default:
                playerX = frontX;
                playerY = frontY;
                break;
        }

        boolean left;
        if (playerX <= SIDE_FRACTION) {
            left = true;
        } else if (playerX >= 1 - SIDE_FRACTION) {
            left = false;
        } else {
            return NONE;
        }

        left ^= swapSides;
        boolean bumper = (playerY < 0.5f) ^ swapShoulders;

        if (bumper) {
            return left ? LB : RB;
        }
        return left ? LT : RT;
    }

    /**
     * Book-style foldables have the cover screen behind the left half of the inner screen. Turned
     * to ROTATION_90, that half is at the bottom, out of reach of the index fingers.
     */
    public static boolean isCoverBehindBottomHalf(int innerRotation) {
        return innerRotation == ROTATION_90;
    }
}
