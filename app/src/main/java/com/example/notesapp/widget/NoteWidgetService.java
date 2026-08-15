package com.example.notesapp.widget;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import com.example.notesapp.R;

public class NoteWidgetService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new NoteWidgetFactory(this.getApplicationContext(), intent);
    }
}

class NoteWidgetFactory implements RemoteViewsService.RemoteViewsFactory {
    private Context context;
    private int appWidgetId;
    private String contentText = "";

    public NoteWidgetFactory(Context context, Intent intent) {
        this.context = context;
        this.appWidgetId = intent.getIntExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID);
    }

    @Override
    public void onCreate() {
        updateData();
    }

    @Override
    public void onDataSetChanged() {
        updateData();
    }

    private void updateData() {
        SharedPreferences prefs = context.getSharedPreferences("WidgetPrefs", Context.MODE_PRIVATE);
        String title = prefs.getString("widget_" + appWidgetId + "_title", "Untitled Note");
        String content = prefs.getString("widget_" + appWidgetId + "_content", "");
        
        if (!content.trim().isEmpty()) {
            if ("Untitled Note".equalsIgnoreCase(title) || title.trim().isEmpty()) {
                contentText = content;
            } else {
                contentText = title + "\n\n" + content;
            }
        } else {
            contentText = title;
        }
    }

    @Override
    public void onDestroy() {
    }

    @Override
    public int getCount() {
        return 1;
    }

    @Override
    public RemoteViews getViewAt(int position) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_note_list_item);
        views.setTextViewText(R.id.tv_widget_list_content, contentText);
        
        android.content.Intent fillInIntent = new android.content.Intent();
        views.setOnClickFillInIntent(R.id.tv_widget_list_content, fillInIntent);
        
        return views;
    }

    @Override
    public RemoteViews getLoadingView() {
        return null;
    }

    @Override
    public int getViewTypeCount() {
        return 1;
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public boolean hasStableIds() {
        return true;
    }
}
