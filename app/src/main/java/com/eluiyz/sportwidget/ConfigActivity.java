package com.eluiyz.sportwidget;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.ContextThemeWrapper;
import android.view.DisplayCutout;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ConfigActivity extends Activity {
    private static final DateTimeFormatter DISPLAY_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);
    private static final String STATE_START_DATE = "start_date";
    private static final String STATE_COUNTERS = "counters";

    private final List<CounterEditor> counterEditors = new ArrayList<>();
    private LocalDate startDate = LocalDate.now();
    private int appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private LinearLayout counterContainer;
    private TextView counterCount;
    private FrameLayout widgetPreview;
    private ContextThemeWrapper widgetTheme;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_config);
        applySystemInsets(findViewById(R.id.config_scroll));

        appWidgetId = getIntent().getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED);
        } else {
            SportWidgetProvider.updateAllWidgets(this);
        }

        startDate = SportWidgetProvider.loadLocalDate(this, appWidgetId);
        if (savedInstanceState != null) {
            startDate = LocalDate.ofEpochDay(savedInstanceState.getLong(STATE_START_DATE));
        }
        Button dateButton = findViewById(R.id.button_start_date);
        dateButton.setText(startDate.format(DISPLAY_FORMAT));

        counterContainer = findViewById(R.id.counter_container);
        counterCount = findViewById(R.id.counter_count);
        widgetPreview = findViewById(R.id.widget_preview);
        widgetTheme = new ContextThemeWrapper(this, R.style.AppTheme);
        widgetPreview.addOnLayoutChangeListener((view, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                refreshWidgetPreview();
            }
        });

        ArrayList<Bundle> drafts = savedInstanceState == null ? null
                : savedInstanceState.getParcelableArrayList(STATE_COUNTERS);
        if (drafts == null) {
            for (SportWidgetProvider.CounterConfig config
                    : SportWidgetProvider.loadCounters(this, appWidgetId)) {
                addCounterEditor(config);
            }
        } else {
            for (Bundle draft : drafts) {
                addCounterEditor(draft.getString("label"), draft.getString("initial"),
                        draft.getString("increment"), draft.getString("unit"),
                        draft.getBoolean("show_unit"));
            }
        }
        refreshCounterCards();
        if (counterEditors.size() > SportWidgetProvider.MAX_COUNTERS) {
            showLegacyLimitMessage();
        }

        dateButton.setOnClickListener(v -> new DatePickerDialog(
                ConfigActivity.this,
                (view, year, month, dayOfMonth) -> {
                    startDate = LocalDate.of(year, month + 1, dayOfMonth);
                    dateButton.setText(startDate.format(DISPLAY_FORMAT));
                    refreshWidgetPreview();
                },
                startDate.getYear(),
                startDate.getMonthValue() - 1,
                startDate.getDayOfMonth()
        ).show());

        findViewById(R.id.button_add_counter).setOnClickListener(v -> {
            if (counterEditors.size() >= SportWidgetProvider.MAX_COUNTERS) {
                Toast.makeText(this, getString(R.string.counter_limit, SportWidgetProvider.MAX_COUNTERS),
                        Toast.LENGTH_SHORT).show();
                return;
            }
            CounterEditor editor = addCounterEditor(new SportWidgetProvider.CounterConfig(
                    "", 0, 0, "", false));
            refreshCounterCards();
            editor.label.requestFocus();
        });

        findViewById(R.id.button_save).setOnClickListener(v -> saveConfiguration());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            findViewById(R.id.button_exact_refresh).setOnClickListener(v -> startActivity(new Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.fromParts("package", getPackageName(), null))));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        findViewById(R.id.button_exact_refresh).setVisibility(
                SportWidgetProvider.canScheduleExactRefresh(this) ? View.GONE : View.VISIBLE);
        refreshWidgetPreview();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_START_DATE, startDate.toEpochDay());
        ArrayList<Bundle> drafts = new ArrayList<>();
        for (CounterEditor editor : counterEditors) {
            Bundle draft = new Bundle();
            draft.putString("label", editor.label.getText().toString());
            draft.putString("initial", editor.initial.getText().toString());
            draft.putString("increment", editor.increment.getText().toString());
            draft.putString("unit", editor.unit.getText().toString());
            draft.putBoolean("show_unit", editor.showUnit.isChecked());
            drafts.add(draft);
        }
        outState.putParcelableArrayList(STATE_COUNTERS, drafts);
    }

    @SuppressWarnings("deprecation")
    private void applySystemInsets(View scroll) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            } else {
                int left = insets.getSystemWindowInsetLeft();
                int top = insets.getSystemWindowInsetTop();
                int right = insets.getSystemWindowInsetRight();
                int bottom = insets.getSystemWindowInsetBottom();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    DisplayCutout cutout = insets.getDisplayCutout();
                    if (cutout != null) {
                        left = Math.max(left, cutout.getSafeInsetLeft());
                        top = Math.max(top, cutout.getSafeInsetTop());
                        right = Math.max(right, cutout.getSafeInsetRight());
                        bottom = Math.max(bottom, cutout.getSafeInsetBottom());
                    }
                }
                view.setPadding(left, top, right, bottom);
            }
            return insets;
        });
        scroll.requestApplyInsets();
    }

    private CounterEditor addCounterEditor(SportWidgetProvider.CounterConfig config) {
        return addCounterEditor(config.label, String.valueOf(config.initialValue),
                String.valueOf(config.dailyIncrement), config.unit, config.showUnit);
    }

    private CounterEditor addCounterEditor(
            String label, String initial, String increment, String unit, boolean showUnit) {
        View card = LayoutInflater.from(this).inflate(R.layout.counter_editor, counterContainer, false);
        card.setSaveFromParentEnabled(false);
        CounterEditor editor = new CounterEditor(card);
        editor.label.setText(label);
        editor.initial.setText(initial);
        editor.increment.setText(increment);
        editor.unit.setText(unit);
        editor.unit.setVisibility(showUnit ? View.VISIBLE : View.GONE);
        editor.showUnit.setChecked(showUnit);
        editor.removeButton.setOnClickListener(v -> {
            if (counterEditors.size() <= 1) {
                Toast.makeText(this, R.string.minimum_one_counter, Toast.LENGTH_SHORT).show();
                return;
            }
            counterContainer.removeView(editor.card);
            counterEditors.remove(editor);
            refreshCounterCards();
        });
        editor.showUnit.setOnCheckedChangeListener((button, checked) -> {
            editor.unit.setVisibility(checked ? View.VISIBLE : View.GONE);
            refreshWidgetPreview();
        });
        TextWatcher previewWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable text) {
                refreshWidgetPreview();
            }
        };
        editor.label.addTextChangedListener(previewWatcher);
        editor.initial.addTextChangedListener(previewWatcher);
        editor.increment.addTextChangedListener(previewWatcher);
        editor.unit.addTextChangedListener(previewWatcher);
        counterEditors.add(editor);
        counterContainer.addView(card);
        return editor;
    }

    private void refreshCounterCards() {
        for (int i = 0; i < counterEditors.size(); i++) {
            CounterEditor editor = counterEditors.get(i);
            editor.heading.setText(getString(R.string.counter_number, i + 1));
            editor.removeButton.setVisibility(
                    counterEditors.size() > 1 ? View.VISIBLE : View.GONE);
        }
        counterCount.setText(getString(
                R.string.counter_count_format, counterEditors.size(),
                SportWidgetProvider.MAX_COUNTERS));
        refreshWidgetPreview();
    }

    private void refreshWidgetPreview() {
        if (widgetPreview.getWidth() == 0 || widgetPreview.getHeight() == 0) {
            return;
        }
        List<SportWidgetProvider.CounterConfig> drafts = new ArrayList<>();
        for (int i = 0; i < Math.min(counterEditors.size(), SportWidgetProvider.MAX_COUNTERS); i++) {
            CounterEditor editor = counterEditors.get(i);
            String label = editor.label.getText().toString().trim();
            if (label.isEmpty()) {
                label = getString(R.string.counter_number, i + 1);
            }
            Integer initial = readNonNegative(editor.initial);
            Integer increment = readNonNegative(editor.increment);
            drafts.add(new SportWidgetProvider.CounterConfig(label, initial == null ? 0 : initial,
                    increment == null ? 0 : increment, editor.unit.getText().toString().trim(),
                    editor.showUnit.isChecked()));
        }
        float density = getResources().getDisplayMetrics().density;
        RemoteViews preview = SportWidgetProvider.buildPreview(this,
                widgetPreview.getWidth() / density, widgetPreview.getHeight() / density,
                drafts, startDate);
        widgetPreview.removeAllViews();
        widgetPreview.addView(preview.apply(widgetTheme, widgetPreview));
    }

    private void saveConfiguration() {
        if (counterEditors.size() > SportWidgetProvider.MAX_COUNTERS) {
            showLegacyLimitMessage();
            return;
        }

        List<SportWidgetProvider.CounterConfig> configs = new ArrayList<>();
        for (CounterEditor editor : counterEditors) {
            String label = editor.label.getText().toString().trim();
            if (label.isEmpty()) {
                editor.label.setError(getString(R.string.counter_name_required));
                editor.label.requestFocus();
                return;
            }

            Integer initial = parseNonNegative(editor.initial, R.string.counter_initial_required);
            if (initial == null) {
                return;
            }
            Integer increment = parseNonNegative(
                    editor.increment, R.string.counter_increment_required);
            if (increment == null) {
                return;
            }

            boolean showUnit = editor.showUnit.isChecked();
            String unit = editor.unit.getText().toString().trim();
            if (showUnit && unit.isEmpty()) {
                editor.unit.setError(getString(R.string.unit_required));
                editor.unit.requestFocus();
                return;
            }
            configs.add(new SportWidgetProvider.CounterConfig(
                    label, initial, increment, showUnit ? unit : "", showUnit));
        }

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            SportWidgetProvider.saveDefaults(this, startDate, configs);
            SportWidgetProvider.updateAllWidgets(this);
            Toast.makeText(this, R.string.save, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        SportWidgetProvider.saveWidgetConfig(this, appWidgetId, startDate, configs);
        SportWidgetProvider.updateWidget(this, appWidgetId);
        Intent result = new Intent();
        result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        setResult(RESULT_OK, result);
        finish();
    }

    private void showLegacyLimitMessage() {
        Toast.makeText(this, getString(R.string.legacy_counter_limit, SportWidgetProvider.MAX_COUNTERS),
                Toast.LENGTH_LONG).show();
    }

    private Integer parseNonNegative(EditText field, int errorMessage) {
        Integer value = readNonNegative(field);
        if (value == null) {
            field.setError(getString(errorMessage));
            field.requestFocus();
        }
        return value;
    }

    private static Integer readNonNegative(EditText field) {
        try {
            int value = Integer.parseInt(field.getText().toString().trim());
            if (value >= 0) {
                return value;
            }
        } catch (NumberFormatException ignored) {
        }
        return null;
    }

    private static class CounterEditor {
        private final View card;
        private final TextView heading;
        private final Button removeButton;
        private final EditText label;
        private final EditText initial;
        private final EditText increment;
        private final EditText unit;
        private final Switch showUnit;

        private CounterEditor(View card) {
            this.card = card;
            heading = card.findViewById(R.id.counter_heading);
            removeButton = card.findViewById(R.id.button_remove_counter);
            label = card.findViewById(R.id.input_counter_label);
            initial = card.findViewById(R.id.input_counter_initial);
            increment = card.findViewById(R.id.input_counter_increment);
            unit = card.findViewById(R.id.input_counter_unit);
            showUnit = card.findViewById(R.id.check_counter_unit);
            associateLabel(card, R.id.label_counter_name, label);
            associateLabel(card, R.id.label_counter_initial, initial);
            associateLabel(card, R.id.label_counter_increment, increment);
        }

        private static void associateLabel(View card, int labelId, EditText field) {
            field.setId(View.generateViewId());
            card.findViewById(labelId).setLabelFor(field.getId());
        }
    }
}
