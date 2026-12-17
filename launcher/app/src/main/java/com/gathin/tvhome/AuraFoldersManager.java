package com.gathin.tvhome;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Custom App Folders & Named Categories Manager inspired by CleanMyTV Home's Folders & Named Rows.
 * Allows grouping TV apps into fast 10-foot category pills above the dock/grid, editable from
 * the remote (Hold OK -> Add to Folder) and from TV Aura / Web :8765 (/api/folders).
 */
public final class AuraFoldersManager {

    public static final String KEY_FOLDERS_JSON = "m3_aura_folders_json";

    private AuraFoldersManager() {
    }

    public static final class AppFolder {
        public final String id;
        public final String name;
        public final String emoji;
        public final List<String> packages;

        public AppFolder(String id, String name, String emoji, List<String> packages) {
            this.id = id;
            this.name = name;
            this.emoji = (emoji == null || emoji.isEmpty()) ? "📁" : emoji;
            this.packages = packages != null ? new ArrayList<>(packages) : new ArrayList<>();
        }
    }

    // =============================================================================================
    // 1. PURE-JVM SERIALIZATION & CLASSIFICATION (JUnit-testable)
    // =============================================================================================

    public static List<AppFolder> parseFoldersJson(String json) {
        List<AppFolder> list = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return list;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id", "").trim();
                String name = o.optString("name", "").trim();
                if (id.isEmpty() || name.isEmpty()) continue;
                String emoji = o.optString("emoji", "📁").trim();
                List<String> pkgs = new ArrayList<>();
                JSONArray pArr = o.optJSONArray("packages");
                if (pArr != null) {
                    for (int j = 0; j < pArr.length(); j++) {
                        String p = pArr.optString(j, "").trim();
                        if (!p.isEmpty() && !pkgs.contains(p)) pkgs.add(p);
                    }
                }
                list.add(new AppFolder(id, name, emoji, pkgs));
            }
        } catch (Throwable ignored) {
        }
        return list;
    }

    public static String serializeFoldersJson(List<AppFolder> folders) {
        JSONArray arr = new JSONArray();
        if (folders != null) {
            for (AppFolder f : folders) {
                try {
                    JSONObject o = new JSONObject();
                    o.put("id", f.id);
                    o.put("name", f.name);
                    o.put("emoji", f.emoji);
                    JSONArray pArr = new JSONArray();
                    for (String p : f.packages) pArr.put(p);
                    o.put("packages", pArr);
                    arr.put(o);
                } catch (Throwable ignored) {
                }
            }
        }
        return arr.toString();
    }

    public static String classifySmartCategory(String pkg) {
        if (pkg == null) return "utilities";
        String p = pkg.toLowerCase(Locale.US);
        if (p.contains("xplore") || p.contains("totalcmd") || p.contains("sendfiles")) {
            return "utilities";
        }
        if (p.contains("netflix") || p.contains("youtube") || p.contains("smarttube")
                || p.contains("videomanager") || p.contains("teamsmart")
                || p.contains("disney") || p.contains("amazon.avod") || p.contains("primevideo")
                || p.contains("hbo") || p.contains("wbd.stream") || p.contains("plex")
                || p.contains("kodi") || p.contains("jellyfin") || p.contains("stremio")
                || p.contains("filmin") || p.contains("crunchyroll") || p.contains("twitch")
                || p.contains("spotify")) {
            return "streaming";
        }
        if (p.contains("movistar") || p.contains("yomvi") || p.contains("rtve")
                || p.contains("atresplayer") || p.contains("mitele") || p.contains("dazn")
                || p.contains("tivimate") || p.contains("tvplayer") || p.contains("iptv") || p.contains("livetv")
                || p.contains("pluto") || p.contains("rakuten")) {
            return "livetv";
        }
        if (p.contains("game") || p.contains("geforcenow") || p.contains("steamlink")
                || p.contains("moonlight") || p.contains("retroarch") || p.contains("ppsspp")) {
            return "games";
        }
        return "utilities";
    }

    // =============================================================================================
    // 2. CRUD STORAGE OPERATIONS
    // =============================================================================================

    public static List<AppFolder> loadFolders(Context ctx) {
        if (ctx == null) return Collections.emptyList();
        String raw = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_FOLDERS_JSON, "");
        return parseFoldersJson(raw);
    }

    public static void saveFolders(Context ctx, List<AppFolder> folders) {
        if (ctx == null) return;
        SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        sp.edit()
                .putString(KEY_FOLDERS_JSON, serializeFoldersJson(folders))
                .putLong(Config.SETTINGS_REVISION_KEY, sp.getLong(Config.SETTINGS_REVISION_KEY, 0L) + 1L)
                .apply();
    }

    public static AppFolder createOrUpdateFolder(Context ctx, String id, String name, String emoji) {
        if (ctx == null || name == null || name.trim().isEmpty()) return null;
        String cleanName = name.trim();
        String folderId = (id == null || id.trim().isEmpty())
                ? "fld_" + (System.currentTimeMillis() % 1_000_000L)
                : id.trim();
        List<AppFolder> all = new ArrayList<>(loadFolders(ctx));
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(folderId)) {
                AppFolder updated = new AppFolder(folderId, cleanName, emoji, all.get(i).packages);
                all.set(i, updated);
                saveFolders(ctx, all);
                return updated;
            }
        }
        AppFolder created = new AppFolder(folderId, cleanName, emoji, new ArrayList<>());
        all.add(created);
        saveFolders(ctx, all);
        return created;
    }

    public static boolean deleteFolder(Context ctx, String folderId) {
        if (ctx == null || folderId == null) return false;
        List<AppFolder> all = new ArrayList<>(loadFolders(ctx));
        boolean removed = all.removeIf(f -> folderId.equals(f.id));
        if (removed) saveFolders(ctx, all);
        return removed;
    }

    public static void togglePackageInFolder(Context ctx, String folderId, String pkg) {
        if (ctx == null || folderId == null || pkg == null || pkg.isEmpty()) return;
        List<AppFolder> all = new ArrayList<>(loadFolders(ctx));
        for (AppFolder f : all) {
            if (folderId.equals(f.id)) {
                if (f.packages.contains(pkg)) f.packages.remove(pkg);
                else f.packages.add(pkg);
                saveFolders(ctx, all);
                return;
            }
        }
    }

    public static int generateSmartFolders(Context ctx) {
        if (ctx == null) return 0;
        PackageManager pm = ctx.getPackageManager();
        Intent probe = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(probe, 0);

        List<String> streaming = new ArrayList<>();
        List<String> live = new ArrayList<>();
        List<String> games = new ArrayList<>();
        List<String> utils = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        for (ResolveInfo ri : apps) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(ctx.getPackageName()) || !seen.add(pkg)) continue;
            switch (classifySmartCategory(pkg)) {
                case "streaming":
                    streaming.add(pkg);
                    break;
                case "livetv":
                    live.add(pkg);
                    break;
                case "games":
                    games.add(pkg);
                    break;
                default:
                    utils.add(pkg);
                    break;
            }
        }

        List<AppFolder> generated = new ArrayList<>();
        if (!streaming.isEmpty()) generated.add(new AppFolder("smart_streaming", "Streaming", "🎬", streaming));
        if (!live.isEmpty()) generated.add(new AppFolder("smart_livetv", "TDT y Directo", "📺", live));
        if (!games.isEmpty()) generated.add(new AppFolder("smart_games", "Juegos", "🎮", games));
        if (!utils.isEmpty()) generated.add(new AppFolder("smart_utils", "Utilidades", "🛠️", utils));

        saveFolders(ctx, generated);
        return generated.size();
    }

    public static JSONObject toApiJson(Context ctx) {
        JSONObject out = new JSONObject();
        try {
            out.put("ok", true);
            out.put("folders", new JSONArray(serializeFoldersJson(loadFolders(ctx))));
        } catch (Throwable ignored) {
        }
        return out;
    }

    // =============================================================================================
    // 3. 10-FOOT FOLDER BAR & DIALOGS ON TV
    // =============================================================================================

    public static void bindFolderBar(final MainActivity activity, final LinearLayout container) {
        if (activity == null || container == null) return;
        container.removeAllViews();
        List<AppFolder> folders = loadFolders(activity);
        if (folders.isEmpty()) {
            container.setVisibility(View.GONE);
            return;
        }
        container.setVisibility(View.VISIBLE);
        float d = activity.getResources().getDisplayMetrics().density;

        HorizontalScrollView hsv = new HorizontalScrollView(activity);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipChildren(false);
        hsv.setClipToPadding(false);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Math.round(14 * d), Math.round(2 * d), Math.round(14 * d), Math.round(4 * d));

        for (final AppFolder folder : folders) {
            String title = folder.emoji + " " + folder.name + " (" + folder.packages.size() + ")";
            TextView chip = SmartTvFeatures.createActionPill(activity, title,
                    v -> showFolderDialog(activity, folder));
            chip.setOnLongClickListener(v -> {
                showFoldersManagerDialog(activity);
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(34 * d));
            lp.rightMargin = Math.round(8 * d);
            row.addView(chip, lp);
        }

        TextView btnManage = SmartTvFeatures.createActionPill(activity, "📁 Editar Carpetas",
                v -> showFoldersManagerDialog(activity));
        row.addView(btnManage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(34 * d)));

        hsv.addView(row);
        container.addView(hsv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public static void showFolderDialog(final MainActivity activity, final AppFolder folder) {
        if (activity == null || activity.isFinishing() || folder == null) return;
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (screenW * 0.72f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.76f);
        }

        float d = activity.getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.glass_panel);
        int pad = Math.round(22 * d);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(activity);
        title.setText(folder.emoji + "  " + folder.name.toUpperCase(Locale.getDefault()));
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        if (folder.packages.isEmpty()) {
            TextView empty = new TextView(activity);
            empty.setText("\nEsta carpeta está vacía. Mantén pulsado OK sobre cualquier app en Inicio y elige '📁 Añadir a Carpeta'.\n");
            empty.setTextColor(0xCCFFFFFF);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            root.addView(empty);
        } else {
            LinearLayout grid = new LinearLayout(activity);
            grid.setOrientation(LinearLayout.VERTICAL);
            grid.setPadding(0, Math.round(12 * d), 0, Math.round(10 * d));

            LinearLayout currentRow = null;
            int col = 0;
            View firstBtn = null;
            for (final String pkg : folder.packages) {
                if (col % 3 == 0) {
                    currentRow = new LinearLayout(activity);
                    currentRow.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rLp.bottomMargin = Math.round(8 * d);
                    grid.addView(currentRow, rLp);
                }
                final String label = MaterialThemeHelper.getAppLabel(activity, pkg);
                boolean locked = AuraLockManager.isPackageLocked(activity, pkg);
                TextView btn = SmartTvFeatures.createActionPill(activity,
                        (locked ? "🔒 " : "▶ ") + label, v -> {
                            dialog.dismiss();
                            AuraLockManager.checkAndRunProtected(activity, pkg, label, () -> {
                                try {
                                    Intent launch = activity.getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
                                    if (launch == null) launch = activity.getPackageManager().getLaunchIntentForPackage(pkg);
                                    if (launch != null) {
                                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                        LastOpened.record(activity, pkg);
                                        activity.startActivity(launch);
                                    }
                                } catch (Throwable ignored) {
                                }
                            });
                        });
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, Math.round(44 * d), 1f);
                if (col % 3 != 2) bLp.rightMargin = Math.round(8 * d);
                currentRow.addView(btn, bLp);
                if (firstBtn == null) firstBtn = btn;
                col++;
            }
            root.addView(grid);
        }

        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.END);

        TextView btnDelete = SmartTvFeatures.createActionPill(activity, "🗑️ Eliminar Carpeta", v -> {
            deleteFolder(activity, folder.id);
            dialog.dismiss();
            activity.refreshCompanionUi();
            Toast.makeText(activity, "🗑️ Carpeta eliminada", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(38 * d));
        dLp.rightMargin = Math.round(8 * d);
        footer.addView(btnDelete, dLp);

        TextView btnClose = SmartTvFeatures.createActionPill(activity, "Cerrar", v -> dialog.dismiss());
        footer.addView(btnClose, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(38 * d)));
        root.addView(footer);

        ScrollView sv = new ScrollView(activity);
        sv.addView(root);
        dialog.setContentView(sv);
        dialog.show();
    }

    public static void showAddAppToFolderDialog(final MainActivity activity, final String pkg, final String appLabel) {
        if (activity == null || pkg == null) return;
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (screenW * 0.60f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.75f);
        }

        float d = activity.getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.glass_panel);
        int pad = Math.round(20 * d);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(activity);
        title.setText("📁 AÑADIR '" + appLabel + "' A UNA CARPETA");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, Math.round(12 * d));
        root.addView(title);

        List<AppFolder> folders = loadFolders(activity);
        if (folders.isEmpty()) {
            generateSmartFolders(activity);
            folders = loadFolders(activity);
        }

        for (final AppFolder f : folders) {
            boolean inFolder = f.packages.contains(pkg);
            TextView btn = SmartTvFeatures.createActionPill(activity,
                    (inFolder ? "✅ " : "➕ ") + f.emoji + " " + f.name, v -> {
                        togglePackageInFolder(activity, f.id, pkg);
                        dialog.dismiss();
                        activity.refreshCompanionUi();
                        Toast.makeText(activity,
                                (inFolder ? "Quitado de " : "Añadido a ") + f.name,
                                Toast.LENGTH_SHORT).show();
                    });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.round(42 * d));
            lp.bottomMargin = Math.round(6 * d);
            root.addView(btn, lp);
        }

        TextView btnNew = SmartTvFeatures.createActionPill(activity, "✨ Crear Nueva Carpeta...", v -> {
            dialog.dismiss();
            showCreateFolderPrompt(activity, pkg);
        });
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(42 * d));
        nLp.topMargin = Math.round(4 * d);
        root.addView(btnNew, nLp);

        dialog.setContentView(root);
        dialog.show();
    }

    public static void showFoldersManagerDialog(final MainActivity activity) {
        if (activity == null || activity.isFinishing()) return;
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (screenW * 0.68f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.76f);
        }

        float d = activity.getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.glass_panel);
        int pad = Math.round(22 * d);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(activity);
        title.setText("📁 CARPETAS Y CATEGORÍAS DE APPS");
        title.setTextColor(0xFFD0BCFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(activity);
        sub.setText("Agrupa tus aplicaciones en barras rápidas sobre el estante principal:");
        sub.setTextColor(0xCCFFFFFF);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        sub.setPadding(0, Math.round(6 * d), 0, Math.round(14 * d));
        root.addView(sub);

        TextView btnAuto = SmartTvFeatures.createActionPill(activity,
                "🪄 Auto-Agrupar Apps Inteligente (Streaming · TDT · Juegos · Utilidades)", v -> {
                    int count = generateSmartFolders(activity);
                    dialog.dismiss();
                    activity.refreshCompanionUi();
                    Toast.makeText(activity, "✨ " + count + " carpetas inteligentes creadas", Toast.LENGTH_SHORT).show();
                });
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(44 * d));
        aLp.bottomMargin = Math.round(8 * d);
        root.addView(btnAuto, aLp);

        TextView btnCreate = SmartTvFeatures.createActionPill(activity, "➕ Crear Carpeta Personalizada...", v -> {
            dialog.dismiss();
            showCreateFolderPrompt(activity, null);
        });
        root.addView(btnCreate, aLp);

        List<AppFolder> existing = loadFolders(activity);
        if (!existing.isEmpty()) {
            TextView btnClear = SmartTvFeatures.createActionPill(activity, "🧹 Ocultar / Vaciar Todas las Carpetas", v -> {
                saveFolders(activity, Collections.emptyList());
                dialog.dismiss();
                activity.refreshCompanionUi();
                Toast.makeText(activity, "Carpetas eliminadas de la pantalla principal", Toast.LENGTH_SHORT).show();
            });
            root.addView(btnClear, aLp);
        }

        TextView btnClose = SmartTvFeatures.createActionPill(activity, "Cerrar", v -> dialog.dismiss());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(38 * d));
        cLp.gravity = Gravity.END;
        root.addView(btnClose, cLp);

        dialog.setContentView(root);
        dialog.show();
        btnAuto.requestFocus();
    }

    private static void showCreateFolderPrompt(final MainActivity activity, final String optionalInitialPkg) {
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (screenW * 0.54f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
        }

        float d = activity.getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.glass_panel);
        int pad = Math.round(20 * d);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(activity);
        title.setText("➕ NUEVA CARPETA");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        final EditText input = new EditText(activity);
        input.setHint("Nombre (ej. Deportes, Infantil, Cine 4K)");
        input.setTextColor(0xFFFFFFFF);
        input.setHintTextColor(0x88FFFFFF);
        input.setSingleLine(true);
        root.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.setPadding(0, Math.round(12 * d), 0, 0);

        TextView btnSave = SmartTvFeatures.createActionPill(activity, "Guardar", v -> {
            String name = input.getText() != null ? input.getText().toString().trim() : "";
            if (name.isEmpty()) name = "Favoritos";
            AppFolder created = createOrUpdateFolder(activity, null, name, "📁");
            if (created != null && optionalInitialPkg != null) {
                togglePackageInFolder(activity, created.id, optionalInitialPkg);
            }
            dialog.dismiss();
            activity.refreshCompanionUi();
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(40 * d));
        sLp.rightMargin = Math.round(8 * d);
        row.addView(btnSave, sLp);

        TextView btnCancel = SmartTvFeatures.createActionPill(activity, "Cancelar", v -> dialog.dismiss());
        row.addView(btnCancel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(40 * d)));

        root.addView(row);
        dialog.setContentView(root);
        dialog.show();
    }
}
