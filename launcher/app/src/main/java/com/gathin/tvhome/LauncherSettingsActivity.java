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
public final class LauncherSettingsActivity extends Activity implements View.OnClickListener, DialogInterface.OnClickListener {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    static final String EXTRA_REORDER = "com.gathin.tvhome.extra.REORDER_FROM_SETTINGS";
    private static final int REQ_PICK_WALLPAPER = 1001;
    private SharedPreferences choices;
    private final TextView[] columnChoices = new TextView[5];
    private final TextView[] rowChoices = new TextView[4];
    private final TextView[] dockChoices = new TextView[5];
    private final TextView[] clockChoices = new TextView[3];

    private Config config;
    private int columns;
    private int rowsBelowDock;
    private int dockOpacity;
    private String clockFormat;
    private boolean animations;
    private boolean advancedEffects;
    private String liveTvInputId;
    private int dialogMode;
    private String[] dialogValues;
    private List<File> wallpaperImages;
    private int activeCat = -1;
    private String activeIntKey;
    private int[] activeIntPresets;

    private static final String[] CAT_TITLES = {
            "Dock & Grid", "Top Bar & Pills", "App Library & Tiles", "Effects & Clock", "Remote & Startup"
    };
    private static final int[] CAT_IDS = {
            R.id.catDockGrid, R.id.catTopBar, R.id.catLibrary, R.id.catEffects, R.id.catRemote
    };
    private static final String[][] CAT_KEYS = {
            {"dock_row", "single_row", "dock_band_all", "dock_even_padding", "fill_dock", "dock_title", "always_show_names", "uniform_tiles"},
            {"top_menu", "launcher_settings_button", "reorder_button", "icon_only_buttons", "icon_only_inputs", "icon_only_vpn",
                    "show_network_pill", "show_inputs_pill", "wifi_status_color", "wifi_status_warnings",
                    "show_stats", "show_greeting", "header_white", "date_below_clock", "shamsi_date", "lunar_date"},
            {"app_library", "library_button", "show_library_pill", "app_library_selection", "library_ok_opens", "tile_menu", "module_cards"},
            {"ambient_glow", "app_glow", "glow_snap", "fade_rows", "reduced_motion", "focus_overshoot",
                    "cinematic_dots", "cinematic_white_focus", "cinematic_scrim", "cinematic_art",
                    "wallpaper_true_color", "wallpaper_captions", "sky_intensity",
                    "home_idle_clock_minutes", "back_opens_clock", "clock_wallpaper", "clock_wallpaper_dim", "clock_glow"},
            {"open_on_start_on_wake", "open_on_start_network_wait", "inputs_cec_state_only", "home_ignore_channel_keys",
                    "key_filter", "gamepad_passthrough", "consume_volume_keys", "volume_pauses_filter",
                    "home_long_press_home", "power_on_home", "power_on_home_always", "settings_key_panel", "settings_key_clear_task"}
    };

    private static int[] presetsFor(String key) {
        switch (key) {
            case "cinematic_scrim":
            case "cinematic_art":
            case "sky_intensity": return new int[]{0, 25, 50, 75, 100};
            case "home_idle_clock_minutes": return new int[]{0, 5, 10, 15, 30};
            case "clock_wallpaper_dim": return new int[]{0, 25, 50, 75, 90};
            case "open_on_start_network_wait": return new int[]{0, 15, 30, 60, 180};
            default: return null;
        }
    }



    private static final String[] THEMES = {"Default", "Minimal", "Glass", "Cinematic", "Retro", "Six Columns"};
    private static final String[] THEME_JSONS = {
            "{}",
            "{\"background_color\":\"#0E0F12\",\"columns\":5,\"dock_glass\":true,\"dock_opacity\":50,\"wallpaper\":false}",
            "{\"background_color\":\"#090C14\",\"columns\":5,\"dock_glass\":true,\"dock_opacity\":70,\"app_glow\":true}",
            "{\"background_color\":\"#090C14\",\"columns\":6,\"dock_glass\":true,\"dock_opacity\":65}",
            "{\"background_color\":\"#000000\",\"columns\":5}",
            "{\"columns\":6,\"dock_row\":true,\"dock_opacity\":70,\"dock_glass\":true}"
    };

    private void loadConfig() {
        config = Config.load(this);
        columns = config.columns;
        rowsBelowDock = config.rowsBelowDock;
        dockOpacity = config.dockOpacity;
        clockFormat = config.clockFormat;
        animations = config.animations;
        advancedEffects = config.animations && config.advancedEffects;
        liveTvInputId = choices.getString(Config.LIVE_TV_INPUT_ID_KEY, config.liveTvInputId);
    }

    private void initRow(int[] ids, TextView[] views) {
        for (int i = 0; i < ids.length; i++) {
            views[i] = findViewById(ids[i]);
            views[i].setOnClickListener(this);
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_launcher_settings);
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        loadConfig();
        View reorderChoice = findViewById(R.id.reorderChoice);
        reorderChoice.setVisibility(config.launcherSettingsButton ? View.VISIBLE : View.GONE);

        initRow(new int[]{R.id.columns4, R.id.columns5, R.id.columns6, R.id.columns7, R.id.columns8}, columnChoices);
        initRow(new int[]{R.id.rows0, R.id.rows1, R.id.rows2, R.id.rows3}, rowChoices);
        initRow(new int[]{R.id.dock100, R.id.dock70, R.id.dock50, R.id.dock30, R.id.dock0}, dockChoices);
        initRow(new int[]{R.id.clockSystem, R.id.clock12, R.id.clock24}, clockChoices);

        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            findViewById(android.R.id.content).setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (getResources().getBoolean(R.bool.rtl_app_grid)) {
            for (TextView[] r : new TextView[][]{columnChoices, rowChoices, dockChoices, clockChoices}) reverseRow(r);
        }

        int[] allClicks = {
                R.id.reorderChoice, R.id.themeChoice, R.id.wallpaperChoice,
                R.id.animationsChoice, R.id.advancedChoice, R.id.bootToLiveTvChoice,
                R.id.liveTvInputChoice, R.id.openOnStartChoice, R.id.dockBandChoice,
                R.id.dockGlassChoice, R.id.cinematicHomeChoice, R.id.glowStyleChoice,
                R.id.glassStyleChoice, R.id.handleViewInputsChoice, R.id.inputsConnectedOnlyChoice,
                R.id.catDockGrid, R.id.catTopBar, R.id.catLibrary, R.id.catEffects, R.id.catRemote,
                R.id.followThemeChoice, R.id.cleanRestartChoice, R.id.defaultHomeChoice, R.id.tvSettingsChoice
        };
        for (int cid : allClicks) findViewById(cid).setOnClickListener(this);
        refresh();
        if (config.launcherSettingsButton) reorderChoice.requestFocus();
        else columnChoices[Math.max(0, Math.min(columns - 4, columnChoices.length - 1))].requestFocus();
    }

    private void reverseRow(TextView[] views) {
        LinearLayout row = (LinearLayout) views[0].getParent();
        row.removeAllViews();
        for (int i = views.length - 1; i >= 0; i--) row.addView(views[i]);
    }

    private void showDialog(int titleRes, String[] items, int checked, int mode, String[] values) {
        dialogMode = mode;
        dialogValues = values;
        new AlertDialog.Builder(this)
                .setTitle(titleRes)
                .setSingleChoiceItems(items, checked, this)
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    public void onClick(DialogInterface dialog, int which) {
        dialog.dismiss();
        if (dialogMode == 1) {
            String name = THEMES[which];
            choices.edit().putString("selected_theme", name).apply();
            File dir = Config.dir(this);
            if (dir != null) {
                File conf = new File(dir, Config.FILE_NAME);
                if (which == 0) conf.delete();
                else {
                    try (FileOutputStream out = new FileOutputStream(conf)) {
                        out.write(THEME_JSONS[which].getBytes(StandardCharsets.UTF_8));
                    } catch (IOException ignored) {}
                }
            }
            toast(R.string.theme_applied);
        } else if (dialogMode == 2) {
            liveTvInputId = dialogValues[which];
            if (liveTvInputId.isEmpty()) choices.edit().remove(Config.LIVE_TV_INPUT_ID_KEY).apply();
            else choices.edit().putString(Config.LIVE_TV_INPUT_ID_KEY, liveTvInputId).putBoolean(Config.BOOT_TO_LIVE_TV_KEY, true).apply();
            clearBootSkip();
        } else if (dialogMode == 3) {
            if (which == 0) choices.edit().remove(OpenOnStart.KEY).apply();
            else {
                OpenOnStart.skipThisBoot(this);
                choices.edit().putString(OpenOnStart.KEY, dialogValues[which]).apply();
            }
            refresh();
            return;
        } else if (dialogMode == 4 || dialogMode == 5) {
            choices.edit().putString(dialogMode == 4 ? Config.GLOW_STYLE_KEY : Config.GLASS_STYLE_KEY, dialogValues[which]).apply();
        } else if (dialogMode == 6) {
            if (which == DialogInterface.BUTTON_NEUTRAL) {
                choices.edit().remove(Config.WALLPAPER_CHOICE_KEY).apply();
            } else if (which == 0) {
                try {
                    startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), REQ_PICK_WALLPAPER);
                } catch (Exception e) {
                    Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
                }
                return;
            } else if (which == wallpaperImages.size() + 2) {
                clearCustomWallpapers();
                return;
            } else if (which == wallpaperImages.size() + 1) {
                choices.edit().putString(Config.WALLPAPER_CHOICE_KEY, "none").apply();
            } else {
                choices.edit().putString(Config.WALLPAPER_CHOICE_KEY, wallpaperImages.get(which - 1).getAbsolutePath()).apply();
                toast(R.string.wallpaper_applied);
            }
        } else if (dialogMode == 7) {
            setAdvanced(true);
            return;
        } else if (dialogMode == 8) {
            String key = CAT_KEYS[activeCat][which];
            int[] presets = presetsFor(key);
            if (presets == null) {
                choices.edit().putBoolean(key, !config.boolOf(key)).apply();
                loadConfig();
                applyRefresh();
                showCategoryDialog(activeCat);
            } else {
                activeIntKey = key;
                activeIntPresets = presets;
                String[] labels = new String[presets.length];
                int cur = config.intOf(key);
                int checked = 0;
                for (int i = 0; i < presets.length; i++) {
                    labels[i] = String.valueOf(presets[i]);
                    if (presets[i] == cur) checked = i;
                }
                dialogMode = 9;
                new AlertDialog.Builder(this).setTitle(key).setSingleChoiceItems(labels, checked, this)
                        .setNegativeButton(android.R.string.cancel, null).show();
            }
            return;
        } else if (dialogMode == 9) {
            choices.edit().putInt(activeIntKey, activeIntPresets[which]).apply();
            loadConfig();
            applyRefresh();
            showCategoryDialog(activeCat);
            return;
        } else if (dialogMode == 10) {
            choices.edit().clear().commit();
            getSharedPreferences(OpenOnStart.BOOT_PREFS, MODE_PRIVATE).edit().clear().commit();
            File dir = Config.dir(this);
            if (dir != null) {
                File[] wp = new File(dir, "wallpapers").listFiles();
                if (wp != null) for (File f : wp) f.delete();
                new File(dir, "wallpapers").delete();
                new File(dir, Config.FILE_NAME).delete();
                new File(dir, "theme_revision").delete();
                new File(dir, Config.WALLPAPER_NAME).delete();
                new File(dir, "custom_wallpaper.jpg").delete();
            }
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finishAffinity();
            return;
        }
        applyRefresh();
    }

    private void showCategoryDialog(int cat) {
        activeCat = cat;
        String[] keys = CAT_KEYS[cat];
        String[] items = new String[keys.length];
        for (int i = 0; i < keys.length; i++) {
            String k = keys[i];
            String val = presetsFor(k) == null
                    ? getString(config.boolOf(k) ? R.string.on : R.string.off)
                    : String.valueOf(config.intOf(k));
            items[i] = k + ": " + val;
        }
        dialogMode = 8;
        new AlertDialog.Builder(this).setTitle(CAT_TITLES[cat]).setItems(items, this)
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void clearBootSkip() {
        getSharedPreferences(OpenOnStart.BOOT_PREFS, MODE_PRIVATE).edit().remove(OpenOnStart.BOOT_KEY).apply();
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
        String[] values = new String[inputList.size()];
        int checked = 0;
        for (int i = 0; i < inputList.size(); i++) {
            labels[i] = inputList.get(i)[0];
            values[i] = inputList.get(i)[1];
            if (values[i].equals(liveTvInputId)) checked = i;
        }
        showDialog(R.string.live_tv_input_label, labels, checked, 2, values);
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

    @Override
    public void onClick(View v) {
        int id = v.getId();
        if (id == R.id.reorderChoice) {
            setResult(RESULT_OK, new Intent().putExtra(EXTRA_REORDER, true));
            finish();
            return;
        }
        int col = id == R.id.columns4 ? 4 : id == R.id.columns5 ? 5 : id == R.id.columns6 ? 6 : id == R.id.columns7 ? 7 : id == R.id.columns8 ? 8 : -1;
        if (col > 0) { columns = col; choices.edit().putInt("columns", col).apply(); }
        int row = id == R.id.rows0 ? 0 : id == R.id.rows1 ? 1 : id == R.id.rows2 ? 2 : id == R.id.rows3 ? 3 : -1;
        if (row >= 0) { rowsBelowDock = row; choices.edit().putInt(Config.ROWS_BELOW_DOCK_KEY, row).apply(); }
        int dock = id == R.id.dock100 ? 100 : id == R.id.dock70 ? 70 : id == R.id.dock50 ? 50 : id == R.id.dock30 ? 30 : id == R.id.dock0 ? 0 : -1;
        if (dock >= 0) { dockOpacity = dock; choices.edit().putInt(Config.DOCK_OPACITY_KEY, dock).apply(); }
        if (id == R.id.clockSystem || id == R.id.clock12 || id == R.id.clock24) {
            clockFormat = id == R.id.clock12 ? "12" : id == R.id.clock24 ? "24" : "system";
            choices.edit().putString(Config.CLOCK_FORMAT_KEY, clockFormat).apply();
        }
        if (col > 0 || row >= 0 || dock >= 0 || id == R.id.clockSystem || id == R.id.clock12 || id == R.id.clock24) {
            applyRefresh();
            return;
        }
        if (id == R.id.themeChoice) {
            showDialog(R.string.theme_label, THEMES, indexOf(THEMES, choices.getString("selected_theme", "Default")), 1, THEMES);
        } else if (id == R.id.wallpaperChoice) {
            showWallpaperPicker();
        } else if (id == R.id.animationsChoice) {
            animations = !animations;
            if (!animations) advancedEffects = false;
            choices.edit().putBoolean("animations", animations).putBoolean("advanced_effects", advancedEffects).apply();
            applyRefresh();
        } else if (id == R.id.advancedChoice) {
            if (advancedEffects) setAdvanced(false);
            else {
                dialogMode = 7;
                new AlertDialog.Builder(this)
                        .setTitle(R.string.advanced_effects)
                        .setMessage(R.string.advanced_effects_warning)
                        .setPositiveButton(R.string.enable, this)
                        .setNegativeButton(android.R.string.cancel, null).show();
            }
        } else if (id == R.id.bootToLiveTvChoice) {
            clearBootSkip();
            toggle(Config.BOOT_TO_LIVE_TV_KEY, config.bootToLiveTv);
        } else if (id == R.id.liveTvInputChoice) {
            showLiveTvInputPicker();
        } else if (id == R.id.openOnStartChoice) {
            showOpenOnStartPicker();
        } else if (id == R.id.dockBandChoice) {
            toggle(Config.DOCK_BAND_KEY, config.dockBand);
        } else if (id == R.id.dockGlassChoice) {
            toggle(Config.DOCK_GLASS_KEY, config.dockGlass);
        } else if (id == R.id.cinematicHomeChoice) {
            toggle(Config.CINEMATIC_HOME_KEY, config.cinematicHome);
        } else if (id == R.id.glowStyleChoice) {
            showStyleDialog(Config.GLOW_STYLE_KEY, new String[]{Config.GLOW_RADIAL, Config.GLOW_HORIZON}, config.glowStyle, 4);
        } else if (id == R.id.glassStyleChoice) {
            showStyleDialog(Config.GLASS_STYLE_KEY, new String[]{Config.GLASS_DEFAULT, Config.GLASS_RIM, Config.GLASS_HALO}, config.glassStyle, 5);
        } else if (id == R.id.handleViewInputsChoice) {
            toggle(Config.HANDLE_VIEW_INPUTS_KEY, config.handleViewInputs);
        } else if (id == R.id.inputsConnectedOnlyChoice) {
            toggle(Config.INPUTS_CONNECTED_ONLY_KEY, config.inputsConnectedOnly);
        } else if (id == R.id.followThemeChoice) {
            if (!hasOnTvChoices()) return;
            choices.edit().clear().commit();
            loadConfig();
            applyRefresh();
        } else if (id == R.id.cleanRestartChoice) {
            dialogMode = 10;
            new AlertDialog.Builder(this)
                    .setTitle("Clean config & restart")
                    .setMessage("Clear all launcher settings, theme config, and custom wallpapers, then restart?")
                    .setPositiveButton(android.R.string.ok, this)
                    .setNegativeButton(android.R.string.cancel, null).show();
        } else if (id == R.id.defaultHomeChoice) {
            open(new Intent(this, HomeSettingsActivity.class));
        } else if (id == R.id.tvSettingsChoice) {
            open(SystemSettings.intent(this, Settings.ACTION_SETTINGS));
        } else {
            for (int i = 0; i < CAT_IDS.length; i++) {
                if (id == CAT_IDS[i]) { showCategoryDialog(i); return; }
            }
        }
    }

    private void showStyleDialog(String key, String[] styles, String def, int mode) {
        dialogMode = mode;
        dialogValues = styles;
        new AlertDialog.Builder(this)
                .setTitle(key)
                .setSingleChoiceItems(styles, indexOf(styles, choices.getString(key, def)), this)
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showWallpaperPicker() {
        List<File> images = new ArrayList<>();
        File dir = Config.dir(this);
        File[] searchDirs = {dir != null ? new File(dir, "wallpapers") : null, new File("/sdcard/Download"), new File("/sdcard/Pictures")};
        for (File d : searchDirs) if (d != null) images.addAll(WallpaperRotation.images(d));
        if (dir != null) {
            File single = new File(dir, Config.WALLPAPER_NAME);
            if (single.isFile()) images.add(single);
        }

        String[] labels = new String[images.size() + 3];
        labels[0] = getString(R.string.wallpaper_pick_file);
        for (int i = 0; i < images.size(); i++) labels[i + 1] = images.get(i).getName();
        labels[images.size() + 1] = getString(R.string.wallpaper_none);
        labels[images.size() + 2] = getString(R.string.wallpaper_clear_all);

        String current = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        int checked = "none".equals(current) ? labels.length - 2 : indexOfFile(images, current) + 1;
        if (checked < 1) checked = -1;

        wallpaperImages = images;
        dialogMode = 6;
        new AlertDialog.Builder(this)
                .setTitle(R.string.wallpaper_label)
                .setSingleChoiceItems(labels, checked, this)
                .setNeutralButton(R.string.wallpaper_theme_default, this)
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private static List<File> getCustomWallpapers(File wallDir) {
        List<File> list = new ArrayList<>();
        File[] files = wallDir == null ? null : wallDir.listFiles();
        if (files != null) for (File f : files) if (f.isFile() && f.getName().startsWith("wallpaper_")) list.add(f);
        return list;
    }

    private void clearCustomWallpapers() {
        File dir = Config.dir(this);
        if (dir != null) {
            File[] files = new File(dir, "wallpapers").listFiles();
            if (files != null) for (File f : files) f.delete();
            new File(dir, "custom_wallpaper.jpg").delete();
        }
        choices.edit().remove(Config.WALLPAPER_CHOICE_KEY).remove("wallpaper_counter").apply();
        applyRefresh();
        toast(R.string.wallpaper_clear_all);
    }

    private static void trimWallpapers(File wallDir) {
        List<File> list = getCustomWallpapers(wallDir);
        while (list.size() > 5) {
            File oldest = list.get(0);
            for (File f : list) if (f.lastModified() < oldest.lastModified()) oldest = f;
            oldest.delete();
            list.remove(oldest);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_WALLPAPER && resultCode == RESULT_OK && data != null && data.getData() != null) {
            File dir = Config.dir(this);
            if (dir == null) return;
            File wallDir = new File(dir, "wallpapers");
            wallDir.mkdirs();
            int count = choices.getInt("wallpaper_counter", 0) + 1;
            File dest = new File(wallDir, "wallpaper_" + count + ".jpg");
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
            trimWallpapers(wallDir);
            new File(dir, "custom_wallpaper.jpg").delete();
            choices.edit().putInt("wallpaper_counter", count)
                    .putString(Config.WALLPAPER_CHOICE_KEY, dest.getAbsolutePath()).apply();
            applyRefresh();
            toast(R.string.wallpaper_applied);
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
        String[] labels = new String[apps.size() + 1];
        String[] pkgs = new String[apps.size() + 1];
        labels[0] = getString(R.string.off);
        String current = choices.getString(OpenOnStart.KEY, "");
        int checked = 0;
        for (int i = 0; i < apps.size(); i++) {
            labels[i + 1] = apps.get(i)[0];
            pkgs[i + 1] = apps.get(i)[1];
            if (pkgs[i + 1].equals(current)) checked = i + 1;
        }
        showDialog(R.string.open_on_start_label, labels, checked, 3, pkgs);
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

    private void applyRefresh() {
        setResult(RESULT_OK);
        choices.edit().putLong(Config.SETTINGS_REVISION_KEY,
                choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
        refresh();
    }

    private void toast(int res) {
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show();
    }

    private void setAdvanced(boolean enabled) {
        advancedEffects = enabled;
        choices.edit().putBoolean("advanced_effects", enabled).apply();
        applyRefresh();
    }

    private void toggle(String key, boolean def) {
        choices.edit().putBoolean(key, !choices.getBoolean(key, def)).apply();
        applyRefresh();
    }

    private void setText(int id, String text) {
        ((TextView) findViewById(id)).setText(text);
    }

    private void setOnOffState(int id, String key, boolean def) {
        setText(id, key + ": " + getString(choices.getBoolean(key, def) ? R.string.on : R.string.off));
    }

    private static void selectIndex(TextView[] views, int sel) {
        for (int i = 0; i < views.length; i++) views[i].setSelected(i == sel);
    }

    private void refresh() {
        selectIndex(columnChoices, columns - 4);
        selectIndex(rowChoices, rowsBelowDock);
        selectIndex(dockChoices, dockOpacity == 100 ? 0 : dockOpacity == 70 ? 1 : dockOpacity == 50 ? 2 : dockOpacity == 30 ? 3 : 4);
        selectIndex(clockChoices, "12".equals(clockFormat) ? 1 : "24".equals(clockFormat) ? 2 : 0);
        setText(R.id.themeChoice, getString(R.string.theme_state, choices.getString("selected_theme", "Default")));
        setText(R.id.animationsChoice, getString(R.string.animations_state,
                getString(animations ? R.string.on : R.string.off)));
        setText(R.id.advancedChoice, getString(R.string.advanced_effects_state,
                getString(advancedEffects ? R.string.on : R.string.off)));
        View adv = findViewById(R.id.advancedChoice);
        adv.setEnabled(animations);
        adv.setAlpha(animations ? 1f : 0.5f);
        String wallpaperCurrent = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        String wpDisplay = "none".equals(wallpaperCurrent) ? getString(R.string.wallpaper_none)
                : wallpaperCurrent != null ? new File(wallpaperCurrent).getName()
                : getString(R.string.wallpaper_theme_default);
        setText(R.id.wallpaperChoice, getString(R.string.wallpaper_state, wpDisplay));
        setText(R.id.bootToLiveTvChoice, getString(R.string.boot_to_live_tv_state,
                getString(choices.getBoolean(Config.BOOT_TO_LIVE_TV_KEY, config.bootToLiveTv) ? R.string.on : R.string.off)));
        setText(R.id.liveTvInputChoice, getString(R.string.live_tv_input_state, getLiveTvInputLabel(liveTvInputId)));
        setText(R.id.openOnStartChoice, getString(R.string.open_on_start_state, openOnStartLabel()));
        setOnOffState(R.id.dockBandChoice, Config.DOCK_BAND_KEY, config.dockBand);
        setOnOffState(R.id.dockGlassChoice, Config.DOCK_GLASS_KEY, config.dockGlass);
        setOnOffState(R.id.cinematicHomeChoice, Config.CINEMATIC_HOME_KEY, config.cinematicHome);
        setText(R.id.glowStyleChoice, Config.GLOW_STYLE_KEY + ": " + choices.getString(Config.GLOW_STYLE_KEY, config.glowStyle));
        setText(R.id.glassStyleChoice, Config.GLASS_STYLE_KEY + ": " + choices.getString(Config.GLASS_STYLE_KEY, config.glassStyle));
        setOnOffState(R.id.handleViewInputsChoice, Config.HANDLE_VIEW_INPUTS_KEY, config.handleViewInputs);
        setOnOffState(R.id.inputsConnectedOnlyChoice, Config.INPUTS_CONNECTED_ONLY_KEY, config.inputsConnectedOnly);
        findViewById(R.id.followThemeChoice).setSelected(!hasOnTvChoices());
    }

    private boolean hasOnTvChoices() {
        int sz = choices.getAll().size();
        return sz > 1 || (sz == 1 && !choices.contains(Config.SETTINGS_REVISION_KEY));
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }
}
