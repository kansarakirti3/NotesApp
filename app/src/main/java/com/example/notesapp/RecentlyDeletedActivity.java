package com.example.notesapp;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.notesapp.adapter.NoteAdapter;
import com.example.notesapp.data.Note;
import com.example.notesapp.viewmodel.NoteViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RecentlyDeletedActivity extends AppCompatActivity {

    private NoteViewModel noteViewModel;
    private NoteAdapter adapter;
    private RecyclerView recyclerView;
    private View normalToolbar, selectionToolbar;
    private View bottomBarNormal, bottomBarSelection;
    private View layoutEmptyTrash;
    private TextView tvSelectedCount, btnSelectAll;
    private List<Note> deletedNotes = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recently_deleted);

        normalToolbar = findViewById(R.id.normal_toolbar);
        selectionToolbar = findViewById(R.id.selection_toolbar);
        bottomBarNormal = findViewById(R.id.bottom_bar_normal);
        bottomBarSelection = findViewById(R.id.bottom_bar_selection);
        layoutEmptyTrash = findViewById(R.id.layout_empty_trash);
        tvSelectedCount = findViewById(R.id.tv_selected_count);
        btnSelectAll = findViewById(R.id.btn_select_all);
        recyclerView = findViewById(R.id.recycler_view_deleted_notes);

        recyclerView.setLayoutManager(new GridLayoutManager(this, 2));
        adapter = new NoteAdapter();
        recyclerView.setAdapter(adapter);

        noteViewModel = new ViewModelProvider(this).get(NoteViewModel.class);

        // Back button
        View btnBack = findViewById(R.id.btn_back);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        // Normal Delete All Button
        View btnDeleteAll = findViewById(R.id.btn_delete_all);
        if (btnDeleteAll != null) {
            btnDeleteAll.setOnClickListener(v -> showDeleteAllConfirmation());
        }

        // Selection Cancel
        View btnCancelSel = findViewById(R.id.btn_cancel_selection);
        if (btnCancelSel != null) {
            btnCancelSel.setOnClickListener(v -> adapter.endSelectionMode());
        }

        // Selection Select All
        if (btnSelectAll != null) {
            btnSelectAll.setOnClickListener(v -> {
                if (adapter.areAllSelected()) {
                    adapter.deselectAll();
                    btnSelectAll.setText("Select All");
                } else {
                    adapter.selectAll();
                    btnSelectAll.setText("Deselect All");
                }
                updateSelectionHeader();
            });
        }

        // Restore button
        View btnRestore = findViewById(R.id.btn_restore);
        if (btnRestore != null) {
            btnRestore.setOnClickListener(v -> showRestoreConfirmation());
        }

        // Delete Permanently button
        View btnDeletePerm = findViewById(R.id.btn_delete_permanently);
        if (btnDeletePerm != null) {
            btnDeletePerm.setOnClickListener(v -> showDeletePermanentlyConfirmation());
        }

        adapter.setOnNoteSelectionListener(new NoteAdapter.OnNoteSelectionListener() {
            @Override
            public void onSelectionModeStarted() {
                normalToolbar.setVisibility(View.GONE);
                bottomBarNormal.setVisibility(View.GONE);
                selectionToolbar.setVisibility(View.VISIBLE);
                bottomBarSelection.setVisibility(View.VISIBLE);
                updateSelectionHeader();
            }

            @Override
            public void onSelectionChanged(int count) {
                updateSelectionHeader();
            }

            @Override
            public void onSelectionModeEnded() {
                selectionToolbar.setVisibility(View.GONE);
                bottomBarSelection.setVisibility(View.GONE);
                normalToolbar.setVisibility(View.VISIBLE);
                bottomBarNormal.setVisibility(deletedNotes.isEmpty() ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onNoteClicked(Note note) {
                Toast.makeText(RecentlyDeletedActivity.this, "Please restore note to open and edit", Toast.LENGTH_SHORT).show();
            }
        });

        noteViewModel.getAllNotes().observe(this, notes -> {
            deletedNotes.clear();
            if (notes != null) {
                for (Note n : notes) {
                    if (n != null && isNoteInTrash(n)) {
                        deletedNotes.add(n);
                    }
                }
            }
            Collections.sort(deletedNotes, (n1, n2) -> Long.compare(n2.getTimestamp(), n1.getTimestamp()));
            adapter.setNotes(deletedNotes);

            if (deletedNotes.isEmpty()) {
                layoutEmptyTrash.setVisibility(View.VISIBLE);
                bottomBarNormal.setVisibility(View.GONE);
            } else {
                layoutEmptyTrash.setVisibility(View.GONE);
                if (selectionToolbar.getVisibility() != View.VISIBLE) {
                    bottomBarNormal.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private boolean isNoteInTrash(Note n) {
        if (n == null || n.getCategory() == null) return false;
        String cat = n.getCategory();
        return cat.equalsIgnoreCase("Trash") || cat.equalsIgnoreCase("Recently deleted") || cat.startsWith("Trash_Folder_");
    }

    private void updateSelectionHeader() {
        int count = adapter.getSelectedNotes().size();
        if (tvSelectedCount != null) {
            tvSelectedCount.setText(count == 0 ? "0 Selected" : count == 1 ? "1 Selected" : count + " Selected");
        }
        if (btnSelectAll != null) {
            btnSelectAll.setText(adapter.areAllSelected() ? "Deselect All" : "Select All");
        }
    }

    private void showRestoreConfirmation() {
        List<Note> selected = adapter.getSelectedNotes();
        if (selected.isEmpty()) {
            Toast.makeText(this, "No notes selected", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this, R.style.DarkAlertDialogTheme)
                .setTitle(selected.size() == 1 ? "Restore this note?" : "Restore selected notes?")
                .setMessage(selected.size() == 1 ? "Restored note will appear on your home screen." : "Restored notes will appear on your home screen.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restore", (dialog, which) -> {
                    for (Note n : selected) {
                        n.setCategory("Default notebook");
                        noteViewModel.update(n);
                    }
                    Toast.makeText(this, selected.size() == 1 ? "1 note restored to Home Screen" : selected.size() + " notes restored to Home Screen", Toast.LENGTH_SHORT).show();
                    adapter.endSelectionMode();
                })
                .show();
    }

    private void showDeletePermanentlyConfirmation() {
        List<Note> selected = adapter.getSelectedNotes();
        if (selected.isEmpty()) {
            Toast.makeText(this, "No notes selected", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this, R.style.DarkAlertDialogTheme)
                .setTitle(selected.size() == 1 ? "Delete note permanently?" : "Delete notes permanently?")
                .setMessage(selected.size() == 1 ? "Selected note will be permanently deleted and cannot be recovered." : "Selected notes will be permanently deleted and cannot be recovered.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    for (Note n : selected) {
                        noteViewModel.delete(n);
                    }
                    Toast.makeText(this, selected.size() == 1 ? "1 note permanently deleted" : selected.size() + " notes permanently deleted", Toast.LENGTH_SHORT).show();
                    adapter.endSelectionMode();
                })
                .show();
    }

    private void showDeleteAllConfirmation() {
        if (deletedNotes.isEmpty()) {
            Toast.makeText(this, "Trash is already empty", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this, R.style.DarkAlertDialogTheme)
                .setTitle("Delete all notes permanently?")
                .setMessage("All notes in Recently Deleted will be permanently erased from this device and cannot be undone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    for (Note n : deletedNotes) {
                        noteViewModel.delete(n);
                    }
                    Toast.makeText(this, "All trash notes permanently deleted", Toast.LENGTH_SHORT).show();
                })
                .show();
    }
}
