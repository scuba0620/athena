package com.limelight.ui;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Rect;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.util.Consumer;
import androidx.window.java.layout.WindowInfoTrackerCallbackAdapter;
import androidx.window.layout.DisplayFeature;
import androidx.window.layout.FoldingFeature;
import androidx.window.layout.WindowInfoTracker;
import androidx.window.layout.WindowLayoutInfo;

import com.limelight.GameMenu;
import com.limelight.R;
import com.limelight.ui.glass.Glass;
import com.limelight.ui.glass.GlassBackdrop;
import com.limelight.ui.glass.GlassDrawable;
import com.limelight.ui.glass.GlassStyle;
import com.limelight.ui.glass.GlassSwitch;

import java.util.ArrayList;
import java.util.List;

/**
 * The menu during a stream: pages on the left and their options on the right, or stacked where
 * there's less than 600dp of width. Half folded, it keeps to one side of the fold.
 */
@SuppressLint("ViewConstructor")
public class GameMenuView extends FrameLayout {
    private static final int WIDE_DP = 600;
    private static final int TWO_COLUMNS_DP = 430;

    private final Activity activity;
    private final GameMenu menu;
    private final GlassBackdrop backdrop;
    private final float dp;

    private final List<View> glassViews = new ArrayList<>();
    private final List<Runnable> refreshers = new ArrayList<>();
    private List<String> shownLabels = new ArrayList<>();

    private ScrollView content;
    private int columns;
    private Rect fold;
    private WindowInfoTrackerCallbackAdapter foldTracker;
    private final Consumer<WindowLayoutInfo> foldListener = this::onFoldChanged;

    public GameMenuView(Activity activity, GameMenu menu, GlassBackdrop backdrop) {
        super(activity);
        this.activity = activity;
        this.menu = menu;
        this.backdrop = backdrop;
        dp = getResources().getDisplayMetrics().density;
        setBackgroundColor(0x4D000000);
        setOnClickListener(v -> menu.hideMenu());
        setContentDescription(activity.getString(R.string.menu_close));
    }

    private int px(float value) {
        return Math.round(value * dp);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // Also after folding or unfolding. Views can't be added in the middle of a layout pass.
        post(() -> build(oldw == 0));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            foldTracker = new WindowInfoTrackerCallbackAdapter(WindowInfoTracker.getOrCreate(activity));
            foldTracker.addWindowLayoutInfoListener(activity, activity.getMainExecutor(), foldListener);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (foldTracker != null) {
            foldTracker.removeWindowLayoutInfoListener(foldListener);
        }
        super.onDetachedFromWindow();
    }

    private void onFoldChanged(WindowLayoutInfo info) {
        Rect halfOpened = null;
        for (DisplayFeature feature : info.getDisplayFeatures()) {
            if (feature instanceof FoldingFeature &&
                    ((FoldingFeature) feature).getState() == FoldingFeature.State.HALF_OPENED) {
                halfOpened = feature.getBounds();
            }
        }
        if (halfOpened == null ? fold != null : !halfOpened.equals(fold)) {
            fold = halfOpened;
            build(false);
        }
    }

    /** The part of the screen to use: all of it, or the side of the fold that's easy to touch. */
    private Rect getArea() {
        Rect area = new Rect(0, 0, getWidth(), getHeight());
        if (fold != null) {
            if (fold.width() >= fold.height()) {
                area.top = fold.bottom;
            } else {
                area.left = fold.right;
            }
        }
        return area;
    }

    private GlassDrawable glass(View view, GlassStyle style, float radius) {
        GlassDrawable glass = Glass.apply(view, style, radius);
        glass.setBackdrop(backdrop);
        glassViews.add(view);
        return glass;
    }

    public void onBackdropChanged() {
        for (View view : glassViews) {
            view.invalidate();
        }
    }

    private void build(boolean animate) {
        if (getWidth() == 0) {
            return;
        }
        removeAllViews();
        glassViews.clear();

        Rect area = getArea();
        int margin = px(16);
        int width = Math.min(px(780), area.width() - 2 * margin);
        int height = Math.min(px(540), area.height() - 2 * margin);
        boolean wide = area.width() >= px(WIDE_DP);

        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(px(18), px(14), px(18), px(18));
        // Taps between the options must not close the menu
        panel.setClickable(true);
        panel.setFocusable(false);
        glass(panel, GlassStyle.MENU_PANEL, 36);

        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(activity);
        Glass.setDisplayFont(title);
        title.setText(R.string.app_label);
        title.setTextColor(Glass.TEXT);
        title.setTextSize(34);
        title.setPadding(px(10), 0, 0, 0);
        header.addView(title, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        ImageView close = new ImageView(activity);
        close.setImageResource(R.drawable.ic_close);
        close.setPadding(px(14), px(14), px(14), px(14));
        close.setContentDescription(activity.getString(R.string.menu_close));
        close.setFocusable(true);
        close.setOnClickListener(v -> menu.hideMenu());
        glass(close, GlassStyle.MENU_ITEM, Glass.CAPSULE);
        Glass.makeSpringy(close, 1.12f);
        header.addView(close, new LinearLayout.LayoutParams(px(50), px(50)));
        panel.addView(header);

        LinearLayout tabs = new LinearLayout(activity);
        content = new ScrollView(activity);
        content.setVerticalScrollBarEnabled(false);
        // Shows that there is more to scroll to
        content.setVerticalFadingEdgeEnabled(true);
        content.setFadingEdgeLength(px(36));

        LinearLayout body = new LinearLayout(activity);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1);
        bodyParams.topMargin = px(10);
        int contentWidth;
        if (wide) {
            tabs.setOrientation(LinearLayout.VERTICAL);
            ScrollView scroller = new ScrollView(activity);
            scroller.setVerticalScrollBarEnabled(false);
            scroller.addView(tabs);
            body.addView(scroller, new LinearLayout.LayoutParams(px(178), LayoutParams.MATCH_PARENT));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1);
            params.leftMargin = px(14);
            body.addView(content, params);
            contentWidth = width - px(36 + 178 + 14);
        } else {
            body.setOrientation(LinearLayout.VERTICAL);
            HorizontalScrollView scroller = new HorizontalScrollView(activity);
            scroller.setHorizontalScrollBarEnabled(false);
            scroller.addView(tabs);
            body.addView(scroller);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1);
            params.topMargin = px(12);
            body.addView(content, params);
            contentWidth = width - px(36);
        }
        columns = contentWidth >= px(TWO_COLUMNS_DP) ? 2 : 1;
        panel.addView(body, bodyParams);

        addTabs(tabs, wide);

        LayoutParams params = new LayoutParams(width, height);
        params.leftMargin = area.left + (area.width() - width) / 2;
        params.topMargin = area.top + (area.height() - height) / 2;
        addView(panel, params);
        showPage();

        if (animate) {
            panel.setAlpha(0);
            panel.setScaleX(0.94f);
            panel.setScaleY(0.94f);
            panel.animate().alpha(1).scaleX(1).scaleY(1).setDuration(220)
                    .setInterpolator(new DecelerateInterpolator(2)).start();
        }
    }

    private void addTabs(LinearLayout tabs, boolean vertical) {
        for (GameMenu.Page page : GameMenu.Page.values()) {
            TextView tab = new TextView(activity);
            tab.setText(page.title);
            tab.setTextSize(16);
            tab.setMaxLines(1);
            tab.setGravity(Gravity.CENTER_VERTICAL);
            tab.setPadding(px(18), 0, px(18), 0);
            tab.setFocusable(true);
            GlassDrawable glass = glass(tab, GlassStyle.MENU_ITEM, Glass.CAPSULE);
            Glass.makeSpringy(tab, 1.03f);
            Runnable update = () -> {
                boolean selected = menu.getPage() == page;
                tab.setSelected(selected);
                tab.setTextColor(selected ? Glass.TEXT_ON_ACCENT : Glass.TEXT);
                Glass.setStyle(glass, selected ? GlassStyle.ACCENT : GlassStyle.MENU_ITEM);
            };
            update.run();
            tab.setTag(update);
            tab.setOnClickListener(v -> {
                menu.setPage(page);
                for (int i = 0; i < tabs.getChildCount(); i++) {
                    ((Runnable) tabs.getChildAt(i).getTag()).run();
                }
                showPage();
            });

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    vertical ? LayoutParams.MATCH_PARENT : LayoutParams.WRAP_CONTENT, px(50));
            if (vertical) {
                params.bottomMargin = px(8);
            } else {
                params.rightMargin = px(8);
            }
            tabs.addView(tab, params);
        }
    }

    /** Updates the page after an option was used, without moving anything unless it has to. */
    public void refresh() {
        List<String> labels = new ArrayList<>();
        for (GameMenu.MenuOption option : menu.getOptions()) {
            labels.add(option.label);
        }
        if (!labels.equals(shownLabels)) {
            int scroll = content.getScrollY();
            showPage();
            content.post(() -> content.scrollTo(0, scroll));
            return;
        }
        for (Runnable refresher : refreshers) {
            refresher.run();
        }
    }

    private void showPage() {
        List<GameMenu.MenuOption> options = menu.getOptions();
        shownLabels = new ArrayList<>();
        refreshers.clear();
        if (content.getChildCount() > 0) {
            removeGlass(content.getChildAt(0));
            content.removeAllViews();
        }

        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = null;
        for (int i = 0; i < options.size(); i++) {
            shownLabels.add(options.get(i).label);
            if (i % columns == 0) {
                row = new LinearLayout(activity);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                params.bottomMargin = px(10);
                list.addView(row, params);
            }
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                    // Both of a row are as tall as the taller one. An option on its own has no such pair.
                    i % columns == 0 && i == options.size() - 1 ? LayoutParams.WRAP_CONTENT : LayoutParams.MATCH_PARENT, 1);
            if (i % columns > 0) {
                params.leftMargin = px(10);
            }
            row.addView(createTile(options.get(i)), params);
        }
        if (row != null && options.size() % columns != 0) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, 1, 1);
            params.leftMargin = px(10);
            row.addView(new View(activity), params);
        }
        if (options.isEmpty()) {
            TextView empty = new TextView(activity);
            empty.setText(R.string.menu_no_server_commands);
            empty.setTextColor(Glass.TEXT_DIM);
            empty.setTextSize(16);
            empty.setPadding(px(10), px(14), px(10), 0);
            list.addView(empty);
        }
        content.addView(list);
        content.scrollTo(0, 0);
    }

    private void removeGlass(View view) {
        glassViews.remove(view);
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                removeGlass(((ViewGroup) view).getChildAt(i));
            }
        }
    }

    private View createTile(GameMenu.MenuOption option) {
        boolean isSwitch = option.kind == GameMenu.MenuOption.Kind.SWITCH;
        boolean isChoice = option.kind == GameMenu.MenuOption.Kind.CHOICE;

        LinearLayout tile = new LinearLayout(activity);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setMinimumHeight(px(62));
        tile.setPadding(px(18), px(10), px(14), px(10));
        tile.setFocusable(true);
        GlassDrawable glass = glass(tile, GlassStyle.MENU_ITEM, 22);
        Glass.makeSpringy(tile, 1.03f);

        TextView label = new TextView(activity);
        label.setText(option.label);
        label.setTextColor(Glass.TEXT);
        label.setTextSize(15.5f);
        label.setMaxLines(3);
        tile.addView(label, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));

        if (isSwitch) {
            GlassSwitch indicator = new GlassSwitch(activity, option.isOn());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            params.leftMargin = px(12);
            tile.addView(indicator, params);
            refreshers.add(() -> indicator.setOn(option.isOn()));
        } else if (isChoice) {
            Runnable update = () -> {
                Glass.setStyle(glass, option.isOn() ? GlassStyle.ACCENT : GlassStyle.MENU_ITEM);
                label.setTextColor(option.isOn() ? Glass.TEXT_ON_ACCENT : Glass.TEXT);
            };
            update.run();
            refreshers.add(update);
        }

        tile.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(isSwitch ? "android.widget.Switch" :
                        isChoice ? "android.widget.RadioButton" : "android.widget.Button");
                info.setCheckable(isSwitch || isChoice);
                info.setChecked(option.isOn());
            }
        });
        tile.setOnClickListener(v -> menu.select(option));
        return tile;
    }
}
