package com.example.notesapp.ui;

import android.app.Application;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.example.notesapp.data.Note;
import com.example.notesapp.data.NoteRepository;

import java.util.List;
import java.util.Objects;

public class NoteViewModel extends AndroidViewModel {

    private final NoteRepository repository;

    private final MutableLiveData<String> searchQuery = new MutableLiveData<>("");
    private final MutableLiveData<String> categoryFilter = new MutableLiveData<>("All");

    private final MediatorLiveData<List<Note>> notes = new MediatorLiveData<>();

    public NoteViewModel(Application application) {
        super(application);
        repository = new NoteRepository(application);

        notes.addSource(searchQuery, query -> updateNotesList());
        notes.addSource(categoryFilter, category -> updateNotesList());
        
        // Initial load
        updateNotesList();
    }

    private LiveData<List<Note>> currentSource;

    private void updateNotesList() {
        String query = searchQuery.getValue();
        String category = categoryFilter.getValue();

        if (currentSource != null) {
            notes.removeSource(currentSource);
        }

        if (query != null && !query.trim().isEmpty()) {
            currentSource = repository.searchNotes(query);
        } else if (category != null && !category.equals("All")) {
            currentSource = repository.getNotesByCategory(category);
        } else {
            currentSource = repository.getAllNotes();
        }

        notes.addSource(currentSource, notes::setValue);
    }

    public LiveData<List<Note>> getNotes() {
        return notes;
    }

    public void setSearchQuery(String query) {
        if (!Objects.equals(searchQuery.getValue(), query)) {
            searchQuery.setValue(query);
        }
    }

    public void setCategoryFilter(String category) {
        if (!Objects.equals(categoryFilter.getValue(), category)) {
            categoryFilter.setValue(category);
        }
    }

    public void insert(Note note) {
        repository.insert(note);
    }

    public void update(Note note) {
        repository.update(note);
    }

    public void delete(Note note) {
        repository.delete(note);
    }
}
