package com.limelight;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.HardwareRenderer;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RecordingCanvas;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.media.Image;
import android.media.ImageReader;
import android.os.Build;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.TextView;

import com.limelight.grid.PcGridAdapter;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.PairingManager;
import com.limelight.preferences.AddComputerManually;
import com.limelight.preferences.GlPreferences;
import com.limelight.preferences.StreamSettings;
import com.limelight.ui.GameMenuView;
import com.limelight.ui.glass.Glass;
import com.limelight.ui.glass.GlassBackdrop;
import com.limelight.ui.glass.GlassStyle;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.util.List;

/** Opens every redesigned screen, folded and unfolded, and saves a picture of each. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = DesignPreviewTest.UNFOLDED, shadows = {
        com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
public class DesignPreviewTest {
    static final String UNFOLDED = "w832dp-h750dp-land-xhdpi";
    static final String FOLDED = "w411dp-h914dp-port-xhdpi";

    @Before
    public void skipGpuDetection() {
        GlPreferences prefs = GlPreferences.readPreferences(RuntimeEnvironment.getApplication());
        prefs.glRenderer = "Test";
        prefs.savedFingerprint = Build.FINGERPRINT;
        prefs.writePreferences();
    }

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1));
    }

    private static void save(View view, String name) throws Exception {
        idle();
        int w = view.getWidth(), h = view.getHeight();
        assertTrue(w > 0 && h > 0);

        RenderNode root = new RenderNode("preview");
        root.setPosition(0, 0, w, h);
        RecordingCanvas canvas = root.beginRecording();
        view.draw(canvas);
        root.endRecording();

        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        try (ImageReader reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 1)) {
            HardwareRenderer renderer = new HardwareRenderer();
            renderer.setSurface(reader.getSurface());
            renderer.setContentRoot(root);
            renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw();
            try (Image image = reader.acquireNextImage()) {
                bitmap.copyPixelsFromBuffer(image.getPlanes()[0].getBuffer());
            }
            renderer.destroy();
        }

        File dir = new File("build/previews");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".jpg"))) {
            Bitmap.createScaledBitmap(bitmap, w * 5 / 8, h * 5 / 8, true).compress(Bitmap.CompressFormat.JPEG, 82, out);
        }
    }

    private static PcView.ComputerObject computer(String name, ComputerDetails.State state,
                                                  PairingManager.PairState paired, int game) {
        ComputerDetails details = new ComputerDetails();
        details.name = name;
        details.uuid = name;
        details.state = state;
        details.pairState = paired;
        details.runningGameId = game;
        return new PcView.ComputerObject(details);
    }

    private static void home(String name) throws Exception {
        PcView activity = Robolectric.buildActivity(PcView.class).setup().get();
        idle();
        Field field = PcView.class.getDeclaredField("pcGridAdapter");
        field.setAccessible(true);
        PcGridAdapter adapter = (PcGridAdapter) field.get(activity);
        adapter.addComputer(computer("BATTLESTATION", ComputerDetails.State.ONLINE, PairingManager.PairState.PAIRED, 7));
        adapter.addComputer(computer("Living room", ComputerDetails.State.OFFLINE, PairingManager.PairState.PAIRED, 0));
        adapter.addComputer(computer("Workshop", ComputerDetails.State.ONLINE, PairingManager.PairState.NOT_PAIRED, 0));
        adapter.notifyDataSetChanged();
        activity.findViewById(R.id.no_pc_found_layout).setVisibility(View.INVISIBLE);
        // Robolectric has no shader effects for live content, so the bar only bends the backdrop here
        Glass.apply(activity.findViewById(R.id.navBar), GlassStyle.BAR, 36);
        save(activity.getWindow().getDecorView(), name);
    }

    @Test
    public void homeUnfolded() throws Exception {
        home("home_unfolded");
    }

    @Test
    @Config(qualifiers = FOLDED)
    public void homeFolded() throws Exception {
        home("home_folded");
    }

    private static void settings(String name) throws Exception {
        Activity activity = Robolectric.buildActivity(StreamSettings.class).setup().get();
        save(activity.getWindow().getDecorView(), name);
    }

    @Test
    public void settingsUnfolded() throws Exception {
        settings("settings_unfolded");
    }

    @Test
    @Config(qualifiers = FOLDED)
    public void settingsFolded() throws Exception {
        settings("settings_folded");
    }

    @Test
    public void addPc() throws Exception {
        Activity activity = Robolectric.buildActivity(AddComputerManually.class).setup().get();
        save(activity.getWindow().getDecorView(), "add_pc");
    }

    /** The library's own layouts with made-up covers, because the real ones come from a PC. */
    @Test
    public void library() throws Exception {
        Activity activity = Robolectric.buildActivity(ProfilesActivity.class).setup().get();
        activity.setContentView(R.layout.activity_app_view);
        ViewGroup container = activity.findViewById(R.id.appFragmentContainer);
        activity.getLayoutInflater().inflate(R.layout.app_grid_view, container);
        ((TextView) activity.findViewById(R.id.appListText)).setText("BATTLESTATION");
        GridView grid = activity.findViewById(R.id.fragmentView);
        grid.setAdapter(new BaseAdapter() {
            @Override
            public int getCount() {
                return 18;
            }

            @Override
            public Object getItem(int i) {
                return i;
            }

            @Override
            public long getItemId(int i) {
                return i;
            }

            @Override
            public View getView(int i, View convertView, ViewGroup parent) {
                View item = activity.getLayoutInflater().inflate(R.layout.app_grid_item, parent, false);
                item.findViewById(R.id.grid_image).setBackgroundColor(
                        android.graphics.Color.HSVToColor(new float[]{i * 47 % 360, 0.6f, 0.75f}));
                ((TextView) item.findViewById(R.id.grid_text)).setText("Game " + (i + 1));
                return item;
            }
        });
        // Robolectric has no shader effects for live content, so the bar only bends the backdrop here
        Glass.apply(activity.findViewById(R.id.topBar), GlassStyle.BAR, 34);
        idle();
        grid.scrollListBy(110);
        save(activity.getWindow().getDecorView(), "library");
    }

    private static void setAllowMouseMode(Game game) throws Exception {
        Field field = Game.class.getDeclaredField("allowChangeMouseMode");
        field.setAccessible(true);
        field.set(game, true);
    }

    private static void menu(String name, GameMenu.Page page) throws Exception {
        Activity activity = Robolectric.buildActivity(ProfilesActivity.class).setup().get();
        View decor = activity.getWindow().getDecorView();
        int w = decor.getWidth(), h = decor.getHeight();
        Bitmap game = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(game);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0, 0, w, h, new int[]{0xFF17325C, 0xFFB5577A, 0xFFF0A35E}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        for (int i = 0; i < 26; i++) {
            paint.setColor(i % 3 == 0 ? 0xFF10131F : i % 3 == 1 ? 0xFF2D2A45 : 0xFFFFE0A8);
            float x = i * w / 26f;
            canvas.drawRect(x, h * (0.25f + (i * 37 % 50) / 100f), x + w / 34f, h, paint);
        }
        GlassBackdrop backdrop = new GlassBackdrop() {
            private final Bitmap small = Bitmap.createScaledBitmap(game, w / 6, h / 6, true);

            @Override
            public Bitmap getBlurred() {
                return small;
            }

            @Override
            public void getBlurredToView(View view, Matrix out) {
                int[] at = new int[2];
                view.getLocationInWindow(at);
                out.setScale(6, 6);
                out.postTranslate(-at[0], -at[1]);
            }

            @Override
            public void drawBehind(View view, Canvas c) {}
        };

        Game mock = org.mockito.Mockito.mock(Game.class);
        org.mockito.Mockito.when(mock.getMouseModeOptions()).thenReturn(java.util.Arrays.asList(
                new com.limelight.utils.MouseModeOption(0, "Multi-touch"),
                new com.limelight.utils.MouseModeOption(2, "Trackpad")));
        org.mockito.Mockito.when(mock.getMouseMode()).thenReturn(2);
        setAllowMouseMode(mock);
        org.mockito.Mockito.when(mock.getResources()).thenReturn(activity.getResources());
        org.mockito.Mockito.when(mock.getServerCmds()).thenReturn(new java.util.ArrayList<>());
        org.mockito.Mockito.when(mock.isHandheldLayoutOn()).thenReturn(true);
        org.mockito.Mockito.when(mock.isVirtualControllerShown()).thenReturn(true);
        org.mockito.Mockito.when(mock.isCoverScreenOn()).thenReturn(true);
        GameMenu menu = new GameMenu(mock);
        menu.setPage(page);
        activity.setContentView(new GameMenuView(activity, menu, backdrop));
        decor.setBackground(new android.graphics.drawable.BitmapDrawable(activity.getResources(), game));
        save(decor, name);
    }

    @Test
    public void menuUnfolded() throws Exception {
        menu("menu_unfolded", GameMenu.Page.CONTROLS);
    }

    @Test
    @Config(qualifiers = FOLDED)
    public void menuFolded() throws Exception {
        menu("menu_folded", GameMenu.Page.TOUCH);
    }
}
