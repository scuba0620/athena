package com.limelight.ui.glass;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.SurfaceView;
import android.view.View;

import androidx.annotation.RequiresApi;

import com.limelight.LimeLog;

/**
 * Lets glass bend the running game. Video is shown on a surface of its own that views can't look
 * through, so this takes small copies of it several times a second for as long as it's needed.
 */
@RequiresApi(Build.VERSION_CODES.O)
public final class StreamBackdrop implements GlassBackdrop {
    private static final int SCALE = 6;
    private static final int INTERVAL_MS = 60;
    private static final int WINDOW_COPY_EVERY = 8;
    private static final int MAX_FAILURES = 5;

    private final Activity activity;
    private final SurfaceView video;
    private final Runnable onFrame;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final HandlerThread thread = new HandlerThread("Glass backdrop");
    private final Handler worker;

    // The one on screen is never drawn into, because the GPU may still be reading it
    private final Bitmap[] frames = new Bitmap[3];
    private int nextFrame;
    private Bitmap current;
    private Bitmap windowCopy, videoCopy;
    private int width, height, ticks, failures;
    private boolean running;

    public StreamBackdrop(Activity activity, SurfaceView video, Runnable onFrame) {
        this.activity = activity;
        this.video = video;
        this.onFrame = onFrame;
        thread.start();
        worker = new Handler(thread.getLooper());
    }

    public void start() {
        running = true;
        tick();
    }

    public void stop() {
        running = false;
        main.removeCallbacksAndMessages(null);
        thread.quitSafely();
    }

    private void tick() {
        View decor = activity.getWindow().getDecorView();
        if (!running || failures >= MAX_FAILURES || decor.getWidth() < SCALE || decor.getHeight() < SCALE) {
            return;
        }

        int w = decor.getWidth() / SCALE, h = decor.getHeight() / SCALE;
        if (w != width || h != height) {
            width = w;
            height = h;
            for (int i = 0; i < frames.length; i++) {
                frames[i] = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            }
            windowCopy = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            videoCopy = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            ticks = 0;
        }

        // Where the picture is, and the part of it that isn't covered by its container
        int[] decorAt = new int[2], videoAt = new int[2], frameAt = new int[2];
        View frame = (View) video.getParent();
        decor.getLocationOnScreen(decorAt);
        video.getLocationOnScreen(videoAt);
        frame.getLocationOnScreen(frameAt);
        RectF picture = new RectF(0, 0, video.getWidth() * video.getScaleX(), video.getHeight() * video.getScaleY());
        picture.offset(videoAt[0] - decorAt[0], videoAt[1] - decorAt[1]);
        RectF visible = new RectF(0, 0, frame.getWidth(), frame.getHeight());
        visible.offset(frameAt[0] - decorAt[0], frameAt[1] - decorAt[1]);

        Bitmap window = windowCopy, copy = videoCopy;
        try {
            if (ticks++ % WINDOW_COPY_EVERY == 0) {
                PixelCopy.request(activity.getWindow(), window, result -> {}, worker);
            }
            PixelCopy.request(video, (Rect) null, copy, result -> {
                boolean ok = result == PixelCopy.SUCCESS;
                Bitmap out = ok ? compose(window, copy, picture, visible) : null;
                main.post(() -> onCopied(out));
            }, worker);
        } catch (IllegalArgumentException e) {
            // The surface is on its way in or out
            onCopied(null);
        }
    }

    private Bitmap compose(Bitmap window, Bitmap copy, RectF picture, RectF visible) {
        Bitmap out = frames[nextFrame];
        nextFrame = (nextFrame + 1) % frames.length;
        int w = out.getWidth(), h = out.getHeight();
        if (w != window.getWidth() || h != window.getHeight()) {
            return null;
        }

        Canvas canvas = new Canvas(out);
        canvas.drawColor(0xFF000000);
        canvas.drawBitmap(window, 0, 0, null);
        canvas.scale(1f / SCALE, 1f / SCALE);
        canvas.clipRect(visible);
        canvas.drawBitmap(copy, null, picture, new Paint(Paint.FILTER_BITMAP_FLAG));

        int[] pixels = new int[w * h];
        out.getPixels(pixels, 0, w, 0, 0, w, h);
        BoxBlur.blur(pixels, w, h, 2);
        out.setPixels(pixels, 0, w, 0, 0, w, h);
        return out;
    }

    private void onCopied(Bitmap frame) {
        if (!running) {
            return;
        }
        if (frame != null) {
            failures = 0;
            current = frame;
            onFrame.run();
        } else if (++failures == MAX_FAILURES) {
            LimeLog.warning("Unable to copy the stream for the menu's glass");
        }
        main.postDelayed(this::tick, INTERVAL_MS);
    }

    @Override
    public Bitmap getBlurred() {
        return current;
    }

    @Override
    public void getBlurredToView(View view, Matrix out) {
        View decor = activity.getWindow().getDecorView();
        int[] decorAt = new int[2], viewAt = new int[2];
        decor.getLocationOnScreen(decorAt);
        view.getLocationOnScreen(viewAt);
        if (current != null) {
            out.setScale(decor.getWidth() / (float) current.getWidth(), decor.getHeight() / (float) current.getHeight());
            out.postTranslate(decorAt[0] - viewAt[0], decorAt[1] - viewAt[1]);
        }
    }

    @Override
    public void drawBehind(View view, Canvas canvas) {
        if (current != null) {
            Matrix matrix = new Matrix();
            getBlurredToView(view, matrix);
            canvas.drawBitmap(current, matrix, null);
        }
    }
}
