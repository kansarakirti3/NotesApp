package com.example.notesapp;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.notesapp.adapter.AllNotesListAdapter;
import com.example.notesapp.data.Note;
import com.example.notesapp.viewmodel.NoteViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AllNotesActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private AllNotesListAdapter adapter;
    private NoteViewModel noteViewModel;
    private List<Note> allNotesList = new ArrayList<>();
    private String currentSearchQuery = "";
    private View tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_all_notes);

        recyclerView = findViewById(R.id.rv_all_notes_list);
        tvEmpty = findViewById(R.id.tv_empty_all_notes);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AllNotesListAdapter();
        recyclerView.setAdapter(adapter);
        com.example.notesapp.utils.Card3DEffectHelper.attach3DScrollEffect(recyclerView);

        ImageView btnBack = findViewById(R.id.btn_back_all_notes);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        ImageView btnMenu = findViewById(R.id.btn_menu_all_notes);
        if (btnMenu != null) {
            btnMenu.setOnClickListener(v -> {
                Toast.makeText(this, "✨ Sorted by Newest first", Toast.LENGTH_SHORT).show();
            });
        }

        ImageView fabAdd = findViewById(R.id.fab_add_all_notes);
        if (fabAdd != null) {
            fabAdd.setOnClickListener(v -> {
                Intent intent = new Intent(AllNotesActivity.this, AddEditNoteActivity.class);
                startActivity(intent);
            });
        }

        EditText etSearch = findViewById(R.id.et_all_notes_search);
        if (etSearch != null) {
            etSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    currentSearchQuery = s.toString().trim();
                    filterAndDisplayNotes(currentSearchQuery);
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        adapter.setOnNoteItemClickListener(note -> openNoteEditor(note));

        noteViewModel = new ViewModelProvider(this).get(NoteViewModel.class);
        noteViewModel.getAllNotes().observe(this, notes -> {
            allNotesList = new ArrayList<>();
            if (notes != null) {
                for (Note n : notes) {
                    if (n != null) {
                        String cat = n.getCategory();
                        if (cat == null || 
                            (!cat.equalsIgnoreCase("Trash") && 
                             !cat.equalsIgnoreCase("Recently deleted"))) {
                            allNotesList.add(n);
                        }
                    }
                }
            }
            filterAndDisplayNotes(currentSearchQuery);
        });
    }

    private void filterAndDisplayNotes(String query) {
        List<Note> filtered = new ArrayList<>();
        if (query == null || query.isEmpty()) {
            filtered.addAll(allNotesList);
        } else {
            String q = query.toLowerCase();
            for (Note n : allNotesList) {
                if ((n.getTitle() != null && n.getTitle().toLowerCase().contains(q)) ||
                    (n.getContent() != null && n.getContent().toLowerCase().contains(q))) {
                    filtered.add(n);
                }
            }
        }

        Collections.sort(filtered, (n1, n2) -> Long.compare(n2.getTimestamp(), n1.getTimestamp()));

        adapter.setNotes(filtered);
        View cardAllNotes = findViewById(R.id.card_all_notes);
        if (tvEmpty != null) {
            boolean isEmpty = filtered.isEmpty();
            tvEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            if (cardAllNotes != null) {
                cardAllNotes.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
            }
        }
    }

    private void openNoteEditor(Note note) {
        Intent intent = new Intent(AllNotesActivity.this, AddEditNoteActivity.class);
        intent.putExtra("note_id", note.getId());
        intent.putExtra("note_title", note.getTitle());
        intent.putExtra("note_content", note.getContent());
        intent.putExtra("note_category", note.getCategory());
        intent.putExtra("note_color", note.getColor());
        intent.putExtra("note_pinned", note.isPinned());
        intent.putExtra("note_locked", note.isLocked());
        intent.putExtra("note_pin", note.getPin());
        startActivity(intent);
    }
}
