package com.gathin.tvhome;

import android.app.Activity;
import android.app.Dialog;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Aura Lock (4-to-6-digit SHA-256 salted PIN) & Local Screen Time Parental Controls
 * inspired by CleanMyTV Home's AppLock + ScreenTime modules.
 * Zero telemetry: all usage stats and hashed PINs remain 100% local on the TV.
 */
public final class AuraLockManager {

    public static final String KEY_PIN_HASH = "m3_auralock_pin_hash";
    public static final String KEY_PIN_SALT = "m3_auralock_pin_salt";
    public static final String KEY_LOCKED_PKGS = "m3_auralock_packages";
    public static final String KEY_LOCK_SETTINGS = "m3_auralock_settings";
    public static final String KEY_DAILY_LIMIT_MIN = "m3_screentime_limit_min";
    public static final String KEY_BYPASS_DATE = "m3_screentime_bypass_date";

    private static final long TEMP_UNLOCK_WINDOW_MS = 120_000L; // 2 min session window
    private static final Map<String, Long> TEMP_UNLOCKED_UNTIL = new ConcurrentHashMap<>();

    private AuraLockManager() {
    }

    // =============================================================================================
    // 1. PURE-JVM PIN CRYPTOGRAPHY & VALIDATION (JUnit-testable)
    // =============================================================================================

    public static boolean isValidPinFormat(String pin) {
        if (pin == null) return false;
        String trimmed = pin.trim();
        if (trimmed.length() < 4 || trimmed.length() > 6) return false;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    public static String generateSalt() {
        byte[] bytes = new byte[12];
        new SecureRandom().nextBytes(bytes);
        return bytesToHex(bytes);
    }

    public static String hashPin(String pin, String salt) {
        if (pin == null || salt == null) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((salt + ":" + pin.trim()).getBytes(StandardCharsets.UTF_8));
            return bytesToHex(digest);
        } catch (Throwable t) {
            return "";
        }
    }

    public static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) return false;
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }

    private static String bytesToHex(byte[] bytes) {
        char[] hexChars = "0123456789abcdef".toCharArray();
        char[] out = new char[bytes.length * 2];
        for (int j = 0; j < bytes.length; j++) {
            int v = bytes[j] & 0xFF;
            out[j * 2] = hexChars[v >>> 4];
            out[j * 2 + 1] = hexChars[v & 0x0F];
        }
        return new String(out);
    }

    // =============================================================================================
    // 2. PREFERENCES & PACKAGE LOCK STATE
    // =============================================================================================

    public static boolean isPinConfigured(Context ctx) {
        if (ctx == null) return false;
        SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        String hash = sp.getString(KEY_PIN_HASH, "");
        String salt = sp.getString(KEY_PIN_SALT, "");
        return hash != null && !hash.isEmpty() && salt != null && !salt.isEmpty();
    }

    public static boolean setPin(Context ctx, String newPin) {
        if (ctx == null || !isValidPinFormat(newPin)) return false;
        String salt = generateSalt();
        String hash = hashPin(newPin, salt);
        if (hash.isEmpty()) return false;
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PIN_SALT, salt)
                .putString(KEY_PIN_HASH, hash)
                .apply();
        return true;
    }

    public static void clearPin(Context ctx) {
        if (ctx == null) return;
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_PIN_SALT)
                .remove(KEY_PIN_HASH)
                .apply();
        TEMP_UNLOCKED_UNTIL.clear();
    }

    public static boolean verifyPin(Context ctx, String candidatePin) {
        if (ctx == null || !isValidPinFormat(candidatePin)) return false;
        SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        String salt = sp.getString(KEY_PIN_SALT, "");
        String expected = sp.getString(KEY_PIN_HASH, "");
        if (salt == null || salt.isEmpty() || expected == null || expected.isEmpty()) return false;
        return constantTimeEquals(expected, hashPin(candidatePin, salt));
    }

    public static Set<String> getLockedPackages(Context ctx) {
        if (ctx == null) return Collections.emptySet();
        SharedPreferences sp = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        Set<String> saved = sp.getStringSet(KEY_LOCKED_PKGS, Collections.emptySet());
        return saved != null ? new HashSet<>(saved) : new HashSet<>();
    }

    public static boolean isPackageLocked(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.isEmpty()) return false;
        return getLockedPackages(ctx).contains(pkg);
    }

    public static void setPackageLocked(Context ctx, String pkg, boolean locked) {
        if (ctx == null || pkg == null || pkg.isEmpty() || pkg.equals(ctx.getPackageName())) return;
        Set<String> set = new HashSet<>(getLockedPackages(ctx));
        if (locked) set.add(pkg);
        else set.remove(pkg);
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putStringSet(KEY_LOCKED_PKGS, set)
                .apply();
    }

    public static boolean isSettingsLocked(Context ctx) {
        if (ctx == null) return false;
        return isPinConfigured(ctx) && ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_LOCK_SETTINGS, true);
    }

    public static void setSettingsLocked(Context ctx, boolean locked) {
        if (ctx == null) return;
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_LOCK_SETTINGS, locked)
                .apply();
    }

    public static void grantTemporaryUnlock(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        TEMP_UNLOCKED_UNTIL.put(pkg, System.currentTimeMillis() + TEMP_UNLOCK_WINDOW_MS);
    }

    public static boolean isTemporarilyUnlocked(String pkg) {
        if (pkg == null) return false;
        Long until = TEMP_UNLOCKED_UNTIL.get(pkg);
        if (until == null) return false;
        if (System.currentTimeMillis() < until) return true;
        TEMP_UNLOCKED_UNTIL.remove(pkg);
        return false;
    }

    // =============================================================================================
    // 3. SCREEN TIME & DAILY PARENTAL GOALS
    // =============================================================================================

    public static final class ScreenTimeEntry {
        public final String pkg;
        public final String label;
        public final int minutes;

        public ScreenTimeEntry(String pkg, String label, int minutes) {
            this.pkg = pkg;
            this.label = label;
            this.minutes = minutes;
        }
    }

    public static int getDailyLimitMinutes(Context ctx) {
        if (ctx == null) return 0;
        return Math.max(0, ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .getInt(KEY_DAILY_LIMIT_MIN, 0));
    }

    public static void setDailyLimitMinutes(Context ctx, int minutes) {
        if (ctx == null) return;
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_DAILY_LIMIT_MIN, Math.max(0, minutes))
                .remove(KEY_BYPASS_DATE)
                .apply();
    }

    private static String todayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static boolean isDailyLimitBypassedToday(Context ctx) {
        if (ctx == null) return false;
        String saved = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_BYPASS_DATE, "");
        return todayKey().equals(saved);
    }

    public static void bypassDailyLimitForToday(Context ctx) {
        if (ctx == null) return;
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_BYPASS_DATE, todayKey())
                .apply();
    }

    public static List<ScreenTimeEntry> getTodayScreenTime(Context ctx) {
        List<ScreenTimeEntry> result = new ArrayList<>();
        if (ctx == null) return result;
        try {
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return result;
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            long start = cal.getTimeInMillis();
            long now = System.currentTimeMillis();

            List<UsageStats> raw = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now);
            if (raw == null || raw.isEmpty()) return result;

            String selfPkg = ctx.getPackageName();
            Map<String, Long> totalsMs = new HashMap<>();
            for (UsageStats u : raw) {
                if (u == null || u.getPackageName() == null) continue;
                if (u.getLastTimeUsed() < start) continue;
                String pkg = u.getPackageName();
                if (selfPkg.equals(pkg) || "com.android.systemui".equals(pkg)) continue;
                long fg = u.getTotalTimeInForeground();
                if (fg <= 0) continue;
                totalsMs.put(pkg, Math.max(totalsMs.getOrDefault(pkg, 0L), fg));
            }
            for (Map.Entry<String, Long> e : totalsMs.entrySet()) {
                int mins = (int) (e.getValue() / 60_000L);
                if (mins <= 0) continue;
                String label = MaterialThemeHelper.getAppLabel(ctx, e.getKey());
                result.add(new ScreenTimeEntry(e.getKey(), label, mins));
            }
            Collections.sort(result, (a, b) -> Integer.compare(b.minutes, a.minutes));
        } catch (Throwable ignored) {
        }
        return result;
    }

    public static int getTotalScreenTimeMinutesToday(Context ctx) {
        int sum = 0;
        for (ScreenTimeEntry e : getTodayScreenTime(ctx)) {
            sum += e.minutes;
        }
        return sum;
    }

    public static boolean isDailyLimitReached(Context ctx) {
        if (ctx == null) return false;
        int limit = getDailyLimitMinutes(ctx);
        if (limit <= 0 || isDailyLimitBypassedToday(ctx)) return false;
        return getTotalScreenTimeMinutesToday(ctx) >= limit;
    }

    public static boolean shouldInterceptLaunch(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.isEmpty() || pkg.equals(ctx.getPackageName())) return false;
        if (!isPinConfigured(ctx)) return false;
        if (isTemporarilyUnlocked(pkg)) return false;
        return isPackageLocked(ctx, pkg) || isDailyLimitReached(ctx);
    }

    // =============================================================================================
    // 4. 10-FOOT D-PAD PIN DIALOG & DASHBOARD
    // =============================================================================================

    public static void checkAndRunProtected(final Activity activity, final String pkg,
                                            final String label, final Runnable onAuthorized) {
        if (activity == null || onAuthorized == null) return;
        if (!shouldInterceptLaunch(activity, pkg)) {
            onAuthorized.run();
            return;
        }
        boolean byLimit = !isPackageLocked(activity, pkg) && isDailyLimitReached(activity);
        String reason = byLimit
                ? "⏳ Límite diario de Tiempo de Pantalla alcanzado (" + getDailyLimitMinutes(activity) + " min)"
                : "🔒 App protegida con Aura Lock: " + (label != null && !label.isEmpty() ? label : pkg);

        showPinPromptDialog(activity, reason, () -> {
            if (pkg != null && !pkg.isEmpty()) grantTemporaryUnlock(pkg);
            if (byLimit) bypassDailyLimitForToday(activity);
            onAuthorized.run();
        });
    }

    public static void checkSettingsAndRun(final Activity activity, final String actionTitle, final Runnable onAuthorized) {
        if (activity == null || onAuthorized == null) return;
        if (!isSettingsLocked(activity)) {
            onAuthorized.run();
            return;
        }
        showPinPromptDialog(activity, "🔒 Introduce tu PIN para abrir " + actionTitle, onAuthorized);
    }

    public static void showPinPromptDialog(final Activity activity, final String subtitle, final Runnable onVerified) {
        showPinPadDialogInternal(activity, "🔒 AURA LOCK · VERIFICACIÓN DE PIN", subtitle, false, enteredPin -> {
            if (verifyPin(activity, enteredPin)) {
                if (onVerified != null) onVerified.run();
                return true;
            }
            Toast.makeText(activity, "❌ PIN incorrecto", Toast.LENGTH_SHORT).show();
            return false;
        });
    }

    public static void showSetNewPinDialog(final Activity activity, final Runnable onSaved) {
        showPinPadDialogInternal(activity, "🔐 CONFIGURAR NUEVO PIN AURA LOCK (4–6 DÍGITOS)",
                "Usa las flechas del mando o los números 0–9 y pulsa ✓ Guardar", true, enteredPin -> {
                    if (!isValidPinFormat(enteredPin)) {
                        Toast.makeText(activity, "El PIN debe tener entre 4 y 6 dígitos", Toast.LENGTH_SHORT).show();
                        return false;
                    }
                    setPin(activity, enteredPin);
                    Toast.makeText(activity, "✅ PIN Aura Lock activado", Toast.LENGTH_SHORT).show();
                    if (onSaved != null) onSaved.run();
                    return true;
                });
    }

    private interface PinCallback {
        boolean onSubmit(String pin);
    }

    private static void showPinPadDialogInternal(final Activity activity, String title, String subtitle,
                                                 boolean settingNew, final PinCallback callback) {
        if (activity == null || activity.isFinishing()) return;
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (screenW * 0.56f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.80f);
        }

        final StringBuilder buffer = new StringBuilder();
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundResource(R.drawable.glass_panel);
        int pad = dp(activity, 22);
        root.setPadding(pad, pad, pad, pad);

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title);
        tvTitle.setTextColor(0xFFD0BCFF);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(tvTitle);

        TextView tvSub = new TextView(activity);
        tvSub.setText(subtitle);
        tvSub.setTextColor(0xFFFFFFFF);
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        tvSub.setGravity(Gravity.CENTER);
        tvSub.setPadding(0, dp(activity, 8), 0, dp(activity, 12));
        root.addView(tvSub);

        final TextView tvDots = new TextView(activity);
        tvDots.setText("○  ○  ○  ○");
        tvDots.setTextColor(0xFF80D5C8);
        tvDots.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f);
        tvDots.setTypeface(Typeface.DEFAULT_BOLD);
        tvDots.setGravity(Gravity.CENTER);
        tvDots.setPadding(0, dp(activity, 6), 0, dp(activity, 16));
        root.addView(tvDots);

        final Runnable refreshDots = () -> {
            int len = buffer.length();
            int slots = Math.max(4, len);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < slots; i++) {
                if (i > 0) sb.append("  ");
                sb.append(i < len ? "●" : "○");
            }
            tvDots.setText(sb.toString());
        };

        String[][] gridLabels = {
                {"1", "2", "3"},
                {"4", "5", "6"},
                {"7", "8", "9"},
                {"⌫", "0", settingNew ? "✓" : "OK"}
        };

        View firstDigitBtn = null;
        for (String[] r : gridLabels) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            for (final String key : r) {
                TextView btn = SmartTvFeatures.createActionPill(activity, key, v -> {
                    if ("⌫".equals(key)) {
                        if (buffer.length() > 0) buffer.deleteCharAt(buffer.length() - 1);
                        refreshDots.run();
                    } else if ("OK".equals(key) || "✓".equals(key)) {
                        if (callback.onSubmit(buffer.toString())) {
                            dialog.dismiss();
                        } else {
                            buffer.setLength(0);
                            refreshDots.run();
                        }
                    } else if (buffer.length() < 6) {
                        buffer.append(key);
                        refreshDots.run();
                        if (!settingNew && buffer.length() >= 4 && verifyPin(activity, buffer.toString())) {
                            if (callback.onSubmit(buffer.toString())) {
                                dialog.dismiss();
                            }
                        }
                    }
                });
                btn.setGravity(Gravity.CENTER);
                btn.setMinWidth(dp(activity, 76));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(activity, 84), dp(activity, 44));
                lp.setMargins(dp(activity, 6), dp(activity, 5), dp(activity, 6), dp(activity, 5));
                row.addView(btn, lp);
                if ("5".equals(key)) firstDigitBtn = btn;
            }
            root.addView(row);
        }

        TextView btnCancel = SmartTvFeatures.createActionPill(activity, "Cancelar", v -> dialog.dismiss());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 38));
        cLp.topMargin = dp(activity, 12);
        root.addView(btnCancel, cLp);

        dialog.setOnKeyListener((d, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
                if (buffer.length() < 6) {
                    buffer.append((char) ('0' + (keyCode - KeyEvent.KEYCODE_0)));
                    refreshDots.run();
                    if (!settingNew && buffer.length() >= 4 && verifyPin(activity, buffer.toString())) {
                        if (callback.onSubmit(buffer.toString())) dialog.dismiss();
                    }
                }
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DEL && buffer.length() > 0) {
                buffer.deleteCharAt(buffer.length() - 1);
                refreshDots.run();
                return true;
            }
            return false;
        });

        dialog.setContentView(root);
        dialog.show();
        if (firstDigitBtn != null) firstDigitBtn.requestFocus();
    }

    public static void showAuraLockDashboardDialog(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        if (isPinConfigured(activity)) {
            showPinPromptDialog(activity, "Introduce tu PIN actual para gestionar Aura Lock y Tiempo de Pantalla",
                    () -> openDashboardUnlocked(activity));
        } else {
            openDashboardUnlocked(activity);
        }
    }

    private static void openDashboardUnlocked(final Activity activity) {
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            w.setLayout((int) (screenW * 0.80f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.setDimAmount(0.78f);
        }

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.glass_panel);
        int pad = dp(activity, 22);
        root.setPadding(pad, pad, pad, pad);

        TextView header = new TextView(activity);
        header.setText("🔒 AURA LOCK & ⏳ TIEMPO DE PANTALLA (CONTROL PARENTAL LOCAL)");
        header.setTextColor(0xFFD0BCFF);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(header);

        // Screen time summary
        List<ScreenTimeEntry> usage = getTodayScreenTime(activity);
        int totalMins = 0;
        for (ScreenTimeEntry e : usage) totalMins += e.minutes;
        int limitMins = getDailyLimitMinutes(activity);

        StringBuilder stSummary = new StringBuilder();
        stSummary.append("⏳ Uso hoy en este televisor: ").append(formatMinutes(totalMins));
        if (limitMins > 0) {
            stSummary.append("  ·  Límite diario: ").append(formatMinutes(limitMins));
        } else {
            stSummary.append("  ·  Límite diario: Desactivado");
        }
        if (!usage.isEmpty()) {
            stSummary.append("\n📊 Top Apps hoy: ");
            for (int i = 0; i < Math.min(4, usage.size()); i++) {
                if (i > 0) stSummary.append("  ·  ");
                stSummary.append(usage.get(i).label).append(" (").append(formatMinutes(usage.get(i).minutes)).append(")");
            }
        } else {
            stSummary.append("\n💡 Si no ves tiempos, concede 'Acceso a datos de uso' en Ajustes → Apps → Acceso especial.");
        }

        TextView tvUsage = new TextView(activity);
        tvUsage.setText(stSummary.toString());
        tvUsage.setTextColor(0xE6FFFFFF);
        tvUsage.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tvUsage.setPadding(0, dp(activity, 8), 0, dp(activity, 12));
        root.addView(tvUsage);

        // Action row 1: PIN setup / clear + Settings lock + Daily limit cycle
        LinearLayout controls = new LinearLayout(activity);
        controls.setOrientation(LinearLayout.HORIZONTAL);

        boolean hasPin = isPinConfigured(activity);
        TextView btnPin = SmartTvFeatures.createActionPill(activity,
                hasPin ? "🔑 Cambiar PIN" : "🔐 Crear PIN (4–6 dígitos)", v -> {
                    dialog.dismiss();
                    showSetNewPinDialog(activity, () -> openDashboardUnlocked(activity));
                });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 40));
        cLp.rightMargin = dp(activity, 8);
        controls.addView(btnPin, cLp);

        if (hasPin) {
            TextView btnRemovePin = SmartTvFeatures.createActionPill(activity, "🔓 Desactivar PIN", v -> {
                clearPin(activity);
                Toast.makeText(activity, "🔓 PIN Aura Lock desactivado", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                openDashboardUnlocked(activity);
            });
            controls.addView(btnRemovePin, cLp);
        }

        final int[] limits = {0, 60, 90, 120, 180, 240};
        final TextView btnLimit = SmartTvFeatures.createActionPill(activity,
                "⏳ Límite Diario: " + (limitMins == 0 ? "Sin límite" : formatMinutes(limitMins)), null);
        btnLimit.setOnClickListener(v -> {
            int cur = getDailyLimitMinutes(activity);
            int next = 0;
            for (int i = 0; i < limits.length; i++) {
                if (limits[i] == cur) {
                    next = limits[(i + 1) % limits.length];
                    break;
                }
            }
            setDailyLimitMinutes(activity, next);
            btnLimit.setText("⏳ Límite Diario: " + (next == 0 ? "Sin límite" : formatMinutes(next)));
        });
        controls.addView(btnLimit, cLp);

        TextView btnClose = SmartTvFeatures.createActionPill(activity, "Cerrar", v -> dialog.dismiss());
        controls.addView(btnClose, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 40)));
        root.addView(controls);

        // App Lock Toggles list
        TextView sub = new TextView(activity);
        sub.setText("\n📱 Pulsa OK sobre cualquier aplicación para bloquearla o desbloquearla con tu PIN:");
        sub.setTextColor(0xB3FFFFFF);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        sub.setPadding(0, dp(activity, 6), 0, dp(activity, 6));
        root.addView(sub);

        LinearLayout appList = new LinearLayout(activity);
        appList.setOrientation(LinearLayout.VERTICAL);

        PackageManager pm = activity.getPackageManager();
        Intent probe = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        List<ResolveInfo> apps = new ArrayList<>(pm.queryIntentActivities(probe, 0));
        Set<String> seen = new HashSet<>();
        for (ResolveInfo ri : apps) {
            if (ri.activityInfo == null) continue;
            final String pkg = ri.activityInfo.packageName;
            if (pkg.equals(activity.getPackageName()) || !seen.add(pkg)) continue;
            final String label = String.valueOf(ri.loadLabel(pm));
            boolean locked = isPackageLocked(activity, pkg);
            final TextView rowBtn = SmartTvFeatures.createActionPill(activity,
                    (locked ? "🔒 " : "🔓 ") + label + "  (" + pkg + ")", null);
            rowBtn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            rowBtn.setOnClickListener(v -> {
                if (!isPinConfigured(activity)) {
                    Toast.makeText(activity, "Primero crea un PIN arriba para activar bloqueos", Toast.LENGTH_LONG).show();
                    return;
                }
                boolean next = !isPackageLocked(activity, pkg);
                setPackageLocked(activity, pkg, next);
                rowBtn.setText((next ? "🔒 " : "🔓 ") + label + "  (" + pkg + ")");
            });
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 38));
            rLp.bottomMargin = dp(activity, 5);
            appList.addView(rowBtn, rLp);
        }

        ScrollView sv = new ScrollView(activity);
        sv.setVerticalScrollBarEnabled(false);
        root.addView(appList);
        sv.addView(root);
        dialog.setContentView(sv);
        dialog.show();
        btnPin.requestFocus();
    }

    private static String formatMinutes(int mins) {
        if (mins < 60) return mins + " min";
        int h = mins / 60;
        int m = mins % 60;
        return m == 0 ? (h + " h") : (h + " h " + m + " min");
    }

    public static JSONObject toStatusJson(Context ctx) {
        JSONObject obj = new JSONObject();
        try {
            obj.put("ok", true);
            obj.put("pinConfigured", isPinConfigured(ctx));
            obj.put("settingsLocked", isSettingsLocked(ctx));
            obj.put("dailyLimitMin", getDailyLimitMinutes(ctx));
            obj.put("dailyLimitReached", isDailyLimitReached(ctx));
            obj.put("totalMinutesToday", getTotalScreenTimeMinutesToday(ctx));

            JSONArray lockedArr = new JSONArray();
            for (String p : getLockedPackages(ctx)) lockedArr.put(p);
            obj.put("lockedPackages", lockedArr);

            JSONArray usageArr = new JSONArray();
            List<ScreenTimeEntry> entries = getTodayScreenTime(ctx);
            for (int i = 0; i < Math.min(15, entries.size()); i++) {
                ScreenTimeEntry e = entries.get(i);
                usageArr.put(new JSONObject()
                        .put("pkg", e.pkg)
                        .put("label", e.label)
                        .put("minutes", e.minutes));
            }
            obj.put("screenTime", usageArr);
        } catch (Throwable ignored) {
        }
        return obj;
    }

    private static int dp(Context ctx, int val) {
        return Math.round(val * ctx.getResources().getDisplayMetrics().density);
    }
}
