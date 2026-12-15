package com.eluiyz.sportwidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

public class SportWidgetProvider extends AppWidgetProvider {
    public static final String PREFS_NAME = "sport_widget_prefs";
    public static final String KEY_START_DATE = "start_date";
    public static final String KEY_PUSH_INITIAL = "push_initial";
    public static final String KEY_PUSH_INCREMENT = "push_increment";
    public static final String KEY_PLANK_INITIAL = "plank_initial";
    public static final String KEY_PLANK_INCREMENT = "plank_increment";
    public static final String KEY_SIDE_INITIAL = "side_initial";
    public static final String KEY_SIDE_INCREMENT = "side_increment";
    public static final int MAX_COUNTERS = 5;

    private static final int LEGACY_MAX_COUNTERS = 8;
    private static final String DEFAULT_PREFIX = "default_";
    private static final String COUNTER_COUNT = "counter_count";
    private static final String COUNTER_PREFIX = "counter_";
    private static final String ACTION_MIDNIGHT_REFRESH =
            "com.eluiyz.sportwidget.action.MIDNIGHT_REFRESH";
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);
    public static class CounterConfig {
        public String label;
        public int initialValue;
        public int dailyIncrement;
        public String unit;
        public boolean showUnit;

        public CounterConfig(
                String label, int initialValue, int dailyIncrement, String unit, boolean showUnit) {
            this.label = label;
            this.initialValue = initialValue;
            this.dailyIncrement = dailyIncrement;
            this.unit = unit;
            this.showUnit = showUnit;
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        scheduleMidnightRefresh(context);
        for (int appWidgetId : appWidgetIds) {
            renderWidget(context, appWidgetId);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(
            Context context, AppWidgetManager appWidgetManager, int appWidgetId, android.os.Bundle newOptions) {
        updateWidget(context, appWidgetId);
    }

    @Override
    public void onDeleted(Context context, int[] appWidgetIds) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        for (int appWidgetId : appWidgetIds) {
            String prefix = appWidgetId + "_";
            for (String key : prefs.getAll().keySet()) {
                if (key.startsWith(prefix)) {
                    editor.remove(key);
                }
            }
        }
        editor.apply();
    }

    @Override
    public void onDisabled(Context context) {
        PendingIntent alarm = midnightRefreshIntent(context, PendingIntent.FLAG_NO_CREATE);
        if (alarm != null) {
            context.getSystemService(AlarmManager.class).cancel(alarm);
            alarm.cancel();
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (ACTION_MIDNIGHT_REFRESH.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(action)) {
            updateAllWidgets(context);
        }
    }

    public static void updateAllWidgets(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(
                new ComponentName(context, SportWidgetProvider.class));
        if (ids.length > 0) {
            scheduleMidnightRefresh(context);
            for (int id : ids) {
                renderWidget(context, id);
            }
        }
    }

    public static void updateWidget(Context context, int appWidgetId) {
        scheduleMidnightRefresh(context);
        renderWidget(context, appWidgetId);
    }

    static boolean canScheduleExactRefresh(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || context.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    private static void scheduleMidnightRefresh(Context context) {
        ZoneId zone = ZoneId.systemDefault();
        long nextMidnight = LocalDate.now(zone).plusDays(1)
                .atStartOfDay(zone).toInstant().toEpochMilli();
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        PendingIntent alarm = midnightRefreshIntent(context, 0);
        if (canScheduleExactRefresh(context)) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMidnight, alarm);
                return;
            } catch (SecurityException ignored) {
                // Exact alarm access may have changed since the permission check.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMidnight, alarm);
    }

    private static PendingIntent midnightRefreshIntent(Context context, int flags) {
        Intent intent = new Intent(context, SportWidgetProvider.class).setAction(ACTION_MIDNIGHT_REFRESH);
        return PendingIntent.getBroadcast(context, 0, intent, flags | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void renderWidget(Context context, int appWidgetId) {
        LocalDate startDate = loadLocalDate(context, appWidgetId);
        long elapsedDays = elapsedDaysSince(startDate);
        List<CounterConfig> counters = loadCounters(context, appWidgetId);
        Intent configIntent = new Intent(context, ConfigActivity.class);
        configIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                configIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        Bundle options = manager.getAppWidgetOptions(appWidgetId);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            List<SizeF> sizes = options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
            if (sizes != null && !sizes.isEmpty() && sizes.size() <= 16) {
                Map<SizeF, RemoteViews> layouts = new LinkedHashMap<>();
                for (SizeF size : sizes) {
                    layouts.put(size, buildLayout(context, size.getWidth(), size.getHeight(),
                            counters, elapsedDays, startDate, pendingIntent));
                }
                manager.updateAppWidget(appWidgetId, new RemoteViews(layouts));
                return;
            }
        }

        int minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 48);
        int minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 48);
        int maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minWidth);
        int maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minHeight);
        RemoteViews portrait = buildLayout(context, minWidth, maxHeight, counters, elapsedDays,
                startDate, pendingIntent);
        RemoteViews landscape = buildLayout(context, maxWidth, minHeight, counters, elapsedDays,
                startDate, pendingIntent);
        manager.updateAppWidget(appWidgetId, new RemoteViews(landscape, portrait));
    }

    static RemoteViews buildPreview(Context context, float width, float height,
            List<CounterConfig> counters, LocalDate startDate) {
        return buildLayout(context, width, height, counters, elapsedDaysSince(startDate),
                startDate, null);
    }

    private static long elapsedDaysSince(LocalDate startDate) {
        return Math.max(0, ChronoUnit.DAYS.between(startDate, LocalDate.now()));
    }

    private static RemoteViews buildLayout(Context context, float width, float height,
            List<CounterConfig> counters, long elapsedDays, LocalDate startDate, PendingIntent click) {
        String pkg = context.getPackageName();
        RemoteViews views = new RemoteViews(pkg, R.layout.widget_sport);
        int count = Math.min(counters.size(), MAX_COUNTERS);
        int padding = width < 100 || height < 80 ? 1 : 6;
        int paddingPx = Math.round(padding * context.getResources().getDisplayMetrics().density);
        views.setViewPadding(R.id.widget_root, paddingPx, paddingPx, paddingPx, paddingPx);
        boolean showDate = width >= 100 && height >= 80;
        views.setViewVisibility(R.id.widget_date, showDate ? View.VISIBLE : View.GONE);
        views.setTextViewText(R.id.widget_date,
                context.getString(R.string.widget_since_date, startDate.format(DATE_FORMAT)));
        float contentWidth = Math.max(1, width - 2 * padding);
        float contentHeight = Math.max(1, height - 2 * padding - (showDate ? 16 : 0));
        int columns = 1;
        float bestFit = 0;
        for (int candidate = 1; candidate <= count; candidate++) {
            int rows = (count + candidate - 1) / candidate;
            float fit = Math.min(contentWidth / candidate / 1.6f, contentHeight / rows);
            if (fit > bestFit) {
                columns = candidate;
                bestFit = fit;
            }
        }

        float rowHeight = contentHeight / ((count + columns - 1) / columns);
        views.removeAllViews(R.id.widget_rows);
        for (int first = 0; first < count; first += columns) {
            RemoteViews row = new RemoteViews(pkg, R.layout.widget_row);
            int length = Math.min(columns, count - first);
            float cellWidth = contentWidth / length;
            for (int i = first; i < first + length; i++) {
                CounterConfig counter = counters.get(i);
                long calculated = counter.initialValue + elapsedDays * counter.dailyIncrement;
                String value = String.valueOf(Math.max(0, Math.min(Integer.MAX_VALUE, calculated)));
                boolean showLabel = cellWidth >= 28 && rowHeight >= 23;
                boolean showUnit = cellWidth >= 40 && counter.showUnit && !counter.unit.isEmpty();
                float valueWidth = cellWidth * (showUnit ? 0.65f : 1f);
                float size = Math.min(42f, Math.min(rowHeight * (showLabel ? 0.48f : 0.78f),
                        valueWidth * 1.25f / value.length()));
                RemoteViews cell = new RemoteViews(pkg, R.layout.widget_counter_cell);
                cell.setTextViewText(R.id.counter_value, value);
                cell.setTextViewTextSize(R.id.counter_value, TypedValue.COMPLEX_UNIT_DIP, size);
                cell.setTextViewText(R.id.counter_label, counter.label);
                cell.setTextViewTextSize(R.id.counter_label, TypedValue.COMPLEX_UNIT_DIP,
                        Math.min(16f, rowHeight * 0.28f));
                cell.setViewVisibility(R.id.counter_label, showLabel ? View.VISIBLE : View.GONE);
                cell.setTextViewText(R.id.counter_unit, counter.unit);
                cell.setTextViewTextSize(R.id.counter_unit, TypedValue.COMPLEX_UNIT_DIP,
                        Math.min(16f, size * 0.55f));
                cell.setViewVisibility(R.id.counter_unit, showUnit ? View.VISIBLE : View.GONE);
                cell.setContentDescription(R.id.counter_cell, counter.label + " " + value
                        + (counter.showUnit ? " " + counter.unit : ""));
                row.addView(R.id.widget_row, cell);
            }
            views.addView(R.id.widget_rows, row);
        }
        if (click != null) {
            views.setOnClickPendingIntent(R.id.widget_root, click);
        }
        return views;
    }

    public static List<CounterConfig> loadCounters(Context context, int appWidgetId) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String prefix = appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID
                ? DEFAULT_PREFIX : appWidgetId + "_";
        String countKey = prefix + COUNTER_COUNT;

        if (prefs.contains(countKey)) {
            // Older configurations remain editable so users can choose which five to keep.
            int count = Math.max(1, Math.min(LEGACY_MAX_COUNTERS, prefs.getInt(countKey, 3)));
            List<CounterConfig> counters = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                String key = prefix + COUNTER_PREFIX + i + "_";
                counters.add(new CounterConfig(
                        prefs.getString(key + "label", "Compteur " + (i + 1)),
                        prefs.getInt(key + "initial", 0),
                        prefs.getInt(key + "increment", 0),
                        prefs.getString(key + "unit", ""),
                        prefs.getBoolean(key + "show_unit", false)));
            }
            return counters;
        }

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            boolean hasLegacyWidgetConfig =
                    prefs.contains(appWidgetId + "_" + KEY_PUSH_INITIAL)
                            || prefs.contains(appWidgetId + "_" + KEY_PLANK_INITIAL)
                            || prefs.contains(appWidgetId + "_" + KEY_SIDE_INITIAL);
            if (!hasLegacyWidgetConfig && prefs.contains(DEFAULT_PREFIX + COUNTER_COUNT)) {
                return loadCounters(context, AppWidgetManager.INVALID_APPWIDGET_ID);
            }
        }

        List<CounterConfig> legacyCounters = new ArrayList<>();
        legacyCounters.add(new CounterConfig("Pompes",
                        loadInt(context, appWidgetId, KEY_PUSH_INITIAL, 1),
                        loadInt(context, appWidgetId, KEY_PUSH_INCREMENT, 1),
                        "", false));
        legacyCounters.add(new CounterConfig("Gainage 1",
                        loadInt(context, appWidgetId, KEY_PLANK_INITIAL, 3),
                        loadInt(context, appWidgetId, KEY_PLANK_INCREMENT, 3),
                        "s", true));
        legacyCounters.add(new CounterConfig("Gainage 2",
                        loadInt(context, appWidgetId, KEY_SIDE_INITIAL, 5),
                        loadInt(context, appWidgetId, KEY_SIDE_INCREMENT, 5),
                        "s", true));
        return legacyCounters;
    }

    public static void saveWidgetConfig(
            Context context, int appWidgetId, LocalDate startDate, List<CounterConfig> counters) {
        saveConfig(context, appWidgetId + "_", startDate, counters);
    }

    public static void saveDefaults(
            Context context, LocalDate startDate, List<CounterConfig> counters) {
        saveConfig(context, DEFAULT_PREFIX, startDate, counters);
    }

    private static void saveConfig(
            Context context, String prefix, LocalDate startDate, List<CounterConfig> counters) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit()
                .putString(prefix + KEY_START_DATE, startDate.toString())
                .putInt(prefix + COUNTER_COUNT, counters.size());
        for (int i = 0; i < counters.size(); i++) {
            CounterConfig counter = counters.get(i);
            String key = prefix + COUNTER_PREFIX + i + "_";
            editor.putString(key + "label", counter.label)
                    .putInt(key + "initial", counter.initialValue)
                    .putInt(key + "increment", counter.dailyIncrement)
                    .putString(key + "unit", counter.unit)
                    .putBoolean(key + "show_unit", counter.showUnit);
        }
        for (int i = counters.size(); i < LEGACY_MAX_COUNTERS; i++) {
            String key = prefix + COUNTER_PREFIX + i + "_";
            editor.remove(key + "label")
                    .remove(key + "initial")
                    .remove(key + "increment")
                    .remove(key + "unit")
                    .remove(key + "show_unit");
        }
        editor.apply();
    }

    public static LocalDate loadLocalDate(Context context, int appWidgetId) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String key = appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID
                ? DEFAULT_PREFIX + KEY_START_DATE
                : appWidgetId + "_" + KEY_START_DATE;
        String value = prefs.getString(key, null);
        if (value == null) {
            value = prefs.getString(DEFAULT_PREFIX + KEY_START_DATE, null);
        }
        if (value != null) {
            try {
                return LocalDate.parse(value);
            } catch (Exception ignored) {
            }
        }
        return LocalDate.now();
    }

    public static int loadInt(
            Context context, int appWidgetId, String key, int fallback) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String widgetKey = appWidgetId + "_" + key;
        if (prefs.contains(widgetKey)) {
            return prefs.getInt(widgetKey, fallback);
        }
        return prefs.getInt(DEFAULT_PREFIX + key, fallback);
    }
}
