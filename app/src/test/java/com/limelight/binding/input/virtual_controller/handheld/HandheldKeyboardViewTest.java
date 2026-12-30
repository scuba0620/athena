package com.limelight.binding.input.virtual_controller.handheld;

import static org.junit.Assert.assertEquals;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.time.Duration;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = android.app.Application.class)
public class HandheldKeyboardViewTest {
    private static final int WIDTH = 2184, HEIGHT = 690;

    private final StringBuilder log = new StringBuilder();
    private int gamepadWanted;
    private HandheldKeyboardView view;

    @Before
    public void createView() {
        view = new HandheldKeyboardView(RuntimeEnvironment.getApplication(), HandheldSkin.create("obsidian"), 1,
                (code, down, modifiers) -> log.append(down ? '+' : '-').append(code).append(' '),
                () -> gamepadWanted++);
        view.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, WIDTH, HEIGHT);
    }

    private void touch(int action, int code) {
        for (HandheldKeys.Key key : new HandheldKeys().getKeys()) {
            if (key.code == code) {
                MotionEvent event = MotionEvent.obtain(0, 10, action,
                        14 + (key.left + key.right) / 2 * (WIDTH - 28),
                        14 + (key.top + key.bottom) / 2 * (HEIGHT - 28), 0);
                view.onTouchEvent(event);
                event.recycle();
            }
        }
    }

    private void expect(String expected) {
        assertEquals(expected, log.toString().trim());
        log.setLength(0);
    }

    @Test
    public void typesTheKeyUnderTheFinger() {
        for (HandheldKeys.Key key : new HandheldKeys().getKeys()) {
            if (key.types) {
                touch(MotionEvent.ACTION_DOWN, key.code);
                view.draw(new Canvas(Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)));
                touch(MotionEvent.ACTION_UP, key.code);
                expect("+" + key.code + " -" + key.code);
            }
        }
    }

    @Test
    public void heldKeyRepeatsUntilLetGo() {
        touch(MotionEvent.ACTION_DOWN, 8);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(470));
        touch(MotionEvent.ACTION_UP, 8);
        expect("+8 +8 +8 -8");
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1000));
        expect("");
    }

    @Test
    public void cancelledTouchLetsGo() {
        touch(MotionEvent.ACTION_DOWN, 'W');
        touch(MotionEvent.ACTION_CANCEL, 'W');
        expect("+87 -87");
    }

    @Test
    public void gamepadKeySwitchesBackAndSendsNothing() {
        touch(MotionEvent.ACTION_DOWN, HandheldKeys.GAMEPAD);
        touch(MotionEvent.ACTION_UP, HandheldKeys.GAMEPAD);
        view.dispatchWindowFocusChanged(true);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        expect("");
    }
}
