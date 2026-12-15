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
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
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
    private static final int COUNTERS_PER_ROW = 3;
    private static final String DEFAULT_PREFIX = "default_";
    private static final String COUNTER_COUNT = "counter_count";
    private static final String COUNTER_PREFIX = "counter_";
    private static final String ACTION_MIDNIGHT_REFRESH =
            "com.eluiyz.sportwidget.action.MIDNIGHT_REFRESH";
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);
    private static final int[] COUNTER_CONTAINER_IDS = {
            R.id.widget_counter_1, R.id.widget_counter_2,
            R.id.widget_counter_3, R.id.widget_counter_4,
            R.id.widget_counter_5
    };
    private static final int[] COUNTER_VALUE_IDS = {
            R.id.counter_value_1, R.id.counter_value_2,
            R.id.counter_value_3, R.id.counter_value_4,
            R.id.counter_value_5
    };
    private static final int[] COUNTER_LABEL_IDS = {
            R.id.counter_label_1, R.id.counter_label_2,
            R.id.counter_label_3, R.id.counter_label_4,
            R.id.counter_label_5
    };
    private static final int[] COUNTER_UNIT_IDS = {
            R.id.counter_unit_1, R.id.counter_unit_2,
            R.id.counter_unit_3, R.id.counter_unit_4,
            R.id.counter_unit_5
    };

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
        LocalDate today = LocalDate.now();
        long elapsedDays = Math.max(0, ChronoUnit.DAYS.between(startDate, today));
        List<CounterConfig> counters = loadCounters(context, appWidgetId);
        int visibleCounters = Math.min(counters.size(), MAX_COUNTERS);
        boolean hasSecondRow = visibleCounters > COUNTERS_PER_ROW;
        android.os.Bundle options = AppWidgetManager.getInstance(context)
                .getAppWidgetOptions(appWidgetId);
        int widgetWidth = options.getInt(
                AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250);
        int widgetHeight = options.getInt(
                AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 104);
        int horizontalPadding = widgetWidth < 120 ? 4 : 10;
        int verticalPadding = widgetHeight < 100 ? 2 : 6;
        boolean showDate = widgetWidth >= 72 && widgetHeight >= 72;
        float dateSize = widgetWidth < 120 || widgetHeight < 100 ? 8f : 11f;
        float contentHeight = widgetHeight - verticalPadding * 2
                - (showDate ? dateSize + 4f : 0f);
        float rowHeight = contentHeight / (hasSecondRow ? 2 : 1);
        float cellWidth = (widgetWidth - horizontalPadding * 2)
                / Math.min(visibleCounters, COUNTERS_PER_ROW) - 4f;
        float valueSize = Math.max(8f,
                Math.min(28f, Math.min(rowHeight * 0.52f, cellWidth * 0.35f)));
        float labelSize = Math.max(6f, Math.min(12f, rowHeight * 0.27f));

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_sport);
        views.setViewPadding(
                R.id.widget_root,
                horizontalPadding,
                verticalPadding,
                horizontalPadding,
                verticalPadding);
        views.setTextViewTextSize(
                R.id.widget_date, android.util.TypedValue.COMPLEX_UNIT_SP, dateSize);
        views.setViewVisibility(
                R.id.widget_date, showDate ? android.view.View.VISIBLE : android.view.View.GONE);
        views.setTextViewText(R.id.widget_date,
                context.getString(R.string.widget_since_date, startDate.format(DATE_FORMAT)));
        views.setViewVisibility(R.id.widget_row_2,
                hasSecondRow ? android.view.View.VISIBLE : android.view.View.GONE);
        for (int i = 0; i < MAX_COUNTERS; i++) {
            int visibility = i < visibleCounters
                    ? android.view.View.VISIBLE : android.view.View.GONE;
            views.setViewVisibility(COUNTER_CONTAINER_IDS[i], visibility);
            if (i < visibleCounters) {
                setCounterView(
                        views, i, counters.get(i), elapsedDays,
                        valueSize, labelSize, cellWidth);
            }
        }

        Intent configIntent = new Intent(context, ConfigActivity.class);
        configIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                configIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent);

        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, views);
    }

    private static void setCounterView(
            RemoteViews views,
            int index,
            CounterConfig counter,
            long elapsedDays,
            float valueSize,
            float labelSize,
            float cellWidth) {
        long calculated = (long) counter.initialValue + elapsedDays * counter.dailyIncrement;
        int value = (int) Math.max(0, Math.min(Integer.MAX_VALUE, calculated));
        String valueText = String.valueOf(value);
        float digitFitSize = cellWidth * 1.25f / valueText.length();
        float counterValueSize = Math.max(7f, Math.min(valueSize, digitFitSize));
        views.setTextViewText(COUNTER_VALUE_IDS[index], valueText);
        views.setTextViewTextSize(
                COUNTER_VALUE_IDS[index], android.util.TypedValue.COMPLEX_UNIT_SP, counterValueSize);
        views.setTextViewText(COUNTER_LABEL_IDS[index], counter.label);
        views.setTextViewTextSize(
                COUNTER_LABEL_IDS[index], android.util.TypedValue.COMPLEX_UNIT_SP, labelSize);
        views.setTextViewText(COUNTER_UNIT_IDS[index], counter.unit);
        views.setTextViewTextSize(
                COUNTER_UNIT_IDS[index], android.util.TypedValue.COMPLEX_UNIT_SP,
                Math.max(6f, counterValueSize * 0.55f));
        views.setViewVisibility(
                COUNTER_UNIT_IDS[index], counter.showUnit && !counter.unit.isEmpty()
                        ? android.view.View.VISIBLE : android.view.View.GONE);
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
