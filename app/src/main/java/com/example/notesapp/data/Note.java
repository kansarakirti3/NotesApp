package com.example.notesapp.data;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "notes")
public class Note {
    
    @PrimaryKey(autoGenerate = true)
    private int id;
    
    private String title;
    private String content;
    private String category;
    private long timestamp;
    private String color;
    private boolean isPinned;
    private boolean isLocked;
    private String pin;

    public Note(String title, String content, String category, long timestamp, String color, boolean isPinned) {
        this.title = title;
        this.content = content;
        this.category = category;
        this.timestamp = timestamp;
        this.color = color;
        this.isPinned = isPinned;
        this.isLocked = false;
        this.pin = "";
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public boolean isPinned() { return isPinned; }
    public void setPinned(boolean pinned) { isPinned = pinned; }
    public boolean isLocked() { return isLocked; }
    public void setLocked(boolean locked) { isLocked = locked; }
    public String getPin() { return pin; }
    public void setPin(String pin) { this.pin = pin; }
}
