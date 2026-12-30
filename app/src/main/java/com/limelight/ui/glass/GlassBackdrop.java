package com.limelight.ui.glass;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.view.View;

/** What a piece of glass has behind it. */
public interface GlassBackdrop {
    /** A softly blurred copy of the backdrop, or null while there is none. */
    Bitmap getBlurred();

    /** @param out set to the transform from the blurred bitmap to the coordinates of the view */
    void getBlurredToView(View view, Matrix out);

    /** Draws the unblurred backdrop in the coordinates of the view. */
    void drawBehind(View view, Canvas canvas);
}
