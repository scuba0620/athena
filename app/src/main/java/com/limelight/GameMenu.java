package com.limelight;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.SurfaceView;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Toast;

import com.limelight.binding.input.GameInputDevice;
import com.limelight.binding.input.KeyboardTranslator;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.ui.GameMenuView;
import com.limelight.ui.glass.GlassBackdrop;
import com.limelight.ui.glass.GothicBackdrop;
import com.limelight.ui.glass.StreamBackdrop;
import com.limelight.utils.KeyConfigHelper;
import com.limelight.utils.KeyMapper;
import com.limelight.utils.MouseModeOption;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Provide options for ongoing Game Stream.
 * <p>
 * Shown on back action in game activity. It stays open until it's closed, except for options that
 * need the game's window, such as the soft keyboard.
 */
public class GameMenu implements Game.GameMenuCallbacks {

    public static final long KEY_UP_DELAY = 25;
    private static final long TEST_GAME_FOCUS_DELAY = 10;

    public static final String PREF_NAME = "specialPrefs"; // SharedPreferences的名称

    public static final String KEY_NAME = "special_key"; // 要保存的键名称

    public interface State {
        boolean isOn();
    }

    public static class MenuOption {
        public enum Kind { ACTION, SWITCH, CHOICE }

        public final String label;
        public final Kind kind;
        private final Runnable runnable;
        private final State state;
        private boolean closes;

        private MenuOption(String label, Kind kind, State state, Runnable runnable) {
            this.label = label;
            this.kind = kind;
            this.state = state;
            this.runnable = runnable;
        }

        public MenuOption(String label, boolean withGameFocus, Runnable runnable) {
            this(label, Kind.ACTION, null, runnable);
        }

        public MenuOption(String label, Runnable runnable) {
            this(label, Kind.ACTION, null, runnable);
        }

        /** For options that can't do their job while the menu covers the game. */
        MenuOption closing() {
            closes = true;
            return this;
        }

        public boolean isOn() {
            return state != null && state.isOn();
        }
    }

    public enum Page {
        SESSION(R.string.menu_page_session),
        SCREEN(R.string.menu_page_screen),
        CONTROLS(R.string.menu_page_controls),
        TOUCH(R.string.menu_page_touch),
        KEYS(R.string.menu_page_keys),
        SERVER(R.string.menu_page_server);

        public final int title;

        Page(int title) {
            this.title = title;
        }
    }

    private final Game game;
    private final Context dialogScreenContext;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private Dialog dialog;
    private GameMenuView view;
    private StreamBackdrop backdrop;
    private GameInputDevice device;
    // Opens where it was left
    private Page page = Page.SESSION;

    public GameMenu(Game game, Context dialogScreenContext) {
        this.game = game;
        this.dialogScreenContext = dialogScreenContext;
    }

    public GameMenu(Game game) {
        this.game = game;
        this.dialogScreenContext = game;
    }

    private String getString(int id) {
        return game.getResources().getString(id);
    }

    private void sendKeys(short[] keys) {
        game.sendKeys(keys);
    }

    private void runWithGameFocus(Runnable runnable) {
        // Ensure that the Game activity is still active (not finished)
        if (game.isFinishing()) {
            return;
        }
        // Check if the game window has focus again, if not try again after delay
        if (!game.hasWindowFocus() && dialogScreenContext instanceof Game) {
            handler.postDelayed(() -> runWithGameFocus(runnable), TEST_GAME_FOCUS_DELAY);
            return;
        }
        // Game Activity has focus, run runnable
        runnable.run();
    }

    public void select(MenuOption option) {
        if (option.closes) {
            hideMenu();
            if (option.runnable != null) {
                runWithGameFocus(option.runnable);
            }
            return;
        }
        option.runnable.run();
        // The option may have changed others too, such as the gamepad that comes with a layout
        if (view != null) {
            view.refresh();
        }
    }

    private MenuOption action(int label, Runnable runnable) {
        return new MenuOption(getString(label), runnable);
    }

    private MenuOption toggle(int label, State state, Runnable runnable) {
        return new MenuOption(getString(label), MenuOption.Kind.SWITCH, state, runnable);
    }

    public Page getPage() {
        return page;
    }

    public void setPage(Page page) {
        this.page = page;
    }

    public List<MenuOption> getOptions() {
        switch (page) {
            case SCREEN:
                return getScreenOptions();
            case CONTROLS:
                return getControlOptions();
            case TOUCH:
                return getTouchOptions();
            case KEYS:
                return getKeyOptions();
            case SERVER:
                return getServerOptions();
            default:
                return getSessionOptions();
        }
    }

    private List<MenuOption> getSessionOptions() {
        List<MenuOption> options = new ArrayList<>();
        options.add(new MenuOption(getString(R.string.menu_resume), null).closing());
        options.add(action(R.string.game_menu_disconnect, game::disconnect).closing());
        options.add(action(R.string.game_menu_quit_session, game::quit).closing());
        options.add(action(R.string.game_menu_upload_clipboard, () -> game.sendClipboard(true)));
        // A delay of 0 is for automatic syncing, which waits while the menu is open
        options.add(action(R.string.game_menu_fetch_clipboard, () -> game.getClipboard(1)));
        options.add(action(R.string.game_menu_task_manager, () -> sendKeys(new short[]{
                KeyboardTranslator.VK_LCONTROL, KeyboardTranslator.VK_LSHIFT, KeyboardTranslator.VK_ESCAPE})));
        return options;
    }

    private List<MenuOption> getScreenOptions() {
        List<MenuOption> options = new ArrayList<>();
        options.add(toggle(R.string.menu_stats, game::isHudShown, game::toggleHUD));
        options.add(toggle(R.string.menu_zoom, game::isZoomModeEnabled, game::toggleZoomMode));
        options.add(toggle(R.string.menu_floating, game::isFloatingButtonShown, game::toggleFloatingButtonVisibility));
        if (dialogScreenContext == game) {
            options.add(action(R.string.game_menu_rotate_screen, game::rotateScreen));
        }
        return options;
    }

    private List<MenuOption> getControlOptions() {
        List<MenuOption> options = new ArrayList<>();
        if (!game.isOnExternalDisplay()) {
            options.add(toggle(R.string.menu_gamepad, game::isVirtualControllerShown, game::toggleVirtualController));
            options.add(toggle(R.string.menu_handheld, game::isHandheldLayoutOn, game::toggleHandheldLayout));
            if (game.isHandheldLayoutOn()) {
                options.add(toggle(R.string.menu_handheld_keyboard, game::isHandheldKeyboardShown, game::toggleHandheldKeyboard));
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                options.add(toggle(R.string.menu_cover, game::isCoverScreenOn, game::toggleCoverScreenTriggers));
                options.add(toggle(R.string.menu_cover_slide_only, game::isCoverSlideOnly, game::toggleCoverSlideOnly));
                options.add(toggle(R.string.menu_cover_gradual, game::isCoverGradual, game::toggleCoverGradual));
                options.add(action(R.string.menu_edit_cover, game::editCoverScreenTriggers).closing());
            }
        }
        options.add(toggle(R.string.menu_special_keys, game::isKeyboardControllerShown, game::toggleKeyboardController));
        options.add(toggle(R.string.menu_pc_keyboard, game::isKeyboardLayoutVisible, game::toggleFullKeyboard));
        options.add(action(R.string.menu_android_keyboard, game::toggleKeyboard).closing());
        if (device != null) {
            options.addAll(device.getGameMenuOptions());
        }
        return options;
    }

    private List<MenuOption> getTouchOptions() {
        List<MenuOption> options = new ArrayList<>();
        if (game.allowChangeMouseMode) {
            for (MouseModeOption mode : game.getMouseModeOptions()) {
                if (mode.index != -1) {
                    options.add(new MenuOption(mode.label, MenuOption.Kind.CHOICE,
                            () -> game.getMouseMode() == mode.index, () -> game.selectMouseMode(mode.index)));
                }
            }
            options.add(toggle(R.string.menu_local_cursor, game::isLocalCursorShown, () -> game.selectMouseMode(-1)));
        }
        options.add(toggle(R.string.menu_touch_sensitivity, game::isTouchSensitivityOn, game::switchTouchSensitivity));
        return options;
    }

    private List<MenuOption> getServerOptions() {
        List<MenuOption> options = new ArrayList<>();
        List<String> commands = game.getServerCmds();
        for (int i = 0; i < commands.size(); i++) {
            int index = i;
            options.add(new MenuOption(commands.get(i), () -> game.sendExecServerCmd(index)));
        }
        return options;
    }

    private List<MenuOption> getKeyOptions() {
        List<MenuOption> options = new ArrayList<>();

        if(!PreferenceConfiguration.readPreferences(game).disableDefaultExtraKeys){
            options.add(new MenuOption(getString(R.string.game_menu_send_keys_esc),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_ESCAPE})));

            options.add(new MenuOption(getString(R.string.game_menu_send_keys_f11),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_F11})));

            options.add(new MenuOption(getString(R.string.game_menu_send_keys_alt_f4),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_LMENU, KeyboardTranslator.VK_F4})));

            options.add(new MenuOption(getString(R.string.game_menu_send_keys_alt_enter),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_LMENU, KeyboardTranslator.VK_RETURN})));

            options.add(new MenuOption(getString(R.string.game_menu_send_keys_ctrl_v),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_LCONTROL, KeyboardTranslator.VK_V})));

            options.add(new MenuOption(getString(R.string.game_menu_send_keys_win),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_LWIN})));

            options.add(new MenuOption(getString(R.string.game_menu_send_keys_win_d),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_LWIN, KeyboardTranslator.VK_D})));

            options.add(new MenuOption(getString(R.string.game_menu_send_keys_win_g),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_LWIN, KeyboardTranslator.VK_G})));

            options.add(new MenuOption(getString(R.string.game_menu_send_keys_ctrl_alt_tab),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_LCONTROL, KeyboardTranslator.VK_LMENU, KeyboardTranslator.VK_TAB})));

            options.add(new MenuOption(getString(R.string.game_menu_send_keys_shift_tab),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_LSHIFT, KeyboardTranslator.VK_TAB})));

            options.add(new MenuOption(getString(R.string.game_menu_send_keys_win_shift_left),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_LWIN, KeyboardTranslator.VK_LSHIFT, KeyboardTranslator.VK_LEFT})));

            options.add(new MenuOption(getString(R.string.game_menu_send_keys_ctrl_alt_shift_f1),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_LCONTROL,KeyboardTranslator.VK_LMENU, KeyboardTranslator.VK_LSHIFT, KeyboardTranslator.VK_F1})));

            options.add(new MenuOption(getString(R.string.game_menu_send_keys_ctrl_alt_shift_f12),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_LCONTROL,KeyboardTranslator.VK_LMENU, KeyboardTranslator.VK_LSHIFT, KeyboardTranslator.VK_F12})));

            options.add(new MenuOption(getString(R.string.game_menu_send_keys_alt_b),
                    () -> sendKeys(new short[]{KeyboardTranslator.VK_LWIN, KeyboardTranslator.VK_LMENU, KeyboardTranslator.VK_B})));
        }

        // Import custom shortcuts
        SharedPreferences preferences = game.getSharedPreferences(PREF_NAME, Activity.MODE_PRIVATE);
        String value = preferences.getString(KEY_NAME,"");

        if(!TextUtils.isEmpty(value)){
            try {
                KeyConfigHelper.ShortcutFile shortcutFile = KeyConfigHelper.parseShortcutFile(value);
                if (shortcutFile != null && shortcutFile.data != null && !shortcutFile.data.isEmpty()) {
                    List<KeyConfigHelper.Shortcut> data = shortcutFile.data;
                    for (KeyConfigHelper.Shortcut sc : data) {
                        List<String> keys = sc.keys;
                        short[] keyCodes = new short[keys.size()];

                        for (int i = 0; i < keys.size(); i++) {
                            String code = keys.get(i);
                            int keycode;

                            if (code.startsWith("0x")) {               // literal hex value
                                keycode = Integer.parseInt(code.substring(2), 16);
                            } else if (code.startsWith("VK_")) {       // symbolic constant in KeyMapper
                                Field field = KeyMapper.class.getDeclaredField(code);
                                keycode = field.getInt(null);
                            } else {                                   // unsupported
                                throw new IllegalArgumentException("Unknown key code: " + code);
                            }
                            keyCodes[i] = (short) keycode;
                        }

                        // Whatever MenuOption looks like in your project
                        MenuOption option = new MenuOption(sc.name, () -> sendKeys(keyCodes));
                        options.add(option);
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
                Toast.makeText(game,getString(R.string.wrong_import_format),Toast.LENGTH_SHORT).show();
            }
        }
        return options;
    }

    public void showMenu(GameInputDevice device) {
        if (isMenuOpen()) {
            return;
        }
        this.device = device;

        GlassBackdrop glassBackdrop = GothicBackdrop.INSTANCE;
        if (dialogScreenContext == game && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            SurfaceView video = game.getStreamSurfaceView();
            if (video != null) {
                backdrop = new StreamBackdrop(game, video, () -> {
                    if (view != null) {
                        view.onBackdropChanged();
                    }
                });
                glassBackdrop = backdrop;
            }
        }

        view = new GameMenuView((Activity) dialogScreenContext, this, glassBackdrop);
        dialog = new Dialog(dialogScreenContext, R.style.GameMenuTheme);
        dialog.setContentView(view);
        dialog.setOnDismissListener(d -> onDismissed());

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.getAttributes().layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            }
            // Keep the system bars hidden. They come back for a window that can take focus, unless
            // it only gets focus once it's on screen.
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN |
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        }
        dialog.show();
        if (window != null) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        }

        if (backdrop != null) {
            backdrop.start();
        }
    }

    private void onDismissed() {
        if (backdrop != null) {
            backdrop.stop();
            backdrop = null;
        }
        dialog = null;
        view = null;
    }

    @Override
    public void hideMenu() {
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }
    }

    @Override
    public boolean isMenuOpen() {
        return dialog != null && dialog.isShowing();
    }
}
