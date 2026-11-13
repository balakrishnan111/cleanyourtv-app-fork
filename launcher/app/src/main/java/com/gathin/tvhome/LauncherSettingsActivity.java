package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Remote-friendly settings owned by the launcher; system settings stay one row away. */
public final class LauncherSettingsActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    static final String EXTRA_REORDER = "com.gathin.tvhome.extra.REORDER_FROM_SETTINGS";
    private static final int REQ_PICK_WALLPAPER = 1001;
    private SharedPreferences choices;
    private final TextView[] columnChoices = new TextView[5];
    private final TextView[] rowChoices = new TextView[4];
    private static final int[] DOCK_OPACITIES = {100, 70, 50, 30, 0};
    private final TextView[] dockChoices = new TextView[DOCK_OPACITIES.length];
    private static final String[] CLOCK_FORMATS = {"system", "12", "24"};
    private final TextView[] clockChoices = new TextView[CLOCK_FORMATS.length];
    private TextView themeChoice;
    private TextView wallpaperChoice;
    private TextView animationsChoice;
    private TextView advancedChoice;
    private TextView followThemeChoice;
    private TextView openOnStartChoice;
    private TextView bootToLiveTvChoice;
    private TextView liveTvInputChoice;
    private TextView handleViewInputsChoice;
    private TextView inputsConnectedOnlyChoice;
    private TextView dockBandChoice;
    private TextView dockGlassChoice;
    private TextView glowStyleChoice;
    private TextView glassStyleChoice;
    private TextView cinematicHomeChoice;
    private Config config;
    private int columns;
    private int rowsBelowDock;
    private int dockOpacity;
    private String clockFormat;
    private boolean animations;
    private boolean advancedEffects;
    private boolean bootToLiveTv;
    private String liveTvInputId;

    private static final String[] RESETTABLE_KEYS = {
            "columns", Config.ROWS_BELOW_DOCK_KEY, "animations", "advanced_effects",
            Config.WALLPAPER_CHOICE_KEY, Config.DOCK_OPACITY_KEY, Config.CLOCK_FORMAT_KEY,
            OpenOnStart.KEY, Config.BOOT_TO_LIVE_TV_KEY, Config.LIVE_TV_INPUT_ID_KEY,
            Config.HANDLE_VIEW_INPUTS_KEY, Config.INPUTS_CONNECTED_ONLY_KEY,
            Config.DOCK_BAND_KEY, Config.DOCK_GLASS_KEY, Config.GLOW_STYLE_KEY,
            Config.GLASS_STYLE_KEY, Config.CINEMATIC_HOME_KEY, "selected_theme"
    };

    private static final String[] THEMES = {"Default", "Minimal", "Glass", "Cinematic", "Retro", "Six Columns"};

    private static String themeJson(int idx) {
        switch (idx) {
            case 1: return "{\"background_color\":\"#0E0F12\",\"columns\":5,\"dock_glass\":true,\"dock_opacity\":50,\"wallpaper\":false}";
            case 2: return "{\"background_color\":\"#090C14\",\"columns\":5,\"dock_glass\":true,\"dock_opacity\":70,\"app_glow\":true,\"wallpaper\":true}";
            case 3: return "{\"background_color\":\"#090C14\",\"columns\":6,\"dock_glass\":true,\"dock_opacity\":65,\"wallpaper\":true}";
            case 4: return "{\"background_color\":\"#000000\",\"columns\":5,\"dock_glass\":false,\"dock_opacity\":100,\"wallpaper\":true}";
            case 5: return "{\"columns\":6,\"dock_row\":true,\"dock_opacity\":70,\"dock_glass\":true}";
            default: return "{}";
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_launcher_settings);
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        this.config = Config.load(this);
        View reorderChoice = findViewById(R.id.reorderChoice);
        reorderChoice.setVisibility(config.launcherSettingsButton ? View.VISIBLE : View.GONE);
        reorderChoice.setOnClickListener(v -> {
            setResult(RESULT_OK, new Intent().putExtra(EXTRA_REORDER, true));
            finish();
        });
        columns = config.columns;
        rowsBelowDock = config.rowsBelowDock;
        dockOpacity = config.dockOpacity;
        clockFormat = config.clockFormat;
        animations = config.animations;
        advancedEffects = config.animations && config.advancedEffects;
        bootToLiveTv = choices.getBoolean(Config.BOOT_TO_LIVE_TV_KEY, config.bootToLiveTv);
        liveTvInputId = choices.getString(Config.LIVE_TV_INPUT_ID_KEY, config.liveTvInputId);

        int[] ids = {R.id.columns4, R.id.columns5, R.id.columns6, R.id.columns7, R.id.columns8};
        for (int i = 0; i < ids.length; i++) {
            final int value = i + 4;
            columnChoices[i] = findViewById(ids[i]);
            columnChoices[i].setOnClickListener(v -> {
                if (columns == value) return;
                columns = value;
                choices.edit().putInt("columns", value).apply();
                changed();
                refresh();
            });
        }
        int[] rowIds = {R.id.rows0, R.id.rows1, R.id.rows2, R.id.rows3};
        for (int i = 0; i < rowIds.length; i++) {
            final int value = i;
            rowChoices[i] = findViewById(rowIds[i]);
            rowChoices[i].setOnClickListener(v -> {
                if (rowsBelowDock == value) return;
                rowsBelowDock = value;
                choices.edit().putInt(Config.ROWS_BELOW_DOCK_KEY, value).apply();
                changed();
                refresh();
            });
        }
        int[] dockIds = {R.id.dock100, R.id.dock70, R.id.dock50, R.id.dock30, R.id.dock0};
        for (int i = 0; i < dockIds.length; i++) {
            final int value = DOCK_OPACITIES[i];
            dockChoices[i] = findViewById(dockIds[i]);
            dockChoices[i].setOnClickListener(v -> {
                if (dockOpacity == value) return;
                dockOpacity = value;
                choices.edit().putInt(Config.DOCK_OPACITY_KEY, value).apply();
                changed();
                refresh();
            });
        }
        int[] clockIds = {R.id.clockSystem, R.id.clock12, R.id.clock24};
        for (int i = 0; i < clockIds.length; i++) {
            final String value = CLOCK_FORMATS[i];
            clockChoices[i] = findViewById(clockIds[i]);
            clockChoices[i].setOnClickListener(v -> {
                if (value.equals(clockFormat)) return;
                clockFormat = value;
                choices.edit().putString(Config.CLOCK_FORMAT_KEY, value).apply();
                changed();
                refresh();
            });
        }
        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            findViewById(android.R.id.content).setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (getResources().getBoolean(R.bool.rtl_app_grid)) {
            reverseRow(columnChoices);
            reverseRow(rowChoices);
            reverseRow(dockChoices);
            reverseRow(clockChoices);
        }

        themeChoice = findViewById(R.id.themeChoice);
        themeChoice.setOnClickListener(v -> showDialog(R.string.theme_label, THEMES,
                indexOf(THEMES, choices.getString("selected_theme", "Default")), which -> {
            String name = THEMES[which];
            choices.edit().putString("selected_theme", name).apply();
            File dir = Config.dir(this);
            if (dir != null) {
                File conf = new File(dir, Config.FILE_NAME);
                if (which == 0) conf.delete();
                else {
                    try (FileOutputStream out = new FileOutputStream(conf)) {
                        out.write(themeJson(which).getBytes(StandardCharsets.UTF_8));
                    } catch (IOException ignored) {}
                }
            }
            changed();
            Toast.makeText(this, R.string.theme_applied, Toast.LENGTH_SHORT).show();
            refresh();
        }));

        wallpaperChoice = findViewById(R.id.wallpaperChoice);
        wallpaperChoice.setOnClickListener(v -> showWallpaperPicker());

        animationsChoice = findViewById(R.id.animationsChoice);
        animationsChoice.setOnClickListener(v -> {
            animations = !animations;
            if (!animations) advancedEffects = false;
            choices.edit().putBoolean("animations", animations)
                    .putBoolean("advanced_effects", advancedEffects).apply();
            changed();
            refresh();
        });
        advancedChoice = findViewById(R.id.advancedChoice);
        advancedChoice.setOnClickListener(v -> {
            if (advancedEffects) {
                setAdvanced(false);
            } else {
                new AlertDialog.Builder(this)
                        .setTitle(R.string.advanced_effects)
                        .setMessage(R.string.advanced_effects_warning)
                        .setPositiveButton(R.string.enable, (dialog, which) -> setAdvanced(true))
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            }
        });

        bootToLiveTvChoice = findViewById(R.id.bootToLiveTvChoice);
        bootToLiveTvChoice.setOnClickListener(v -> {
            bootToLiveTv = !bootToLiveTv;
            choices.edit().putBoolean(Config.BOOT_TO_LIVE_TV_KEY, bootToLiveTv).apply();
            getSharedPreferences(OpenOnStart.BOOT_PREFS, MODE_PRIVATE).edit().remove(OpenOnStart.BOOT_KEY).apply();
            changed();
            refresh();
        });

        liveTvInputChoice = findViewById(R.id.liveTvInputChoice);
        liveTvInputChoice.setOnClickListener(v -> showLiveTvInputPicker());

        openOnStartChoice = findViewById(R.id.openOnStartChoice);
        openOnStartChoice.setOnClickListener(v -> showOpenOnStartPicker());

        dockBandChoice = findViewById(R.id.dockBandChoice);
        dockBandChoice.setOnClickListener(v -> toggle(Config.DOCK_BAND_KEY, config.dockBand));

        dockGlassChoice = findViewById(R.id.dockGlassChoice);
        dockGlassChoice.setOnClickListener(v -> toggle(Config.DOCK_GLASS_KEY, config.dockGlass));

        cinematicHomeChoice = findViewById(R.id.cinematicHomeChoice);
        cinematicHomeChoice.setOnClickListener(v -> toggle(Config.CINEMATIC_HOME_KEY, config.cinematicHome));

        glowStyleChoice = findViewById(R.id.glowStyleChoice);
        glowStyleChoice.setOnClickListener(v -> {
            String[] styles = {Config.GLOW_RADIAL, Config.GLOW_HORIZON};
            String cur = choices.getString(Config.GLOW_STYLE_KEY, config.glowStyle);
            int idx = Config.GLOW_HORIZON.equalsIgnoreCase(cur) ? 1 : 0;
            showDialog(R.string.glow_style_label, styles, idx, which -> {
                choices.edit().putString(Config.GLOW_STYLE_KEY, styles[which]).apply();
                changed();
                refresh();
            });
        });

        glassStyleChoice = findViewById(R.id.glassStyleChoice);
        glassStyleChoice.setOnClickListener(v -> {
            String[] styles = {Config.GLASS_DEFAULT, Config.GLASS_RIM, Config.GLASS_HALO};
            String cur = choices.getString(Config.GLASS_STYLE_KEY, config.glassStyle);
            int idx = Config.GLASS_RIM.equalsIgnoreCase(cur) ? 1 : Config.GLASS_HALO.equalsIgnoreCase(cur) ? 2 : 0;
            showDialog(R.string.glass_style_label, styles, idx, which -> {
                choices.edit().putString(Config.GLASS_STYLE_KEY, styles[which]).apply();
                changed();
                refresh();
            });
        });

        handleViewInputsChoice = findViewById(R.id.handleViewInputsChoice);
        handleViewInputsChoice.setOnClickListener(v -> toggle(Config.HANDLE_VIEW_INPUTS_KEY, config.handleViewInputs));

        inputsConnectedOnlyChoice = findViewById(R.id.inputsConnectedOnlyChoice);
        inputsConnectedOnlyChoice.setOnClickListener(v -> toggle(Config.INPUTS_CONNECTED_ONLY_KEY, config.inputsConnectedOnly));

        followThemeChoice = findViewById(R.id.followThemeChoice);
        followThemeChoice.setOnClickListener(v -> {
            if (!hasOnTvChoices()) return;
            SharedPreferences.Editor editor = choices.edit();
            for (String k : RESETTABLE_KEYS) editor.remove(k);
            editor.commit();
            config = Config.load(this);
            columns = config.columns;
            rowsBelowDock = config.rowsBelowDock;
            dockOpacity = config.dockOpacity;
            clockFormat = config.clockFormat;
            animations = config.animations;
            advancedEffects = config.animations && config.advancedEffects;
            bootToLiveTv = config.bootToLiveTv;
            liveTvInputId = config.liveTvInputId;
            changed();
            refresh();
        });
        findViewById(R.id.defaultHomeChoice).setOnClickListener(v ->
                open(new Intent(this, HomeSettingsActivity.class)));
        findViewById(R.id.tvSettingsChoice).setOnClickListener(v ->
                open(SystemSettings.intent(this, Settings.ACTION_SETTINGS)));
        refresh();
        if (config.launcherSettingsButton) reorderChoice.requestFocus();
        else columnChoices[Math.max(0, Math.min(columns - 4, columnChoices.length - 1))].requestFocus();
    }

    private void reverseRow(TextView[] views) {
        LinearLayout row = (LinearLayout) views[0].getParent();
        row.removeAllViews();
        for (int i = views.length - 1; i >= 0; i--) row.addView(views[i]);
    }

    interface ChoiceListener {
        void onChoice(int which);
    }

    private void showDialog(int titleRes, String[] items, int checked, ChoiceListener listener) {
        new AlertDialog.Builder(this)
                .setTitle(titleRes)
                .setSingleChoiceItems(items, checked, (dialog, which) -> {
                    dialog.dismiss();
                    listener.onChoice(which);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showLiveTvInputPicker() {
        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        List<String[]> inputList = new ArrayList<>();
        inputList.add(new String[]{getString(R.string.live_tv_input_default), ""});
        if (tim != null) {
            for (TvInputInfo info : tim.getTvInputList()) {
                if (info.isPassthroughInput()) {
                    CharSequence label = info.loadLabel(this);
                    inputList.add(new String[]{label != null ? label.toString() : info.getId(), info.getId()});
                }
            }
        }
        String[] labels = new String[inputList.size()];
        int checked = 0;
        for (int i = 0; i < inputList.size(); i++) {
            labels[i] = inputList.get(i)[0];
            if (inputList.get(i)[1].equals(liveTvInputId)) checked = i;
        }
        showDialog(R.string.live_tv_input_label, labels, checked, which -> {
            liveTvInputId = inputList.get(which)[1];
            if (liveTvInputId.isEmpty()) {
                choices.edit().remove(Config.LIVE_TV_INPUT_ID_KEY).apply();
            } else {
                choices.edit().putString(Config.LIVE_TV_INPUT_ID_KEY, liveTvInputId)
                        .putBoolean(Config.BOOT_TO_LIVE_TV_KEY, true).apply();
                bootToLiveTv = true;
            }
            getSharedPreferences(OpenOnStart.BOOT_PREFS, MODE_PRIVATE).edit().remove(OpenOnStart.BOOT_KEY).apply();
            changed();
            refresh();
        });
    }

    private String getLiveTvInputLabel(String id) {
        if (id == null || id.isEmpty()) return getString(R.string.live_tv_input_default);
        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (tim != null) {
            try {
                TvInputInfo info = tim.getTvInputInfo(id);
                if (info != null && info.loadLabel(this) != null) return info.loadLabel(this).toString();
            } catch (Exception ignored) {}
        }
        int slash = id.lastIndexOf('/');
        return slash >= 0 ? id.substring(slash + 1) : id;
    }

    private void showWallpaperPicker() {
        List<File> images = new ArrayList<>();
        File dir = Config.dir(this);
        if (dir != null) {
            images.addAll(WallpaperRotation.images(new File(dir, "wallpapers")));
            File single = new File(dir, Config.WALLPAPER_NAME);
            if (single.isFile()) images.add(single);
            File custom = new File(dir, "custom_wallpaper.jpg");
            if (custom.isFile() && !images.contains(custom)) images.add(custom);
        }

        File[] searchDirs = {new File("/sdcard/Download"), new File("/sdcard/Pictures")};
        for (File d : searchDirs) {
            File[] files = d.listFiles();
            if (files != null) {
                for (File f : files) {
                    String n = f.getName().toLowerCase();
                    if (f.isFile() && (n.endsWith(".jpg") || n.endsWith(".png") || n.endsWith(".webp"))) {
                        if (!images.contains(f)) images.add(f);
                    }
                }
            }
        }

        String[] labels = new String[images.size() + 2];
        labels[0] = getString(R.string.wallpaper_pick_file);
        for (int i = 0; i < images.size(); i++) labels[i + 1] = images.get(i).getName();
        labels[images.size() + 1] = getString(R.string.wallpaper_none);

        String current = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        int checked = "none".equals(current) ? labels.length - 1 : indexOfFile(images, current) + 1;
        if (checked < 1) checked = -1;

        new AlertDialog.Builder(this)
                .setTitle(R.string.wallpaper_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 0) {
                        Intent pick = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
                        try {
                            startActivityForResult(pick, REQ_PICK_WALLPAPER);
                        } catch (ActivityNotFoundException e) {
                            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
                        }
                    } else if (which == labels.length - 1) {
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY, "none").apply();
                        changed();
                        refresh();
                    } else {
                        File chosenFile = images.get(which - 1);
                        choices.edit().putString(Config.WALLPAPER_CHOICE_KEY, chosenFile.getAbsolutePath()).apply();
                        changed();
                        Toast.makeText(this, R.string.wallpaper_applied, Toast.LENGTH_SHORT).show();
                        refresh();
                    }
                })
                .setNeutralButton(R.string.wallpaper_theme_default, (dialog, which) -> {
                    choices.edit().remove(Config.WALLPAPER_CHOICE_KEY).apply();
                    changed();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_WALLPAPER && resultCode == RESULT_OK && data != null && data.getData() != null) {
            File dir = Config.dir(this);
            if (dir == null) return;
            File dest = new File(dir, "custom_wallpaper.jpg");
            try (InputStream in = getContentResolver().openInputStream(data.getData());
                 FileOutputStream out = new FileOutputStream(dest)) {
                if (in == null) return;
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            } catch (IOException e) {
                Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
                return;
            }
            choices.edit().putString(Config.WALLPAPER_CHOICE_KEY, dest.getAbsolutePath()).apply();
            changed();
            refresh();
            Toast.makeText(this, R.string.wallpaper_applied, Toast.LENGTH_SHORT).show();
        }
    }

    private void showOpenOnStartPicker() {
        PackageManager pm = getPackageManager();
        List<String[]> apps = new ArrayList<>();
        Intent tv = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(tv, 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            boolean seen = false;
            for (String[] a : apps) seen |= a[1].equals(pkg);
            if (!seen) apps.add(new String[]{r.loadLabel(pm).toString(), pkg});
        }
        Collections.sort(apps, (a, b) -> a[0].compareToIgnoreCase(b[0]));
        String[] labels = new String[apps.size() + 1];
        labels[0] = getString(R.string.off);
        String current = choices.getString(OpenOnStart.KEY, "");
        int checked = 0;
        for (int i = 0; i < apps.size(); i++) {
            labels[i + 1] = apps.get(i)[0];
            if (apps.get(i)[1].equals(current)) checked = i + 1;
        }
        showDialog(R.string.open_on_start_label, labels, checked, which -> {
            if (which == 0) choices.edit().remove(OpenOnStart.KEY).apply();
            else {
                OpenOnStart.skipThisBoot(this);
                choices.edit().putString(OpenOnStart.KEY, apps.get(which - 1)[1]).apply();
            }
            refresh();
        });
    }

    private String openOnStartLabel() {
        String pkg = choices.getString(OpenOnStart.KEY, "");
        if (pkg.isEmpty()) return getString(R.string.off);
        try {
            return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private static int indexOfFile(List<File> images, String choice) {
        if (choice == null) return -1;
        for (int i = 0; i < images.size(); i++) {
            File f = images.get(i);
            if (f.getName().equals(choice) || f.getAbsolutePath().equals(choice)) return i;
        }
        return -1;
    }

    private static int indexOf(String[] arr, String target) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i].equalsIgnoreCase(target)) return i;
        }
        return 0;
    }

    private void changed() {
        setResult(RESULT_OK);
        choices.edit().putLong(Config.SETTINGS_REVISION_KEY,
                choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
    }

    private void setAdvanced(boolean enabled) {
        advancedEffects = enabled;
        choices.edit().putBoolean("advanced_effects", enabled).apply();
        changed();
        refresh();
    }

    private void toggle(String key, boolean def) {
        choices.edit().putBoolean(key, !choices.getBoolean(key, def)).apply();
        changed();
        refresh();
    }

    private String onOff(String key, boolean def) {
        return getString(choices.getBoolean(key, def) ? R.string.on : R.string.off);
    }

    private void refresh() {
        for (int i = 0; i < columnChoices.length; i++) {
            columnChoices[i].setSelected(columns == i + 4);
        }
        for (int i = 0; i < rowChoices.length; i++) {
            rowChoices[i].setSelected(rowsBelowDock == i);
        }
        for (int i = 0; i < dockChoices.length; i++) {
            dockChoices[i].setSelected(dockOpacity == DOCK_OPACITIES[i]);
        }
        for (int i = 0; i < clockChoices.length; i++) {
            clockChoices[i].setSelected(CLOCK_FORMATS[i].equals(clockFormat));
        }
        themeChoice.setText(getString(R.string.theme_state, choices.getString("selected_theme", "Default")));
        animationsChoice.setText(getString(R.string.animations_state,
                getString(animations ? R.string.on : R.string.off)));
        advancedChoice.setText(getString(R.string.advanced_effects_state,
                getString(advancedEffects ? R.string.on : R.string.off)));
        advancedChoice.setEnabled(animations);
        advancedChoice.setAlpha(animations ? 1f : 0.5f);
        String wallpaperCurrent = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        String wpDisplay = "none".equals(wallpaperCurrent) ? getString(R.string.wallpaper_none)
                : wallpaperCurrent != null ? new File(wallpaperCurrent).getName()
                : getString(R.string.wallpaper_theme_default);
        wallpaperChoice.setText(getString(R.string.wallpaper_state, wpDisplay));
        bootToLiveTvChoice.setText(getString(R.string.boot_to_live_tv_state,
                getString(bootToLiveTv ? R.string.on : R.string.off)));
        liveTvInputChoice.setText(getString(R.string.live_tv_input_state, getLiveTvInputLabel(liveTvInputId)));
        openOnStartChoice.setText(getString(R.string.open_on_start_state, openOnStartLabel()));
        dockBandChoice.setText(getString(R.string.dock_band_state, onOff(Config.DOCK_BAND_KEY, config.dockBand)));
        dockGlassChoice.setText(getString(R.string.dock_glass_state, onOff(Config.DOCK_GLASS_KEY, config.dockGlass)));
        cinematicHomeChoice.setText(getString(R.string.cinematic_home_state, onOff(Config.CINEMATIC_HOME_KEY, config.cinematicHome)));
        glowStyleChoice.setText(getString(R.string.glow_style_state, choices.getString(Config.GLOW_STYLE_KEY, config.glowStyle)));
        glassStyleChoice.setText(getString(R.string.glass_style_state, choices.getString(Config.GLASS_STYLE_KEY, config.glassStyle)));
        handleViewInputsChoice.setText(getString(R.string.handle_view_inputs_state, onOff(Config.HANDLE_VIEW_INPUTS_KEY, config.handleViewInputs)));
        inputsConnectedOnlyChoice.setText(getString(R.string.inputs_connected_only_state, onOff(Config.INPUTS_CONNECTED_ONLY_KEY, config.inputsConnectedOnly)));
        followThemeChoice.setSelected(!hasOnTvChoices());
    }

    private boolean hasOnTvChoices() {
        for (String k : RESETTABLE_KEYS) if (choices.contains(k)) return true;
        return false;
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }
}
