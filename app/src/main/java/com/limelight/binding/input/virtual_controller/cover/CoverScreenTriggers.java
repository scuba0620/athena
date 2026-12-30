package com.limelight.binding.input.virtual_controller.cover;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.util.Consumer;
import androidx.window.area.WindowAreaCapability;
import androidx.window.area.WindowAreaController;
import androidx.window.area.WindowAreaInfo;
import androidx.window.area.WindowAreaPresentationSessionCallback;
import androidx.window.area.WindowAreaSessionPresenter;
import androidx.window.java.area.WindowAreaControllerCallbackAdapter;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.binding.input.virtual_controller.VirtualControllerConfigurationLoader;

import java.util.List;

/**
 * Lights up the cover screen of an unfolded foldable and uses it as bumpers and triggers, through
 * Jetpack WindowManager's dual-screen mode. All methods must be called on the main thread.
 */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
public class CoverScreenTriggers implements WindowAreaPresentationSessionCallback, CoverTriggerView.Host {
    public interface Listener {
        /**
         * @param buttons CoverTriggerMapper flags for everything that is currently held
         * @param leftTrigger how hard LT is pressed, 0-255
         * @param rightTrigger how hard RT is pressed, 0-255
         */
        void onCoverButtonsChanged(int buttons, int leftTrigger, int rightTrigger);
    }

    // The reported status flickers briefly when folding, unfolding and ending a session
    private static final long STATUS_SETTLE_MS = 300;

    private static final String LAYOUT_PREF = "cover_layout";

    // The display that we are presenting on, so it isn't mistaken for an external monitor
    private static int coverDisplayId = Display.INVALID_DISPLAY;

    private final Activity activity;
    private final Listener listener;
    private final CoverHaptics haptics;
    private boolean slideTriggers;
    private boolean gradualTriggers;
    private final SharedPreferences layoutPrefs;
    private CoverLayout layout;
    private CoverLayout editingLayout;
    private CoverTriggerView view;
    private CoverLayoutEditor editor;
    private int buttons = CoverTriggerMapper.NONE;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Consumer<List<WindowAreaInfo>> areaListener = this::onAreasChanged;

    private WindowAreaControllerCallbackAdapter controller;
    private WindowAreaInfo rearArea;
    private WindowAreaCapability.Status status;
    private WindowAreaSessionPresenter session;

    private boolean wanted;
    private boolean paused;
    private boolean starting;
    private boolean closing;
    // Set when a session ended without us asking. Cleared once the area has been away (such as
    // after folding), so that a session that the system keeps ending can't loop.
    private boolean endedBySystem;
    private boolean shownUnsupported;
    private boolean shownTurnAround;

    public CoverScreenTriggers(Activity activity, boolean swapShoulders, boolean swapSides,
                               String hapticStrength, boolean slideTriggers, boolean gradualTriggers,
                               Listener listener) {
        this.activity = activity;
        this.listener = listener;
        this.slideTriggers = slideTriggers;
        this.gradualTriggers = gradualTriggers;
        haptics = new CoverHaptics(activity, hapticStrength);

        // Next to the on-screen button positions, so that resetting those resets this too
        layoutPrefs = activity.getSharedPreferences(
                VirtualControllerConfigurationLoader.OSC_PREFERENCE, Context.MODE_PRIVATE);
        layout = new CoverLayout(swapShoulders, swapSides);
        layout.load(layoutPrefs.getString(LAYOUT_PREF, null));

        try {
            controller = new WindowAreaControllerCallbackAdapter(WindowAreaController.getOrCreate());
            controller.addWindowAreaInfoListListener(activity.getMainExecutor(), areaListener);
        } catch (RuntimeException | LinkageError e) {
            LimeLog.warning("Cover screen control is unavailable: " + e);
            controller = null;
        }
    }

    public static boolean isCoverDisplay(int displayId) {
        return coverDisplayId != Display.INVALID_DISPLAY && coverDisplayId == displayId;
    }

    public void setWanted(boolean wanted) {
        if (this.wanted == wanted) {
            return;
        }
        this.wanted = wanted;

        if (wanted) {
            endedBySystem = false;
            if (controller == null) {
                showUnsupported();
            } else {
                maybeStart();
            }
        } else {
            stopEditing();
            closeSession();
        }
    }

    /** @param slideTriggers whether landing on a trigger does nothing, so that only slides press it */
    public void setSlideTriggers(boolean slideTriggers) {
        this.slideTriggers = slideTriggers;
        if (view != null) {
            view.setSlideTriggers(slideTriggers);
        }
    }

    /** @param gradualTriggers whether triggers press harder the further in the finger is */
    public void setGradualTriggers(boolean gradualTriggers) {
        this.gradualTriggers = gradualTriggers;
        if (view != null) {
            view.setGradualTriggers(gradualTriggers);
        }
    }

    /** While it's paused, touching the cover screen does nothing. The editor still works. */
    public void setPaused(boolean paused) {
        if (this.paused != paused) {
            this.paused = paused;
            releaseButtons();
        }
    }

    public boolean isEditing() {
        return editor != null;
    }

    /** Opens the editor on top of the stream. Nothing is sent to the host while it's open. */
    public void startEditing(FrameLayout parent) {
        if (editor != null) {
            return;
        }
        releaseButtons();

        CoverLayout draft = layout.copy();
        editor = new CoverLayoutEditor(activity, draft, new CoverLayoutEditor.Listener() {
            @Override
            public void onLayoutChanged() {
                if (view != null) {
                    view.invalidate();
                }
            }

            @Override
            public void onSave() {
                layout = draft;
                layoutPrefs.edit().putString(LAYOUT_PREF, layout.serialize()).apply();
                stopEditing();
            }

            @Override
            public void onCancel() {
                stopEditing();
            }
        });
        parent.addView(editor, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        editingLayout = draft;
        if (view != null) {
            view.setLayout(draft);
        }
    }

    /** Closes the editor. Anything that wasn't saved is dropped. */
    public void stopEditing() {
        if (editor == null) {
            return;
        }
        ((ViewGroup) editor.getParent()).removeView(editor);
        editor = null;
        editingLayout = null;
        // A finger that is still down belongs to the editor, not to the game
        haptics.reset();
        buttons = CoverTriggerMapper.NONE;
        if (view != null) {
            view.releaseAll();
            view.setLayout(layout);
        }
    }

    public void destroy() {
        setWanted(false);
        handler.removeCallbacksAndMessages(null);
        if (controller != null) {
            controller.removeWindowAreaInfoListListener(areaListener);
        }
    }

    private void onAreasChanged(List<WindowAreaInfo> areas) {
        handler.removeCallbacksAndMessages(null);
        handler.postDelayed(() -> applyAreas(areas), STATUS_SETTLE_MS);
    }

    private void applyAreas(List<WindowAreaInfo> areas) {
        rearArea = null;
        status = WindowAreaCapability.Status.WINDOW_AREA_STATUS_UNSUPPORTED;
        for (WindowAreaInfo area : areas) {
            if (WindowAreaInfo.Type.TYPE_REAR_FACING.equals(area.getType())) {
                rearArea = area;
                status = area.getCapability(
                        WindowAreaCapability.Operation.OPERATION_PRESENT_ON_AREA).getStatus();
                break;
            }
        }
        LimeLog.info("Cover screen status: " + status);

        if (WindowAreaCapability.Status.WINDOW_AREA_STATUS_UNSUPPORTED.equals(status)) {
            endedBySystem = false;
            if (wanted) {
                showUnsupported();
            }
        } else if (WindowAreaCapability.Status.WINDOW_AREA_STATUS_UNAVAILABLE.equals(status)) {
            endedBySystem = false;
        } else {
            maybeStart();
        }
    }

    private void maybeStart() {
        if (!wanted || starting || session != null || endedBySystem || rearArea == null ||
                !WindowAreaCapability.Status.WINDOW_AREA_STATUS_AVAILABLE.equals(status)) {
            return;
        }

        starting = true;
        try {
            controller.presentContentOnWindowArea(
                    rearArea.getToken(), activity, activity.getMainExecutor(), this);
        } catch (RuntimeException e) {
            onSessionEnded(e);
        }
    }

    private void closeSession() {
        releaseButtons();
        if (session != null) {
            closing = true;
            session.close();
        }
    }

    @Override
    public void onSessionStarted(@NonNull WindowAreaSessionPresenter newSession) {
        starting = false;
        session = newSession;
        if (!wanted) {
            closeSession();
            return;
        }

        view = new CoverTriggerView(newSession.getContext(), this,
                editingLayout != null ? editingLayout : layout, slideTriggers, gradualTriggers);
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(@NonNull View v) {
                Display display = v.getDisplay();
                if (display != null && display.getDisplayId() != Display.DEFAULT_DISPLAY) {
                    coverDisplayId = display.getDisplayId();
                }
            }

            @Override
            public void onViewDetachedFromWindow(@NonNull View v) {
                coverDisplayId = Display.INVALID_DISPLAY;
            }
        });
        newSession.setContentView(view);

        if (!shownTurnAround && CoverTriggerMapper.isCoverBehindBottomHalf(getInnerRotation())) {
            shownTurnAround = true;
            Toast.makeText(activity, R.string.toast_cover_triggers_turn_around, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onSessionEnded(@Nullable Throwable t) {
        if (t != null) {
            LimeLog.warning("Cover screen session ended: " + t);
            if (wanted) {
                Toast.makeText(activity, R.string.toast_cover_triggers_failed, Toast.LENGTH_LONG).show();
            }
        }

        starting = false;
        session = null;
        view = null;
        coverDisplayId = Display.INVALID_DISPLAY;
        endedBySystem = !closing;
        closing = false;
        releaseButtons();

        // Turned back on while the last session was still closing
        maybeStart();
    }

    @Override
    public void onContainerVisibilityChanged(boolean isVisible) {
        if (!isVisible) {
            releaseButtons();
        }
    }

    @Override
    public int getInnerRotation() {
        Display display = activity.getDisplay();
        return display != null ? display.getRotation() : Surface.ROTATION_0;
    }

    @Override
    public void onCoverButtonsChanged(int newButtons, int leftTrigger, int rightTrigger) {
        if (!wanted || (paused && editor == null)) {
            return;
        }
        haptics.onChanged(newButtons & ~buttons, leftTrigger, rightTrigger);
        buttons = newButtons;
        if (editor != null) {
            editor.setPressedButtons(newButtons);
        } else {
            listener.onCoverButtonsChanged(newButtons, leftTrigger, rightTrigger);
        }
    }

    @Override
    public void onCoverFingersMoved(float[] fingers) {
        if (editor != null) {
            editor.setFingers(fingers);
        }
    }

    /** Never leave a button held on the host when the cover screen goes away mid-press. */
    private void releaseButtons() {
        buttons = CoverTriggerMapper.NONE;
        if (view != null) {
            view.releaseAll();
        }
        if (editor != null) {
            editor.setPressedButtons(CoverTriggerMapper.NONE);
            editor.setFingers(new float[0]);
        }
        haptics.reset();
        listener.onCoverButtonsChanged(CoverTriggerMapper.NONE, 0, 0);
    }

    private void showUnsupported() {
        if (!shownUnsupported) {
            shownUnsupported = true;
            Toast.makeText(activity, R.string.toast_cover_triggers_unsupported, Toast.LENGTH_LONG).show();
        }
    }
}
