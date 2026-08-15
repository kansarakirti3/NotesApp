package com.example.notesapp.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

import com.example.notesapp.AddEditNoteActivity;
import com.example.notesapp.R;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

public class NoteWidgetProvider extends AppWidgetProvider {

    private static final String PREFS_NAME = "WidgetPrefs";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId);
        }
    }

    public static void updateAppWidget(Context context, AppWidgetManager appWidgetManager, int appWidgetId) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        // If this widget ID hasn't been mapped to a note yet (e.g. freshly pinned widget), map it to the latest pinned note
        if (!prefs.contains("widget_" + appWidgetId + "_title") && prefs.contains("latest_note_title")) {
            SharedPreferences.Editor editor = prefs.edit();
            editor.putInt("widget_" + appWidgetId + "_id", prefs.getInt("latest_note_id", -1));
            editor.putString("widget_" + appWidgetId + "_title", prefs.getString("latest_note_title", "Note"));
            editor.putString("widget_" + appWidgetId + "_content", prefs.getString("latest_note_content", ""));
            editor.putString("widget_" + appWidgetId + "_date", prefs.getString("latest_note_date", SimpleDateFormat.getDateInstance().format(new Date())));
            editor.putString("widget_" + appWidgetId + "_category", prefs.getString("latest_note_category", "Default notebook"));
            editor.putString("widget_" + appWidgetId + "_color", prefs.getString("latest_note_color", "#2C2C2C"));
            editor.putBoolean("widget_" + appWidgetId + "_pinned", prefs.getBoolean("latest_note_pinned", false));
            editor.apply();
        }

        int noteId = prefs.getInt("widget_" + appWidgetId + "_id", -1);
        String title = prefs.getString("widget_" + appWidgetId + "_title", "Untitled Note");
        String content = prefs.getString("widget_" + appWidgetId + "_content", "");
        String dateStr = prefs.getString("widget_" + appWidgetId + "_date", new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date()));
        String category = prefs.getString("widget_" + appWidgetId + "_category", "Default notebook");
        String color = prefs.getString("widget_" + appWidgetId + "_color", "#2C2C2C");
        boolean isPinned = prefs.getBoolean("widget_" + appWidgetId + "_pinned", false);

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_note);

        views.setTextViewText(R.id.tv_widget_date, dateStr);

        Intent serviceIntent = new Intent(context, NoteWidgetService.class);
        serviceIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        serviceIntent.setData(android.net.Uri.parse(serviceIntent.toUri(Intent.URI_INTENT_SCHEME)));
        views.setRemoteAdapter(R.id.lv_widget_content, serviceIntent);

        Intent intent = new Intent(context, AddEditNoteActivity.class);
        intent.setAction(Intent.ACTION_VIEW);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (noteId != -1) {
            intent.putExtra("note_id", noteId);
        }
        intent.putExtra("note_title", title);
        intent.putExtra("note_content", content);
        intent.putExtra("note_category", category);
        intent.putExtra("note_color", color);
        intent.putExtra("note_pinned", isPinned);
        intent.setData(android.net.Uri.parse("note_widget://" + appWidgetId));

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pendingIntent = PendingIntent.getActivity(context, appWidgetId, intent, flags);
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent);

        int mutFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            mutFlags |= PendingIntent.FLAG_MUTABLE;
        }
        PendingIntent clickTemplate = PendingIntent.getActivity(context, appWidgetId, intent, mutFlags);
        views.setPendingIntentTemplate(R.id.lv_widget_content, clickTemplate);

        appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.lv_widget_content);
        appWidgetManager.updateAppWidget(appWidgetId, views);
    }

    public static void updateAllWidgets(Context context) {
        AppWidgetManager appWidgetManager = AppWidgetManager.getInstance(context);
        ComponentName componentName = new ComponentName(context, NoteWidgetProvider.class);
        int[] appWidgetIds = appWidgetManager.getAppWidgetIds(componentName);
        for (int appWidgetId : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId);
        }
    }

    public static void updateNoteInWidgets(Context context, int noteId, String newTitle, String newContent, String newDate) {
        if (noteId == -1) return;
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        boolean updated = false;
        Map<String, ?> allEntries = prefs.getAll();
        for (Map.Entry<String, ?> entry : allEntries.entrySet()) {
            if (entry.getKey().endsWith("_id")) {
                if (entry.getValue() instanceof Integer && ((Integer) entry.getValue()) == noteId) {
                    String prefix = entry.getKey().substring(0, entry.getKey().length() - 3); // removes "_id"
                    editor.putString(prefix + "_title", newTitle);
                    editor.putString(prefix + "_content", newContent);
                    editor.putString(prefix + "_date", newDate);
                    updated = true;
                }
            }
        }
        if (updated) {
            editor.apply();
            updateAllWidgets(context);
        }
    }
}
