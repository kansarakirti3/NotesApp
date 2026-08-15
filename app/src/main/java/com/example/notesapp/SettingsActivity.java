package com.example.notesapp;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Dialog;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.example.notesapp.data.Note;
import com.example.notesapp.data.NoteDatabase;
import com.example.notesapp.data.Todo;
import com.example.notesapp.utils.ReminderReceiver;
import com.example.notesapp.viewmodel.NoteViewModel;
import com.example.notesapp.viewmodel.TodoViewModel;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.List;

public class SettingsActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 101;
    private static final int BACKUP_CREATE_FILE_REQUEST_CODE = 2001;
    private static final int RESTORE_OPEN_FILE_REQUEST_CODE = 2002;

    private SharedPreferences prefs;
    private SwitchCompat switchAppLock;
    private SwitchCompat switchReminders;
    private TextView tvReminderTime;

    private NoteViewModel noteViewModel;
    private TodoViewModel todoViewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        noteViewModel = new ViewModelProvider(this).get(NoteViewModel.class);
        todoViewModel = new ViewModelProvider(this).get(TodoViewModel.class);
        prefs = getSharedPreferences("settings", MODE_PRIVATE);

        MaterialToolbar toolbar = findViewById(R.id.toolbar_settings);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        // 2. App Lock
        switchAppLock = findViewById(R.id.switch_app_lock);
        boolean isAppLock = prefs.getBoolean("app_lock_enabled", false);
        switchAppLock.setChecked(isAppLock);
        switchAppLock.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                // If enabling, ensure a PIN is set
                String existingPin = prefs.getString("master_pin", "");
                if (existingPin.isEmpty()) {
                    // Force user to setup PIN first
                    switchAppLock.setChecked(false);
                    showPinSetupSequence();
                } else {
                    prefs.edit().putBoolean("app_lock_enabled", true).apply();
                    Toast.makeText(this, "App lock enabled!", Toast.LENGTH_SHORT).show();
                }
            } else {
                prefs.edit()
                        .putBoolean("app_lock_enabled", false)
                        .remove("master_pin")
                        .apply();
                Toast.makeText(this, "App lock disabled & PIN reset", Toast.LENGTH_SHORT).show();
            }
        });

        // Change PIN
        findViewById(R.id.row_change_pin).setOnClickListener(v -> {
            String existingPin = prefs.getString("master_pin", "");
            if (!prefs.getBoolean("app_lock_enabled", false) || existingPin.isEmpty()) {
                Toast.makeText(this, "Please enable App Lock first", Toast.LENGTH_SHORT).show();
                return;
            }
            showPinKeypadDialog("VERIFY_CURRENT", existingPin, "");
        });

        // 3. Reminders
        switchReminders = findViewById(R.id.switch_reminders);
        tvReminderTime = findViewById(R.id.tv_reminder_time);
        boolean isReminders = prefs.getBoolean("reminders_enabled", false);
        switchReminders.setChecked(isReminders);
        updateReminderSubtitle();

        switchReminders.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) 
                            != PackageManager.PERMISSION_GRANTED) {
                        ActivityCompat.requestPermissions(this, 
                                new String[]{Manifest.permission.POST_NOTIFICATIONS}, PERMISSION_REQUEST_CODE);
                        switchReminders.setChecked(false);
                        return;
                    }
                }
                showTimePickerDialog();
            } else {
                cancelReminderAlarm();
                prefs.edit().putBoolean("reminders_enabled", false).apply();
                updateReminderSubtitle();
                Toast.makeText(this, "Reminders disabled", Toast.LENGTH_SHORT).show();
            }
        });

        View rowReminders = findViewById(R.id.row_reminders);
        rowReminders.setOnClickListener(v -> {
            if (switchReminders.isChecked()) {
                showTimePickerDialog();
            } else {
                switchReminders.setChecked(true);
            }
        });

        // 4. Data Management: Backup & Restore
        findViewById(R.id.row_backup).setOnClickListener(v -> triggerBackupFilePicker());
        findViewById(R.id.row_restore).setOnClickListener(v -> triggerRestoreFilePicker());

        // 5. Cleanup Actions
        findViewById(R.id.row_delete_all_notes).setOnClickListener(v -> confirmDeleteAllNotes());
        findViewById(R.id.row_delete_all_todos).setOnClickListener(v -> confirmDeleteAllTodos());

        // 6. Privacy & Permissions: Location Permission
        View rowLocationPermission = findViewById(R.id.row_location_permission_settings);
        if (rowLocationPermission != null) {
            rowLocationPermission.setOnClickListener(v -> {
                Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            });
        }

        // 7. About App
        View rowAbout = findViewById(R.id.row_about);
        if (rowAbout != null) {
            rowAbout.setOnClickListener(v -> {
                Intent intent = new Intent(this, AboutActivity.class);
                startActivity(intent);
            });
        }
    }

    private void showTimePickerDialog() {
        int defaultHour = prefs.getInt("reminders_hour", 20);
        int defaultMinute = prefs.getInt("reminders_minute", 0);

        TimePickerDialog timePickerDialog = new TimePickerDialog(this, (view, hourOfDay, minute) -> {
            prefs.edit()
                    .putBoolean("reminders_enabled", true)
                    .putInt("reminders_hour", hourOfDay)
                    .putInt("reminders_minute", minute)
                    .apply();
            scheduleReminderAlarm(hourOfDay, minute);
            updateReminderSubtitle();
            switchReminders.setChecked(true);
            Toast.makeText(this, "Daily reminder scheduled!", Toast.LENGTH_SHORT).show();
        }, defaultHour, defaultMinute, false);

        timePickerDialog.setOnCancelListener(dialog -> switchReminders.setChecked(prefs.getBoolean("reminders_enabled", false)));
        timePickerDialog.show();
    }

    private void scheduleReminderAlarm(int hour, int minute) {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, ReminderReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pendingIntent = PendingIntent.getBroadcast(this, 1001, intent, flags);

        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
            calendar.add(Calendar.DATE, 1);
        }

        if (alarmManager != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(), pendingIntent);
                } else {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(), pendingIntent);
                    } else {
                        alarmManager.setExact(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(), pendingIntent);
                    }
                }
            } catch (SecurityException e) {
                // Fallback if permission is missing (e.g. revoked)
                alarmManager.set(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(), pendingIntent);
            }
        }
    }

    private void cancelReminderAlarm() {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, ReminderReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pendingIntent = PendingIntent.getBroadcast(this, 1001, intent, flags);
        if (alarmManager != null) {
            alarmManager.cancel(pendingIntent);
        }
    }

    private void updateReminderSubtitle() {
        boolean enabled = prefs.getBoolean("reminders_enabled", false);
        if (enabled) {
            int hour = prefs.getInt("reminders_hour", 20);
            int minute = prefs.getInt("reminders_minute", 0);
            String formatTime = String.format("%02d:%02d %s", 
                    (hour == 0 || hour == 12) ? 12 : hour % 12, 
                    minute, 
                    hour >= 12 ? "PM" : "AM");
            tvReminderTime.setText("Scheduled daily at " + formatTime);
        } else {
            tvReminderTime.setText("Receive a daily reminder to write notes");
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                showTimePickerDialog();
            } else {
                Toast.makeText(this, "Notification permission is required for reminders!", Toast.LENGTH_LONG).show();
                switchReminders.setChecked(false);
            }
        }
    }

    // PIN Setup & Keypad UI re-use
    private void showPinSetupSequence() {
        showPinKeypadDialog("SETUP_NEW", "", "");
    }

    private void showPinKeypadDialog(final String mode, final String targetOrTempPin, final String originalNewPin) {
        Dialog dialog = new Dialog(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_unlock_note, null);
        dialog.setContentView(dialogView);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        TextView tvTitle = dialogView.findViewById(R.id.tv_pin_title);
        TextView tvSubtitle = dialogView.findViewById(R.id.tv_pin_subtitle);
        TextView dot1 = dialogView.findViewById(R.id.unlock_dot_1);
        TextView dot2 = dialogView.findViewById(R.id.unlock_dot_2);
        TextView dot3 = dialogView.findViewById(R.id.unlock_dot_3);
        TextView dot4 = dialogView.findViewById(R.id.unlock_dot_4);
        TextView tvError = dialogView.findViewById(R.id.tv_unlock_error);
        TextView btnCancel = dialogView.findViewById(R.id.btn_cancel_unlock);

        // Customize labels based on state mode
        if (mode.equals("VERIFY_CURRENT")) {
            tvTitle.setText("Verify Current PIN");
            tvSubtitle.setText("Enter your current 4-digit security PIN");
        } else if (mode.equals("SETUP_NEW") || mode.equals("ENTER_NEW")) {
            tvTitle.setText("Enter New PIN");
            tvSubtitle.setText("Choose a new 4-digit security PIN");
        } else if (mode.equals("CONFIRM_NEW")) {
            tvTitle.setText("Confirm New PIN");
            tvSubtitle.setText("Re-enter the new 4-digit PIN to confirm");
        }

        final StringBuilder pinBuffer = new StringBuilder();

        Runnable updateDots = () -> {
            int len = pinBuffer.length();
            if (dot1 != null) {
                dot1.setText(len >= 1 ? "•" : "");
                dot1.setBackgroundResource(len == 0 ? R.drawable.bg_pin_box_selected : (len >= 1 ? R.drawable.bg_pin_box_selected : R.drawable.bg_pin_box_unselected));
            }
            if (dot2 != null) {
                dot2.setText(len >= 2 ? "•" : "");
                dot2.setBackgroundResource(len == 1 ? R.drawable.bg_pin_box_selected : (len >= 2 ? R.drawable.bg_pin_box_selected : R.drawable.bg_pin_box_unselected));
            }
            if (dot3 != null) {
                dot3.setText(len >= 3 ? "•" : "");
                dot3.setBackgroundResource(len == 2 ? R.drawable.bg_pin_box_selected : (len >= 3 ? R.drawable.bg_pin_box_selected : R.drawable.bg_pin_box_unselected));
            }
            if (dot4 != null) {
                dot4.setText(len >= 4 ? "•" : "");
                dot4.setBackgroundResource(len == 3 ? R.drawable.bg_pin_box_selected : (len >= 4 ? R.drawable.bg_pin_box_selected : R.drawable.bg_pin_box_unselected));
            }

            if (tvError != null) tvError.setVisibility(View.GONE);

            if (len == 4) {
                String inputPin = pinBuffer.toString();
                if (mode.equals("VERIFY_CURRENT")) {
                    if (inputPin.equals(targetOrTempPin)) {
                        dialog.dismiss();
                        showPinKeypadDialog("ENTER_NEW", "", "");
                    } else {
                        tvError.setText("Incorrect current PIN. Try again.");
                        tvError.setVisibility(View.VISIBLE);
                        clearDots(pinBuffer, dot1, dot2, dot3, dot4);
                    }
                } else if (mode.equals("SETUP_NEW") || mode.equals("ENTER_NEW")) {
                    dialog.dismiss();
                    showPinKeypadDialog("CONFIRM_NEW", "", inputPin);
                } else if (mode.equals("CONFIRM_NEW")) {
                    if (inputPin.equals(originalNewPin)) {
                        dialog.dismiss();
                        prefs.edit().putString("master_pin", inputPin).apply();
                        if (mode.equals("SETUP_NEW") || !prefs.getBoolean("app_lock_enabled", false)) {
                            prefs.edit().putBoolean("app_lock_enabled", true).apply();
                            switchAppLock.setChecked(true);
                        }
                        Toast.makeText(this, "PIN updated successfully!", Toast.LENGTH_SHORT).show();
                    } else {
                        tvError.setText("PINs do not match. Restarting setup.");
                        tvError.setVisibility(View.VISIBLE);
                        clearDots(pinBuffer, dot1, dot2, dot3, dot4);
                        if (dot1 != null) {
                            dot1.postDelayed(() -> {
                                dialog.dismiss();
                                showPinKeypadDialog(originalNewPin.isEmpty() ? "SETUP_NEW" : "ENTER_NEW", "", "");
                            }, 1000);
                        }
                    }
                }
            }
        };

        int[] keyIds = {
            R.id.key_0, R.id.key_1, R.id.key_2, R.id.key_3, R.id.key_4,
            R.id.key_5, R.id.key_6, R.id.key_7, R.id.key_8, R.id.key_9
        };

        for (int i = 0; i <= 9; i++) {
            final String numStr = String.valueOf(i);
            View keyView = dialogView.findViewById(keyIds[i]);
            if (keyView != null) {
                keyView.setOnClickListener(v -> {
                    if (pinBuffer.length() < 4) {
                        pinBuffer.append(numStr);
                        updateDots.run();
                    }
                });
            }
        }

        View keyBackspace = dialogView.findViewById(R.id.key_backspace);
        if (keyBackspace != null) {
            keyBackspace.setOnClickListener(v -> {
                if (pinBuffer.length() > 0) {
                    pinBuffer.deleteCharAt(pinBuffer.length() - 1);
                    updateDots.run();
                }
            });
        }

        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> {
                dialog.dismiss();
                if (mode.equals("SETUP_NEW")) {
                    switchAppLock.setChecked(false);
                }
            });
        }

        dialog.show();
    }

    private void clearDots(StringBuilder pinBuffer, TextView d1, TextView d2, TextView d3, TextView d4) {
        pinBuffer.setLength(0);
        if (d1 != null) { d1.setText(""); d1.setBackgroundResource(R.drawable.bg_pin_box_selected); }
        if (d2 != null) { d2.setText(""); d2.setBackgroundResource(R.drawable.bg_pin_box_unselected); }
        if (d3 != null) { d3.setText(""); d3.setBackgroundResource(R.drawable.bg_pin_box_unselected); }
        if (d4 != null) { d4.setText(""); d4.setBackgroundResource(R.drawable.bg_pin_box_unselected); }
    }

    // 4. SAF Backup & Restore Triggering
    private void triggerBackupFilePicker() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "notes_backup.json");
        startActivityForResult(intent, BACKUP_CREATE_FILE_REQUEST_CODE);
    }

    private void triggerRestoreFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*"); // Using wildcard to make sure json is selectable on all file managers
        startActivityForResult(intent, RESTORE_OPEN_FILE_REQUEST_CODE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            if (requestCode == BACKUP_CREATE_FILE_REQUEST_CODE) {
                performBackup(uri);
            } else if (requestCode == RESTORE_OPEN_FILE_REQUEST_CODE) {
                performRestore(uri);
            }
        }
    }

    private void performBackup(Uri uri) {
        NoteDatabase.databaseWriteExecutor.execute(() -> {
            try {
                List<Note> notes = NoteDatabase.getInstance(this).noteDao().getAllNotesList();
                List<Todo> todos = NoteDatabase.getInstance(this).todoDao().getAllTodosList();

                JSONObject backupObject = new JSONObject();

                JSONArray notesArray = new JSONArray();
                for (Note note : notes) {
                    JSONObject noteJson = new JSONObject();
                    noteJson.put("title", note.getTitle());
                    noteJson.put("content", note.getContent());
                    noteJson.put("category", note.getCategory());
                    noteJson.put("timestamp", note.getTimestamp());
                    noteJson.put("color", note.getColor());
                    noteJson.put("isPinned", note.isPinned());
                    noteJson.put("isLocked", note.isLocked());
                    noteJson.put("pin", note.getPin());
                    notesArray.put(noteJson);
                }
                backupObject.put("notes", notesArray);

                JSONArray todosArray = new JSONArray();
                for (Todo todo : todos) {
                    JSONObject todoJson = new JSONObject();
                    todoJson.put("title", todo.getTitle());
                    todoJson.put("isCompleted", todo.isCompleted());
                    todoJson.put("isDeleted", todo.isDeleted());
                    todosArray.put(todoJson);
                }
                backupObject.put("todos", todosArray);

                OutputStream outputStream = getContentResolver().openOutputStream(uri);
                if (outputStream != null) {
                    outputStream.write(backupObject.toString(4).getBytes(StandardCharsets.UTF_8));
                    outputStream.close();
                    runOnUiThread(() -> Toast.makeText(this, "Backup saved successfully!", Toast.LENGTH_SHORT).show());
                }
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "Backup failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void performRestore(Uri uri) {
        NoteDatabase.databaseWriteExecutor.execute(() -> {
            try {
                InputStream inputStream = getContentResolver().openInputStream(uri);
                if (inputStream != null) {
                    int size = inputStream.available();
                    byte[] buffer = new byte[size];
                    inputStream.read(buffer);
                    inputStream.close();

                    String jsonStr = new String(buffer, StandardCharsets.UTF_8);
                    JSONObject backupObject = new JSONObject(jsonStr);

                    JSONArray notesArray = backupObject.optJSONArray("notes");
                    if (notesArray != null) {
                        for (int i = 0; i < notesArray.length(); i++) {
                            JSONObject noteJson = notesArray.getJSONObject(i);
                            Note note = new Note(
                                    noteJson.optString("title"),
                                    noteJson.optString("content"),
                                    noteJson.optString("category"),
                                    noteJson.optLong("timestamp"),
                                    noteJson.optString("color"),
                                    noteJson.optBoolean("isPinned")
                            );
                            note.setLocked(noteJson.optBoolean("isLocked"));
                            note.setPin(noteJson.optString("pin"));
                            NoteDatabase.getInstance(this).noteDao().insert(note);
                        }
                    }

                    JSONArray todosArray = backupObject.optJSONArray("todos");
                    if (todosArray != null) {
                        for (int i = 0; i < todosArray.length(); i++) {
                            JSONObject todoJson = todosArray.getJSONObject(i);
                            Todo todo = new Todo(
                                    todoJson.optString("title"),
                                    todoJson.optBoolean("isCompleted")
                            );
                            todo.setDeleted(todoJson.optBoolean("isDeleted", false));
                            NoteDatabase.getInstance(this).todoDao().insert(todo);
                        }
                    }

                    runOnUiThread(() -> Toast.makeText(this, "Data restored successfully!", Toast.LENGTH_SHORT).show());
                }
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "Restore failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }

    // 5. Cleanup Actions
    private void confirmDeleteAllNotes() {
        NoteDatabase.databaseWriteExecutor.execute(() -> {
            final List<Note> notes = NoteDatabase.getInstance(this).noteDao().getAllNotesList();
            if (notes == null || notes.isEmpty()) {
                runOnUiThread(() -> Toast.makeText(this, "No notes to delete", Toast.LENGTH_SHORT).show());
                return;
            }

            runOnUiThread(() -> {
                new MaterialAlertDialogBuilder(this, R.style.DarkAlertDialogTheme)
                        .setTitle("Delete Notes?")
                        .setMessage("Are you sure you want to delete notes? You will be able to select which notes to delete in the next screen.")
                        .setNegativeButton("CANCEL", null)
                        .setPositiveButton("CONTINUE", (dialog, which) -> {
                            showNotesChecklistToDelete(notes);
                        })
                        .show();
            });
        });
    }

    private void showNotesChecklistToDelete(List<Note> notes) {
        CharSequence[] items = new CharSequence[notes.size()];
        boolean[] checkedItems = new boolean[notes.size()];
        for (int i = 0; i < notes.size(); i++) {
            Note note = notes.get(i);
            String title = note.getTitle();
            items[i] = ((title == null || title.isEmpty()) ? "Untitled Note" : title);
            checkedItems[i] = true;
        }

        new MaterialAlertDialogBuilder(this, R.style.DarkAlertDialogTheme)
                .setTitle("Select Notes to Delete")
                .setMultiChoiceItems(items, checkedItems, (dialog, which, isChecked) -> {
                    checkedItems[which] = isChecked;
                })
                .setPositiveButton("DELETE SELECTED", (dialog, which) -> {
                    NoteDatabase.databaseWriteExecutor.execute(() -> {
                        int deletedCount = 0;
                        for (int i = 0; i < checkedItems.length; i++) {
                            if (checkedItems[i]) {
                                Note note = notes.get(i);
                                NoteDatabase.getInstance(this).noteDao().delete(note);
                                deletedCount++;
                            }
                        }
                        final int count = deletedCount;
                        runOnUiThread(() -> {
                            Toast.makeText(this, count == 1 ? "1 note deleted." : count + " notes deleted.", Toast.LENGTH_SHORT).show();
                        });
                    });
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    private void confirmDeleteAllTodos() {
        NoteDatabase.databaseWriteExecutor.execute(() -> {
            final List<Todo> todos = NoteDatabase.getInstance(this).todoDao().getAllTodosList();
            if (todos == null || todos.isEmpty()) {
                runOnUiThread(() -> Toast.makeText(this, "No to-dos found to delete", Toast.LENGTH_SHORT).show());
                return;
            }

            runOnUiThread(() -> {
                new MaterialAlertDialogBuilder(this, R.style.DarkAlertDialogTheme)
                        .setTitle("Delete All To-Dos?")
                        .setMessage("Are you sure you want to delete to-dos? You can choose which to-dos to remove on the next screen.")
                        .setNegativeButton("CANCEL", null)
                        .setPositiveButton("CONTINUE", (dialog, which) -> {
                            showTodosChecklistToDelete(todos);
                        })
                        .show();
            });
        });
    }

    private void showTodosChecklistToDelete(List<Todo> todos) {
        CharSequence[] items = new CharSequence[todos.size()];
        boolean[] checkedItems = new boolean[todos.size()];
        for (int i = 0; i < todos.size(); i++) {
            String title = todos.get(i).getTitle();
            String label = (title == null || title.isEmpty()) ? "Untitled To-Do" : title;
            if (todos.get(i).isDeleted()) {
                label += " (Deleted from list)";
            }
            items[i] = label;
            checkedItems[i] = true;
        }

        new MaterialAlertDialogBuilder(this, R.style.DarkAlertDialogTheme)
                .setTitle("Select To-Dos to Delete")
                .setMultiChoiceItems(items, checkedItems, (dialog, which, isChecked) -> {
                    checkedItems[which] = isChecked;
                })
                .setPositiveButton("DELETE SELECTED", (dialog, which) -> {
                    NoteDatabase.databaseWriteExecutor.execute(() -> {
                        int deletedCount = 0;
                        for (int i = 0; i < checkedItems.length; i++) {
                            if (checkedItems[i]) {
                                NoteDatabase.getInstance(this).todoDao().delete(todos.get(i));
                                deletedCount++;
                            }
                        }
                        final int count = deletedCount;
                        runOnUiThread(() -> Toast.makeText(this, count == 1 ? "1 to-do deleted." : count + " to-dos deleted.", Toast.LENGTH_SHORT).show());
                    });
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }


}
