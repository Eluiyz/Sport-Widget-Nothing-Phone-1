package com.eluiyz.sportwidget;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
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

    private final List<CounterEditor> counterEditors = new ArrayList<>();
    private LocalDate startDate = LocalDate.now();
    private int appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private LinearLayout counterContainer;
    private TextView counterCount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_config);

        appWidgetId = getIntent().getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED);
        } else {
            SportWidgetProvider.updateAllWidgets(this);
        }

        startDate = SportWidgetProvider.loadLocalDate(this, appWidgetId);
        Button dateButton = findViewById(R.id.button_start_date);
        dateButton.setText(startDate.format(DISPLAY_FORMAT));

        counterContainer = findViewById(R.id.counter_container);
        counterCount = findViewById(R.id.counter_count);
        for (SportWidgetProvider.CounterConfig config
                : SportWidgetProvider.loadCounters(this, appWidgetId)) {
            addCounterEditor(config);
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
    }

    private CounterEditor addCounterEditor(SportWidgetProvider.CounterConfig config) {
        View card = LayoutInflater.from(this).inflate(R.layout.counter_editor, counterContainer, false);
        CounterEditor editor = new CounterEditor(card);
        editor.setConfig(config);
        editor.removeButton.setOnClickListener(v -> {
            if (counterEditors.size() <= 1) {
                Toast.makeText(this, R.string.minimum_one_counter, Toast.LENGTH_SHORT).show();
                return;
            }
            counterContainer.removeView(editor.card);
            counterEditors.remove(editor);
            refreshCounterCards();
        });
        editor.showUnit.setOnCheckedChangeListener(
                (button, checked) -> editor.unit.setEnabled(checked));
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
        String text = field.getText().toString().trim();
        try {
            int value = Integer.parseInt(text);
            if (value >= 0) {
                return value;
            }
        } catch (NumberFormatException ignored) {
        }
        field.setError(getString(errorMessage));
        field.requestFocus();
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
        private final CheckBox showUnit;

        private CounterEditor(View card) {
            this.card = card;
            heading = card.findViewById(R.id.counter_heading);
            removeButton = card.findViewById(R.id.button_remove_counter);
            label = card.findViewById(R.id.input_counter_label);
            initial = card.findViewById(R.id.input_counter_initial);
            increment = card.findViewById(R.id.input_counter_increment);
            unit = card.findViewById(R.id.input_counter_unit);
            showUnit = card.findViewById(R.id.check_counter_unit);
        }

        private void setConfig(SportWidgetProvider.CounterConfig config) {
            label.setText(config.label);
            initial.setText(String.valueOf(config.initialValue));
            increment.setText(String.valueOf(config.dailyIncrement));
            unit.setText(config.unit);
            showUnit.setChecked(config.showUnit);
            unit.setEnabled(config.showUnit);
        }
    }
}
