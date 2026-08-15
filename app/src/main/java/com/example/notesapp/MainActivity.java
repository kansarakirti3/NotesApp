package com.example.notesapp;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import com.google.android.material.snackbar.Snackbar;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;

import com.example.notesapp.adapter.NoteAdapter;
import com.example.notesapp.adapter.TodoAdapter;
import com.example.notesapp.data.Note;
import com.example.notesapp.data.Todo;
import com.example.notesapp.viewmodel.NoteViewModel;
import com.example.notesapp.viewmodel.TodoViewModel;
import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class

MainActivity extends AppCompatActivity {

    private NoteViewModel noteViewModel;
    private TodoViewModel todoViewModel;
    private NoteAdapter adapter;
    private TodoAdapter activeTodoAdapter, completedTodoAdapter;
    private View layoutTodosContainer;
    private RecyclerView recyclerViewTodosActive, recyclerViewTodosCompleted;
    private TextView tvTodosTodayCount, tvTodosCompletedCount;
    private View headerTodosToday, containerTodosToday, headerTodosCompleted, containerTodosCompleted;
    private ImageView ivTodayDropdown, ivCompletedDropdown;
    private boolean isTodayExpanded = true, isCompletedExpanded = true;
    private ImageView btnHamburger, btnOverflow, btnTodoOverflow, btnPdfExport;
    private View layoutTodoSelectHeader, layoutTodoBottomBar;
    private TextView btnTodoCancel, btnTodoSelectAll;
    private boolean hideCompleted = false;
    private LinearLayout layoutEmptyState;
    private List<Note> allNotesList = new ArrayList<>();
    private List<Todo> allTodosList = new ArrayList<>();
    private boolean isNotesTabActive = true;
    private RecyclerView recyclerViewNotes;
    private TextView tvOthersHeader;
    private AppBarLayout appBarLayout;
    private TextView tvEmptyTitle;
    private TextView tvEmptyDesc;

    private int selectedSortIndex = 0; // 0: Newest First, 1: Oldest First, 2: A-Z, 3: Pinned First
    
    private TextView tvOneUiTitle;
    private TextView tvOneUiSubtitle;
    private String currentActiveCategory = "All Notes";
    private boolean isGridView = true;
    private androidx.appcompat.view.ActionMode currentActionMode;
    private androidx.drawerlayout.widget.DrawerLayout drawerLayout;
    private android.view.GestureDetector gestureDetector;
    private BottomNavigationView bottomNavigation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES);
        android.content.SharedPreferences settingsPrefs = getSharedPreferences("settings", MODE_PRIVATE);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        boolean isLockEnabled = settingsPrefs.getBoolean("app_lock_enabled", false);
        if (isLockEnabled) {
            showAppLockDialog();
        }

        drawerLayout = findViewById(R.id.drawer_layout);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
            getSupportActionBar().setTitle("");
        }
        toolbar.setNavigationOnClickListener(v -> openNavigationDrawer());

        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout != null && drawerLayout.isDrawerOpen(androidx.core.view.GravityCompat.START)) {
                    drawerLayout.closeDrawer(androidx.core.view.GravityCompat.START);
                } else if (isNotesTabActive && !"All Notes".equalsIgnoreCase(currentActiveCategory) && !"Default notebook".equalsIgnoreCase(currentActiveCategory)) {
                    currentActiveCategory = "All Notes";
                    filterNotesByCategory("All Notes");
                } else {
                    setEnabled(false);
                    onBackPressed();
                }
            }
        });

        appBarLayout = findViewById(R.id.app_bar_layout);

        layoutEmptyState = findViewById(R.id.layout_empty_state);
        FloatingActionButton buttonAddNote = findViewById(R.id.button_add_note);
        bottomNavigation = findViewById(R.id.bottom_navigation);
        
        tvEmptyTitle = findViewById(R.id.tv_empty_title);
        tvEmptyDesc = findViewById(R.id.tv_empty_desc);

        buttonAddNote.setOnClickListener(v -> {
            if (isNotesTabActive) {
                Intent intent = new Intent(MainActivity.this, AddEditNoteActivity.class);
                if (!"All Notes".equalsIgnoreCase(currentActiveCategory) && !"Default notebook".equalsIgnoreCase(currentActiveCategory) && !"Favorites".equalsIgnoreCase(currentActiveCategory) && !"Pinned Notes".equalsIgnoreCase(currentActiveCategory)) {
                    intent.putExtra("EXTRA_DEFAULT_CATEGORY", currentActiveCategory);
                }
                startActivity(intent);
            } else {
                AddTodoBottomSheet bottomSheet = new AddTodoBottomSheet();
                bottomSheet.show(getSupportFragmentManager(), "AddTodoBottomSheet");
            }
        });
        
        tvOneUiTitle = findViewById(R.id.tv_one_ui_title);
        tvOneUiSubtitle = findViewById(R.id.tv_one_ui_subtitle);

        btnHamburger = findViewById(R.id.btn_top_hamburger);
        if (btnHamburger != null) {
            btnHamburger.setOnClickListener(v -> openNavigationDrawer());
        }

        btnOverflow = findViewById(R.id.btn_top_overflow);
        if (btnOverflow != null) {
            btnOverflow.setOnClickListener(v -> showTopOverflowMenu(v));
        }
        btnPdfExport = findViewById(R.id.btn_top_pdf_export);
        if (btnPdfExport != null) {
            btnPdfExport.setOnClickListener(v -> showExportPdfDialog());
        }

        btnTodoOverflow = findViewById(R.id.btn_todo_overflow);
        if (btnTodoOverflow != null) {
            btnTodoOverflow.setOnClickListener(v -> showTodoOverflowMenu(v));
        }

        layoutTodoSelectHeader = findViewById(R.id.layout_todo_select_header);
        layoutTodoBottomBar = findViewById(R.id.layout_todo_bottom_bar);
        btnTodoCancel = findViewById(R.id.btn_todo_cancel);
        btnTodoSelectAll = findViewById(R.id.btn_todo_select_all);

        if (btnTodoCancel != null) {
            btnTodoCancel.setOnClickListener(v -> exitTodoSelectMode());
        }

        if (btnTodoSelectAll != null) {
            btnTodoSelectAll.setOnClickListener(v -> {
                boolean allSelected = (activeTodoAdapter != null && activeTodoAdapter.areAllSelected())
                        && (completedTodoAdapter == null || completedTodoAdapter.areAllSelected());
                if (allSelected) {
                    if (activeTodoAdapter != null) activeTodoAdapter.deselectAll();
                    if (completedTodoAdapter != null) completedTodoAdapter.deselectAll();
                    btnTodoSelectAll.setText("Select All");
                } else {
                    if (activeTodoAdapter != null) activeTodoAdapter.selectAll();
                    if (completedTodoAdapter != null) completedTodoAdapter.selectAll();
                    btnTodoSelectAll.setText("Deselect All");
                }
            });
        }

        View btnDelete = findViewById(R.id.btn_todo_delete_selected);
        if (btnDelete != null) {
            btnDelete.setOnClickListener(v -> showDeleteTodosConfirmation());
        }

        TextView btnRecentViewAll = findViewById(R.id.btn_recent_view_all);
        if (btnRecentViewAll != null) {
            btnRecentViewAll.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, AllNotesActivity.class);
                startActivity(intent);
            });
        }

        recyclerViewNotes = findViewById(R.id.recycler_view);
        recyclerViewNotes.setLayoutManager(new GridLayoutManager(this, 2));
        adapter = new NoteAdapter();
        recyclerViewNotes.setAdapter(adapter);

        tvOthersHeader = findViewById(R.id.tv_others_header);

        NoteAdapter.OnNoteSelectionListener selectionListener = new NoteAdapter.OnNoteSelectionListener() {
            @Override
            public void onSelectionModeStarted() {
                showNoteQuickActions();
            }

            @Override
            public void onSelectionChanged(int count) {
                if (count == 0) hideNoteQuickActions();
                else updateNoteSelectedCountLabel();
            }

            @Override
            public void onSelectionModeEnded() {
                hideNoteQuickActions();
            }

            @Override
            public void onNoteClicked(Note note) {
                if (note.isLocked() || (note.getCategory() != null && note.getCategory().equalsIgnoreCase("Locked notes"))) {
                    showUnlockDialog(note);
                    return;
                }
                openNoteEditor(note);
            }
        };

        adapter.setOnNoteSelectionListener(selectionListener);

        layoutTodosContainer = findViewById(R.id.layout_todos_container);
        headerTodosToday = findViewById(R.id.header_todos_today);
        containerTodosToday = findViewById(R.id.container_todos_today);
        headerTodosCompleted = findViewById(R.id.header_todos_completed);
        containerTodosCompleted = findViewById(R.id.container_todos_completed);
        tvTodosTodayCount = findViewById(R.id.tv_todos_today_count);
        tvTodosCompletedCount = findViewById(R.id.tv_todos_completed_count);
        ivTodayDropdown = findViewById(R.id.iv_today_dropdown);
        ivCompletedDropdown = findViewById(R.id.iv_completed_dropdown);

        if (headerTodosToday != null) {
            headerTodosToday.setOnClickListener(v -> {
                isTodayExpanded = !isTodayExpanded;
                if (ivTodayDropdown != null) {
                    ivTodayDropdown.animate().rotation(isTodayExpanded ? 0f : -90f).setDuration(200).start();
                }
                if (containerTodosToday != null) {
                    int count = activeTodoAdapter != null ? activeTodoAdapter.getItemCount() : 0;
                    containerTodosToday.setVisibility((isTodayExpanded && count > 0) ? View.VISIBLE : View.GONE);
                }
                int count = activeTodoAdapter != null ? activeTodoAdapter.getItemCount() : 0;
                Toast.makeText(MainActivity.this, "📋 Today: " + count + (count == 1 ? " task" : " tasks"), Toast.LENGTH_SHORT).show();
            });
        }

        if (headerTodosCompleted != null) {
            headerTodosCompleted.setOnClickListener(v -> {
                isCompletedExpanded = !isCompletedExpanded;
                if (ivCompletedDropdown != null) {
                    ivCompletedDropdown.animate().rotation(isCompletedExpanded ? 0f : -90f).setDuration(200).start();
                }
                if (containerTodosCompleted != null) {
                    int count = completedTodoAdapter != null ? completedTodoAdapter.getItemCount() : 0;
                    containerTodosCompleted.setVisibility((isCompletedExpanded && count > 0) ? View.VISIBLE : View.GONE);
                }
                int count = completedTodoAdapter != null ? completedTodoAdapter.getItemCount() : 0;
                Toast.makeText(MainActivity.this, "Completed: " + count + (count == 1 ? " task" : " tasks"), Toast.LENGTH_SHORT).show();
            });
        }

        recyclerViewTodosActive = findViewById(R.id.recycler_view_todos_active);
        if (recyclerViewTodosActive != null) {
            recyclerViewTodosActive.setLayoutManager(new LinearLayoutManager(this));
            activeTodoAdapter = new TodoAdapter();
            recyclerViewTodosActive.setAdapter(activeTodoAdapter);
        }
        recyclerViewTodosCompleted = findViewById(R.id.recycler_view_todos_completed);
        if (recyclerViewTodosCompleted != null) {
            recyclerViewTodosCompleted.setLayoutManager(new LinearLayoutManager(this));
            completedTodoAdapter = new TodoAdapter();
            recyclerViewTodosCompleted.setAdapter(completedTodoAdapter);
        }

        com.example.notesapp.utils.Card3DEffectHelper.attach3DScrollEffect(recyclerViewNotes);
        if (recyclerViewTodosActive != null) com.example.notesapp.utils.Card3DEffectHelper.attach3DScrollEffect(recyclerViewTodosActive);
        if (recyclerViewTodosCompleted != null) com.example.notesapp.utils.Card3DEffectHelper.attach3DScrollEffect(recyclerViewTodosCompleted);

        com.example.notesapp.utils.Card3DEffectHelper.apply3DToButtons(
            buttonAddNote, btnHamburger, btnOverflow, btnPdfExport, btnTodoOverflow,
            btnRecentViewAll, findViewById(R.id.btn_home_folders_view_all),
            findViewById(R.id.layout_inline_search),
            findViewById(R.id.btn_note_action_pin), findViewById(R.id.btn_note_action_lock),
            findViewById(R.id.btn_note_action_move_folder),
            findViewById(R.id.btn_note_action_delete), headerTodosToday, headerTodosCompleted,
            bottomNavigation
        );

        noteViewModel = new ViewModelProvider(this).get(NoteViewModel.class);
        todoViewModel = new ViewModelProvider(this).get(TodoViewModel.class);

        noteViewModel.getAllNotes().observe(this, notes -> {
            allNotesList = notes;
            if (notes != null) {
                for (Note n : notes) {
                    if (n != null && isNoteInTrash(n)) {
                        continue;
                    }
                    if (n.getCategory() != null) {
                        if ("Work Notes".equalsIgnoreCase(n.getCategory()) || "Work 💼".equalsIgnoreCase(n.getCategory())) {
                            n.setCategory("Work");
                            noteViewModel.update(n);
                        } else if ("Study".equalsIgnoreCase(n.getCategory()) || "Study Notes".equalsIgnoreCase(n.getCategory()) || "Study 📚".equalsIgnoreCase(n.getCategory())) {
                            n.setCategory("Default notebook");
                            noteViewModel.update(n);
                        }
                    }
                }
            }
            filterNotesByCategory(currentActiveCategory);
        });

        TodoAdapter.OnTodoClickListener todoClickListener = new TodoAdapter.OnTodoClickListener() {
            @Override
            public void onTodoStatusChanged(Todo todo) {
                todoViewModel.update(todo);
            }
            @Override
            public void onTodoDeleted(Todo todo) {
                new androidx.appcompat.app.AlertDialog.Builder(MainActivity.this, R.style.DarkAlertDialogTheme)
                        .setTitle("Delete To-Do?")
                        .setMessage("Are you sure you want to delete this to-do?")
                        .setNegativeButton("CANCEL", null)
                        .setPositiveButton("DELETE", (dialog, which) -> {
                            todo.setDeleted(true);
                            todoViewModel.update(todo);
                            Toast.makeText(MainActivity.this, "To-do deleted.", Toast.LENGTH_SHORT).show();
                        })
                        .show();
            }
            @Override
            public void onSelectionChanged(int count) {
                // Update Select All / Deselect All label
                if (btnTodoSelectAll != null) {
                    boolean allSel = (activeTodoAdapter != null && activeTodoAdapter.areAllSelected())
                            && (completedTodoAdapter == null || completedTodoAdapter.areAllSelected());
                    btnTodoSelectAll.setText(allSel ? "Deselect All" : "Select All");
                }
            }
            @Override
            public void onTodoClicked(Todo todo) {
                AddTodoBottomSheet bottomSheet = AddTodoBottomSheet.newInstance(todo);
                bottomSheet.show(getSupportFragmentManager(), "AddTodoBottomSheet");
            }
        };
        if (activeTodoAdapter != null) activeTodoAdapter.setOnTodoClickListener(todoClickListener);
        if (completedTodoAdapter != null) completedTodoAdapter.setOnTodoClickListener(todoClickListener);

        todoViewModel.getAllTodos().observe(this, todos -> {
            allTodosList = todos;
            List<Todo> activeList = new ArrayList<>();
            List<Todo> completedList = new ArrayList<>();
            if (todos != null) {
                for (Todo t : todos) {
                    if (t.isCompleted()) {
                        completedList.add(t);
                    } else {
                        activeList.add(t);
                    }
                }
            }
            if (activeTodoAdapter != null) activeTodoAdapter.setTodos(activeList);
            if (completedTodoAdapter != null) completedTodoAdapter.setTodos(completedList);
            if (tvTodosTodayCount != null) tvTodosTodayCount.setText(String.valueOf(activeList.size()));
            if (tvTodosCompletedCount != null) tvTodosCompletedCount.setText(String.valueOf(completedList.size()));

            boolean hasAnyTodos = todos != null && !todos.isEmpty();
            if (headerTodosToday != null) headerTodosToday.setVisibility(hasAnyTodos ? View.VISIBLE : View.GONE);
            if (containerTodosToday != null) containerTodosToday.setVisibility((isTodayExpanded && !activeList.isEmpty()) ? View.VISIBLE : View.GONE);
            if (headerTodosCompleted != null) headerTodosCompleted.setVisibility(hasAnyTodos ? View.VISIBLE : View.GONE);
            if (containerTodosCompleted != null) containerTodosCompleted.setVisibility((isCompletedExpanded && !completedList.isEmpty()) ? View.VISIBLE : View.GONE);

            if (!isNotesTabActive) updateEmptyState(todos != null ? todos.size() : 0);
        });

        bottomNavigation.setOnItemSelectedListener(item -> {
            if (item.getItemId() == R.id.nav_notes) {
                isNotesTabActive = true;
                exitTodoSelectMode();
                if (layoutTodosContainer != null) layoutTodosContainer.setVisibility(View.GONE);
                if (btnHamburger != null) btnHamburger.setVisibility(View.VISIBLE);
                if (btnOverflow != null) btnOverflow.setVisibility(View.VISIBLE);
                if (btnPdfExport != null) btnPdfExport.setVisibility(View.VISIBLE);
                if (btnTodoOverflow != null) btnTodoOverflow.setVisibility(View.GONE);
                filterNotesByCategory(currentActiveCategory);
                return true;
            } else if (item.getItemId() == R.id.nav_todos) {
                isNotesTabActive = false;
                if (btnHamburger != null) btnHamburger.setVisibility(View.GONE);
                if (btnOverflow != null) btnOverflow.setVisibility(View.GONE);
                if (btnPdfExport != null) btnPdfExport.setVisibility(View.GONE);
                if (btnTodoOverflow != null) btnTodoOverflow.setVisibility(View.VISIBLE);
                recyclerViewNotes.setVisibility(View.GONE);
                View layoutAllNotes = findViewById(R.id.layout_all_notes_section);
                if (layoutAllNotes != null) layoutAllNotes.setVisibility(View.GONE);
                View foldersSection = findViewById(R.id.layout_home_folders_section);
                if (foldersSection != null) foldersSection.setVisibility(View.GONE);
                if (tvOthersHeader != null) tvOthersHeader.setVisibility(View.GONE);
                if (layoutTodosContainer != null) layoutTodosContainer.setVisibility(View.VISIBLE);
                updateEmptyState(allTodosList != null ? allTodosList.size() : 0);
                return true;
            }
            return false;
        });

        gestureDetector = new android.view.GestureDetector(this, new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2, float velocityX, float velocityY) {
                // Disabled: Swipe to switch tabs was conflicting with swipe-to-delete notes
                return false;
            }
        });

        setupItemTouchHelper(recyclerViewNotes, adapter);
    }

    // ─── Note Long-Press Quick Actions ───────────────────────────────────────────
    private void showNoteQuickActions() {
        // Show quick actions bottom bar
        View bar = findViewById(R.id.layout_note_quick_actions);
        if (bar != null) bar.setVisibility(View.VISIBLE);

        // Hide normal AppBar, show note select header
        View noteSelectHeader = findViewById(R.id.layout_note_select_header);
        if (noteSelectHeader != null) noteSelectHeader.setVisibility(View.VISIBLE);
        View toolbarRow = findViewById(R.id.layout_action_toolbar_row);
        if (toolbarRow != null) toolbarRow.setVisibility(View.GONE);
        View titleSection = findViewById(R.id.layout_oneui_title_section);
        if (titleSection != null) titleSection.setVisibility(View.GONE);

        // Hide bottom nav
        if (bottomNavigation != null) bottomNavigation.setVisibility(View.GONE);

        // Update selected count label
        updateNoteSelectedCountLabel();

        // Cancel button
        TextView btnCancel = findViewById(R.id.btn_note_cancel);
        if (btnCancel != null) btnCancel.setOnClickListener(v -> {
            adapter.endSelectionMode();
        });

        // Select All / Deselect All button
        TextView btnSelectAll = findViewById(R.id.btn_note_select_all);
        if (btnSelectAll != null) btnSelectAll.setOnClickListener(v -> {
            if (adapter.areAllSelected()) {
                adapter.deselectAll();
                btnSelectAll.setText("Select All");
            } else {
                adapter.selectAll();
                btnSelectAll.setText("Deselect All");
            }
            updateNoteSelectedCountLabel();
        });

        // Pin / Unpin button
        View btnPin = findViewById(R.id.btn_note_action_pin);
        if (btnPin != null) btnPin.setOnClickListener(v -> {
            List<Note> sel = adapter.getSelectedNotes();
            if (sel.isEmpty()) return;
            boolean allPinned = true;
            for (Note n : sel) {
                if (!n.isPinned()) { allPinned = false; break; }
            }
            boolean targetPinned = !allPinned;
            for (Note n : sel) { n.setPinned(targetPinned); noteViewModel.update(n); }
            Toast.makeText(MainActivity.this, targetPinned ? "Pinned!" : "Unpinned!", Toast.LENGTH_SHORT).show();
            adapter.endSelectionMode();
        });

        // Lock / Unlock button
        View btnLock = findViewById(R.id.btn_note_action_lock);
        if (btnLock != null) btnLock.setOnClickListener(v -> {
            List<Note> sel = adapter.getSelectedNotes();
            if (sel.isEmpty()) return;
            boolean allLocked = true;
            for (Note n : sel) {
                if (!n.isLocked() && (n.getCategory() == null || !n.getCategory().equalsIgnoreCase("Locked notes"))) {
                    allLocked = false;
                    break;
                }
            }
            if (allLocked) {
                showUnlockDialogForRemovingLock(sel);
            } else {
                showLockNoteDialogForSelection(sel);
            }
        });

        // Move to Folder button
        View btnMoveFolder = findViewById(R.id.btn_note_action_move_folder);
        if (btnMoveFolder != null) btnMoveFolder.setOnClickListener(v -> {
            List<Note> sel = adapter.getSelectedNotes();
            if (sel.isEmpty()) return;
            showBulkMoveSelectedNotesDialog(sel);
        });

        // Delete button → show confirmation dialog
        View btnDel = findViewById(R.id.btn_note_action_delete);
        if (btnDel != null) btnDel.setOnClickListener(v -> showNoteDeleteConfirmation());
    }

    private void updateNoteSelectedCountLabel() {
        TextView tvCount = findViewById(R.id.tv_note_selected_count);
        if (tvCount != null) {
            int count = adapter.getSelectedNotes().size();
            tvCount.setText(count == 0 ? "Selected Items" : count + " Selected");
        }
        // Also refresh Select All label
        TextView btnSelectAll = findViewById(R.id.btn_note_select_all);
        if (btnSelectAll != null) {
            btnSelectAll.setText(adapter.areAllSelected() ? "Deselect All" : "Select All");
        }
        updateNoteQuickActionsState();
    }

    private void updateNoteQuickActionsState() {
        List<Note> sel = adapter.getSelectedNotes();
        if (sel == null || sel.isEmpty()) return;

        boolean allPinned = true;
        for (Note n : sel) {
            if (!n.isPinned()) { allPinned = false; break; }
        }
        TextView tvPinLabel = findViewById(R.id.tv_note_action_pin_label);
        if (tvPinLabel != null) tvPinLabel.setText(allPinned ? "Unpin" : "Pin");

        boolean allLocked = true;
        for (Note n : sel) {
            if (!n.isLocked() && (n.getCategory() == null || !n.getCategory().equalsIgnoreCase("Locked notes"))) {
                allLocked = false;
                break;
            }
        }
        TextView tvLockLabel = findViewById(R.id.tv_note_action_lock_label);
        android.widget.ImageView ivLockIcon = findViewById(R.id.iv_note_action_lock);
        if (tvLockLabel != null) tvLockLabel.setText(allLocked ? "Unlock" : "Lock");
        if (ivLockIcon != null) ivLockIcon.setImageResource(allLocked ? R.drawable.ic_unlock_outline : R.drawable.ic_lock_outline);

        TextView tvMoveLabel = findViewById(R.id.tv_note_action_move_label);
        if (tvMoveLabel != null) tvMoveLabel.setText("Move Folder");
    }

    private void showNoteDeleteConfirmation() {
        List<Note> sel = adapter.getSelectedNotes();
        if (sel.isEmpty()) {
            Toast.makeText(this, "No note selected!", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this, R.style.DarkAlertDialogTheme)
            .setTitle("Delete selected notes?")
            .setMessage("Selected notes will be moved to trash.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete", (dialog, which) -> {
                for (Note n : sel) {
                    n.setCategory("Recently deleted");
                    n.setPinned(false);
                    noteViewModel.update(n);
                }
                String delMsg = (sel.size() == 1 ? "1 note moved to trash" : sel.size() + " notes moved to trash");
                showCustomSnackbar(recyclerViewNotes, delMsg, null, null);
                adapter.endSelectionMode();
            })
            .show();
    }

    private void hideNoteQuickActions() {
        View bar = findViewById(R.id.layout_note_quick_actions);
        if (bar != null) bar.setVisibility(View.GONE);
        // Restore normal AppBar
        View noteSelectHeader = findViewById(R.id.layout_note_select_header);
        if (noteSelectHeader != null) noteSelectHeader.setVisibility(View.GONE);
        View toolbarRow = findViewById(R.id.layout_action_toolbar_row);
        if (toolbarRow != null) toolbarRow.setVisibility(View.VISIBLE);
        View titleSection = findViewById(R.id.layout_oneui_title_section);
        if (titleSection != null) titleSection.setVisibility(View.VISIBLE);
        // Restore bottom nav
        if (bottomNavigation != null) bottomNavigation.setVisibility(View.VISIBLE);
    }

    // ─── Todo Overflow Menu ──────────────────────────────────────────────────────
    private void showTodoOverflowMenu(View anchor) {
        android.widget.PopupMenu popup = new android.widget.PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "Edit");
        popup.getMenu().add(0, 2, 0, hideCompleted ? "Show Complete" : "Hide Complete");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                enterTodoSelectMode();
                return true;
            } else if (item.getItemId() == 2) {
                hideCompleted = !hideCompleted;
                applyHideCompleted();
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void applyHideCompleted() {
        if (headerTodosCompleted != null)
            headerTodosCompleted.setVisibility(hideCompleted ? View.GONE : (allTodosList != null && !allTodosList.isEmpty() ? View.VISIBLE : View.GONE));
        if (containerTodosCompleted != null)
            containerTodosCompleted.setVisibility(hideCompleted ? View.GONE : (isCompletedExpanded ? View.VISIBLE : View.GONE));
    }

    private void enterTodoSelectMode() {
        if (activeTodoAdapter != null) activeTodoAdapter.setSelectMode(true);
        if (completedTodoAdapter != null) completedTodoAdapter.setSelectMode(true);
        // Show select header in AppBar, hide normal toolbar row and title
        if (layoutTodoSelectHeader != null) layoutTodoSelectHeader.setVisibility(View.VISIBLE);
        View toolbarRow = findViewById(R.id.layout_action_toolbar_row);
        if (toolbarRow != null) toolbarRow.setVisibility(View.GONE);
        View titleSection = findViewById(R.id.layout_oneui_title_section);
        if (titleSection != null) titleSection.setVisibility(View.GONE);
        if (layoutTodoBottomBar != null) layoutTodoBottomBar.setVisibility(View.VISIBLE);
        if (bottomNavigation != null) bottomNavigation.setVisibility(View.GONE);
        if (btnTodoSelectAll != null) btnTodoSelectAll.setText("Select All");
    }

    private void exitTodoSelectMode() {
        if (activeTodoAdapter != null) activeTodoAdapter.setSelectMode(false);
        if (completedTodoAdapter != null) completedTodoAdapter.setSelectMode(false);
        // Restore normal AppBar
        if (layoutTodoSelectHeader != null) layoutTodoSelectHeader.setVisibility(View.GONE);
        View toolbarRow = findViewById(R.id.layout_action_toolbar_row);
        if (toolbarRow != null) toolbarRow.setVisibility(View.VISIBLE);
        View titleSection = findViewById(R.id.layout_oneui_title_section);
        if (titleSection != null) titleSection.setVisibility(View.VISIBLE);
        if (layoutTodoBottomBar != null) layoutTodoBottomBar.setVisibility(View.GONE);
        if (bottomNavigation != null) bottomNavigation.setVisibility(View.VISIBLE);
        if (btnTodoOverflow != null && !isNotesTabActive) btnTodoOverflow.setVisibility(View.VISIBLE);
    }

    private void showDeleteTodosConfirmation() {
        List<com.example.notesapp.data.Todo> toDelete = new ArrayList<>();
        if (activeTodoAdapter != null) toDelete.addAll(activeTodoAdapter.getSelectedTodos());
        if (completedTodoAdapter != null) toDelete.addAll(completedTodoAdapter.getSelectedTodos());

        if (toDelete.isEmpty()) {
            Toast.makeText(this, "No item selected!", Toast.LENGTH_SHORT).show();
            return;
        }

        int count = toDelete.size();
        String title = (count == 1 ? "Delete item?" : "Delete " + count + " items?");
        String msg = (count == 1 ? "This item will be permanently removed from your list." : "Selected items will be permanently removed from your list.");

        final List<com.example.notesapp.data.Todo> finalToDelete = toDelete;
        new AlertDialog.Builder(this, R.style.DarkAlertDialogTheme)
            .setTitle(title)
            .setMessage(msg)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete", (dialog, which) -> {
                for (com.example.notesapp.data.Todo t : finalToDelete) {
                    t.setDeleted(true);
                    todoViewModel.update(t);
                }
                Toast.makeText(MainActivity.this, count == 1 ? "1 to-do deleted." : count + " to-dos deleted.", Toast.LENGTH_SHORT).show();
                exitTodoSelectMode();
            })
            .show();
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        if (gestureDetector != null && gestureDetector.onTouchEvent(ev)) {
            return true;
        }
        return super.dispatchTouchEvent(ev);
    }

    private void updateHeaderTitles(int count) {
        if (tvOneUiTitle != null) {
            String title = isNotesTabActive ? currentActiveCategory : "To-dos";
            if ("All Notes".equalsIgnoreCase(title) || "Default notebook".equalsIgnoreCase(title)) {
                title = "Notes";
            }
            tvOneUiTitle.setText(title);
        }
        if (tvOneUiSubtitle != null) {
            String suffix = isNotesTabActive ? (count == 1 ? " note" : " notes") : (count == 1 ? " task" : " tasks");
            tvOneUiSubtitle.setText(count + suffix);
        }
        android.widget.EditText etSearch = findViewById(R.id.et_home_search_bar);
        if (etSearch != null) {
            etSearch.setHint(isNotesTabActive ? "Search notes..." : "Search tasks...");
        }
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) {
            if (!isNotesTabActive || "All Notes".equalsIgnoreCase(currentActiveCategory) || "Default notebook".equalsIgnoreCase(currentActiveCategory)) {
                toolbar.setNavigationIcon(R.drawable.ic_hamburger);
                toolbar.setNavigationOnClickListener(v -> openNavigationDrawer());
            } else {
                toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
                toolbar.setNavigationOnClickListener(v -> {
                    currentActiveCategory = "All Notes";
                    filterNotesByCategory("All Notes");
                });
            }
        }
    }



    private void openNoteEditor(Note note) {
        Intent intent = new Intent(MainActivity.this, AddEditNoteActivity.class);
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

    private void updateEmptyState(int count) {
        updateHeaderTitles(count);
        View layoutAllNotes = findViewById(R.id.layout_all_notes_section);
        View btnFoldersViewAll = findViewById(R.id.btn_home_folders_view_all);
        View btnRecentViewAll = findViewById(R.id.btn_recent_view_all);

        if (count == 0) {
            layoutEmptyState.setVisibility(View.VISIBLE);
            recyclerViewNotes.setVisibility(View.GONE);
            if (tvOthersHeader != null) tvOthersHeader.setVisibility(View.GONE);
            if (layoutAllNotes != null) layoutAllNotes.setVisibility(View.GONE);
            if (!isNotesTabActive && layoutTodosContainer != null) layoutTodosContainer.setVisibility(View.GONE);
            if (btnFoldersViewAll != null) btnFoldersViewAll.setVisibility(View.GONE);
            if (btnRecentViewAll != null) btnRecentViewAll.setVisibility(View.GONE);

            if (tvEmptyTitle != null && tvEmptyDesc != null) {
                if (isNotesTabActive) {
                    tvEmptyTitle.setText("No notes yet");
                    tvEmptyDesc.setText("Tap + to create your first note");
                } else {
                    tvEmptyTitle.setText("No to-dos yet");
                    tvEmptyDesc.setText("Tap + to add a to-do item");
                }
            }
        } else {
            layoutEmptyState.setVisibility(View.GONE);
            if (isNotesTabActive) {
                if (layoutAllNotes != null) layoutAllNotes.setVisibility(View.VISIBLE);
                if (tvOthersHeader != null) tvOthersHeader.setVisibility(View.VISIBLE);
                if (btnFoldersViewAll != null) btnFoldersViewAll.setVisibility(View.VISIBLE);
                if (btnRecentViewAll != null) btnRecentViewAll.setVisibility(View.VISIBLE);
            } else {
                if (layoutAllNotes != null) layoutAllNotes.setVisibility(View.GONE);
                if (tvOthersHeader != null) tvOthersHeader.setVisibility(View.GONE);
                if (btnFoldersViewAll != null) btnFoldersViewAll.setVisibility(View.GONE);
                if (btnRecentViewAll != null) btnRecentViewAll.setVisibility(View.GONE);
                if (layoutTodosContainer != null) layoutTodosContainer.setVisibility(View.VISIBLE);
            }
        }
    }

    private void applySortingAndSetNotes(List<Note> notes) {
        List<Note> sortedList = new ArrayList<>(notes);
        java.util.Collections.sort(sortedList, (n1, n2) -> {
            if (selectedSortIndex == 3 || n1.isPinned() || n2.isPinned()) {
                if (n1.isPinned() && !n2.isPinned()) return -1;
                if (!n1.isPinned() && n2.isPinned()) return 1;
            }
            if (selectedSortIndex == 2) { // A-Z
                String t1 = n1.getTitle() != null ? n1.getTitle().toLowerCase() : "";
                String t2 = n2.getTitle() != null ? n2.getTitle().toLowerCase() : "";
                return t1.compareTo(t2);
            } else if (selectedSortIndex == 1) { // Oldest first
                return Long.compare(n1.getTimestamp(), n2.getTimestamp());
            } else { // Newest first
                return Long.compare(n2.getTimestamp(), n1.getTimestamp());
            }
        });

        if (tvOthersHeader == null) tvOthersHeader = findViewById(R.id.tv_others_header);

        if (tvOthersHeader != null) {
            tvOthersHeader.setVisibility(isNotesTabActive ? View.VISIBLE : View.GONE);
        }

        recyclerViewNotes.setVisibility(isNotesTabActive ? View.VISIBLE : View.GONE);
        adapter.setNotes(sortedList);

        if (isNotesTabActive) updateEmptyState(sortedList.size());
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        
        MenuItem searchItem = menu.findItem(R.id.action_search);
        SearchView searchView = (SearchView) searchItem.getActionView();
        
        if (searchView != null) {
            searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                @Override
                public boolean onQueryTextSubmit(String query) {
                    return false;
                }

                @Override
                public boolean onQueryTextChange(String newText) {
                    if (newText.isEmpty()) {
                        applySortingAndSetNotes(allNotesList);
                    } else {
                        noteViewModel.searchNotes(newText).observe(MainActivity.this, notes -> {
                            applySortingAndSetNotes(notes);
                        });
                    }
                    return true;
                }
            });
        }
        
        if (menu instanceof androidx.appcompat.view.menu.MenuBuilder) {
            try {
                java.lang.reflect.Method m = menu.getClass().getDeclaredMethod("setOptionalIconsVisible", Boolean.TYPE);
                m.setAccessible(true);
                m.invoke(menu, true);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        
        if (id == R.id.action_sort_by) {
            String[] options = {"Newest First", "Oldest First", "A-Z", "Pinned First"};
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("Sort By")
                .setSingleChoiceItems(options, selectedSortIndex, (dialog, which) -> {
                    selectedSortIndex = which;
                    applySortingAndSetNotes(allNotesList);
                    Toast.makeText(MainActivity.this, "Sorted by: " + options[which], Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                })
                .show();
            return true;
        } else if (id == R.id.action_change_view) {
            String[] viewOptions = {"Grid View", "List View"};
            int currentView = isGridView ? 0 : 1;
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("Change View")
                .setSingleChoiceItems(viewOptions, currentView, (dialog, which) -> {
                    isGridView = (which == 0);
                    if (isGridView) {
                        recyclerViewNotes.setLayoutManager(new GridLayoutManager(this, 2));
                    } else {
                        recyclerViewNotes.setLayoutManager(new LinearLayoutManager(this));
                    }
                    recyclerViewNotes.setAdapter(adapter);
                    adapter.notifyDataSetChanged();
                    Toast.makeText(MainActivity.this, "View changed to: " + viewOptions[which], Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                })
                .show();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void showExportPdfDialog() {
        com.google.android.material.bottomsheet.BottomSheetDialog sheetDialog = 
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_export_pdf, null);
        sheetDialog.setContentView(view);
        if (sheetDialog.getWindow() != null) {
            sheetDialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        LinearLayout rowCurrent = view.findViewById(R.id.row_export_current);
        LinearLayout rowSelected = view.findViewById(R.id.row_export_selected);
        LinearLayout rowAll = view.findViewById(R.id.row_export_all);

        RadioButton radioCurrent = view.findViewById(R.id.radio_export_current);
        RadioButton radioSelected = view.findViewById(R.id.radio_export_selected);
        RadioButton radioAll = view.findViewById(R.id.radio_export_all);

        final int[] selectedOpt = {0};
        radioCurrent.setChecked(true);
        radioSelected.setChecked(false);
        radioAll.setChecked(false);

        View.OnClickListener listener = v -> {
            int viewId = v.getId();
            if (viewId == R.id.row_export_current || viewId == R.id.radio_export_current) {
                radioCurrent.setChecked(true);
                radioSelected.setChecked(false);
                radioAll.setChecked(false);
                selectedOpt[0] = 0;
            } else if (viewId == R.id.row_export_selected || viewId == R.id.radio_export_selected) {
                radioCurrent.setChecked(false);
                radioSelected.setChecked(true);
                radioAll.setChecked(false);
                selectedOpt[0] = 1;
            } else if (viewId == R.id.row_export_all || viewId == R.id.radio_export_all) {
                radioCurrent.setChecked(false);
                radioSelected.setChecked(false);
                radioAll.setChecked(true);
                selectedOpt[0] = 2;
            }
        };

        rowCurrent.setOnClickListener(listener);
        rowSelected.setOnClickListener(listener);
        rowAll.setOnClickListener(listener);
        radioCurrent.setOnClickListener(listener);
        radioSelected.setOnClickListener(listener);
        radioAll.setOnClickListener(listener);

        view.findViewById(R.id.btn_cancel_export).setOnClickListener(v -> sheetDialog.dismiss());

        view.findViewById(R.id.btn_next_export).setOnClickListener(v -> {
            sheetDialog.dismiss();
            if (selectedOpt[0] == 0) { // Current note
                if (allNotesList != null && !allNotesList.isEmpty()) {
                    com.example.notesapp.utils.PdfExportHelper.exportNotesToPdf(MainActivity.this, java.util.Collections.singletonList(allNotesList.get(0)), recyclerViewNotes);
                } else {
                    Toast.makeText(MainActivity.this, "No notes available to export", Toast.LENGTH_SHORT).show();
                }
            } else if (selectedOpt[0] == 1) { // Selected notes
                showSelectNotesForPdfDialog();
            } else if (selectedOpt[0] == 2) { // All notes
                com.example.notesapp.utils.PdfExportHelper.exportNotesToPdf(MainActivity.this, allNotesList, recyclerViewNotes);
            }
        });

        sheetDialog.show();
    }

    private void showSelectNotesForPdfDialog() {
        if (allNotesList == null || allNotesList.isEmpty()) {
            Toast.makeText(MainActivity.this, "No notes available to select", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] titles = new String[allNotesList.size()];
        boolean[] checkedItems = new boolean[allNotesList.size()];
        for (int i = 0; i < allNotesList.size(); i++) {
            String title = allNotesList.get(i).getTitle();
            titles[i] = (title != null && !title.isEmpty()) ? title : "Untitled note (" + (i + 1) + ")";
            checkedItems[i] = true;
        }

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("☑ Select Notes for PDF Export")
                .setMultiChoiceItems(titles, checkedItems, (dialog, which, isChecked) -> {
                    checkedItems[which] = isChecked;
                })
                .setPositiveButton("📄 Generate PDF", (dialog, which) -> {
                    java.util.List<Note> selectedToExport = new ArrayList<>();
                    for (int i = 0; i < allNotesList.size(); i++) {
                        if (checkedItems[i]) {
                            selectedToExport.add(allNotesList.get(i));
                        }
                    }
                    if (selectedToExport.isEmpty()) {
                        Toast.makeText(MainActivity.this, "No notes checked for PDF export", Toast.LENGTH_SHORT).show();
                    } else {
                        com.example.notesapp.utils.PdfExportHelper.exportNotesToPdf(this, selectedToExport, recyclerViewNotes);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }


    private void setupItemTouchHelper(RecyclerView recyclerView, NoteAdapter targetAdapter) {
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {

            private final ColorDrawable background = new ColorDrawable(Color.parseColor("#F44336"));

            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                Note noteToDelete = targetAdapter.getNoteAt(viewHolder.getAdapterPosition());
                String origCategory = noteToDelete.getCategory();
                boolean origPinned = noteToDelete.isPinned();
                noteToDelete.setCategory("Recently deleted");
                noteToDelete.setPinned(false);
                noteViewModel.update(noteToDelete);
                showCustomSnackbar(recyclerView, "Note moved to trash", "UNDO", v -> {
                    noteToDelete.setCategory(origCategory);
                    noteToDelete.setPinned(origPinned);
                    noteViewModel.update(noteToDelete);
                    Toast.makeText(MainActivity.this, "Note restored", Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY, int actionState, boolean isCurrentlyActive) {
                View itemView = viewHolder.itemView;
                int backgroundCornerOffset = 20;

                if (dX > 0) { // Swiping to the right
                    background.setBounds(itemView.getLeft(), itemView.getTop(),
                            itemView.getLeft() + ((int) dX) + backgroundCornerOffset, itemView.getBottom());
                } else if (dX < 0) { // Swiping to the left
                    background.setBounds(itemView.getRight() + ((int) dX) - backgroundCornerOffset,
                            itemView.getTop(), itemView.getRight(), itemView.getBottom());
                } else { // view is unSwiped
                    background.setBounds(0, 0, 0, 0);
                }
                background.draw(c);

                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
            }
        }).attachToRecyclerView(recyclerView);
    }

    public void selectCategory(String category) {
        currentActiveCategory = category;
        filterNotesByCategory(category);
    }

    private boolean isNoteInTrash(Note n) {
        if (n == null || n.getCategory() == null) return false;
        String cat = n.getCategory();
        return cat.equalsIgnoreCase("Trash") || cat.equalsIgnoreCase("Recently deleted") || cat.startsWith("Trash_Folder_");
    }

    public boolean isHandwrittenNote(Note n) {
        if (n == null) return false;
        String cat = n.getCategory();
        if (cat != null && (cat.equalsIgnoreCase("Handwritten notes") || cat.equalsIgnoreCase("Handwritten") || cat.equalsIgnoreCase("Drawing") || cat.equalsIgnoreCase("Drawings") || cat.equalsIgnoreCase("Sketch"))) {
            return true;
        }
        if (cat != null && !cat.trim().isEmpty() && !cat.equalsIgnoreCase("Default notebook") && !cat.equalsIgnoreCase("Favorites") && !cat.equalsIgnoreCase("Pinned Notes")) {
            return false;
        }
        String title = n.getTitle();
        String content = n.getContent();
        if (title != null && (title.toLowerCase().contains("drawing") || title.toLowerCase().contains("handwritten") || title.toLowerCase().contains("sketch") || title.contains("🎨"))) return true;
        if (content != null && (content.contains("DRAWING_PATH:") || content.contains("🎨") || content.toLowerCase().contains("handwritten sketch"))) return true;
        return false;
    }

    private void filterNotesByCategory(String category) {
        List<Note> filtered = new ArrayList<>();
        if (category == null || category.equalsIgnoreCase("All Notes")) {
            for (Note n : allNotesList) {
                if (!isNoteInTrash(n)) {
                    filtered.add(n);
                }
            }
        } else if (category.equalsIgnoreCase("Pinned Notes")) {
            for (Note n : allNotesList) {
                if (n.isPinned() && !isNoteInTrash(n)) {
                    filtered.add(n);
                }
            }
        } else if (category.equalsIgnoreCase("Favorites")) {
            for (Note n : allNotesList) {
                if ("Favorites".equalsIgnoreCase(n.getCategory()) && !isNoteInTrash(n)) {
                    filtered.add(n);
                }
            }
        } else if (category.equalsIgnoreCase("Handwritten notes") || category.equalsIgnoreCase("Handwritten") || category.equalsIgnoreCase("Drawing") || category.equalsIgnoreCase("Drawings")) {
            for (Note n : allNotesList) {
                if (isHandwrittenNote(n) && !isNoteInTrash(n)) {
                    filtered.add(n);
                }
            }
        } else if (category.equalsIgnoreCase("Default notebook")) {
            for (Note n : allNotesList) {
                if ((n.getCategory() == null || n.getCategory().trim().isEmpty() || n.getCategory().equalsIgnoreCase("Default notebook")) && !isNoteInTrash(n)) {
                    filtered.add(n);
                }
            }
        } else {
            for (Note n : allNotesList) {
                if (category.equalsIgnoreCase(n.getCategory()) && !isNoteInTrash(n)) {
                    filtered.add(n);
                }
            }
        }
        applySortingAndSetNotes(filtered);
        updateHeaderTitles(filtered.size());
        updateDeletedFoldersDisplay(category);
        renderHomeFoldersSection();

        View fab = findViewById(R.id.button_add_note);
        if (fab != null) {
            fab.setVisibility(View.VISIBLE);
        }
    }

    private void updateDeletedFoldersDisplay(String category) {
        View container = findViewById(R.id.layout_deleted_folders_container);
        if (container != null) container.setVisibility(View.GONE);
    }

    private void showTopOverflowMenu(View anchor) {
        androidx.appcompat.widget.PopupMenu popup = new androidx.appcompat.widget.PopupMenu(this, anchor);
        popup.getMenu().add("Toggle Grid");
        popup.getMenu().add("List View");
        // Export PDF removed per user request
        
        popup.setOnMenuItemClickListener(item -> {
            String title = item.getTitle().toString();
            if ("Toggle Grid".equals(title) || "Grid View".equals(title)) {
                isGridView = true;
                if (recyclerViewNotes != null) recyclerViewNotes.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(this, 2));
                return true;
            } else if ("List View".equals(title)) {
                isGridView = false;
                if (recyclerViewNotes != null) recyclerViewNotes.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(this, 1));
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void renderHomeFoldersSection() {
        LinearLayout folderContainer = findViewById(R.id.container_home_folders_list);
        View foldersSection = findViewById(R.id.layout_home_folders_section);
        TextView btnFoldersViewAll = findViewById(R.id.btn_home_folders_view_all);
        TextView btnRecentViewAll = findViewById(R.id.btn_recent_view_all);

        boolean isHome = (currentActiveCategory == null || currentActiveCategory.equalsIgnoreCase("All Notes") || currentActiveCategory.equalsIgnoreCase("Default notebook"));

        View recentHeaderRow = findViewById(R.id.layout_recent_header_row);
        if (recentHeaderRow != null) {
            recentHeaderRow.setVisibility(isHome ? View.VISIBLE : View.GONE);
        }

        TextView tvRecentHeader = findViewById(R.id.tv_others_header);
        if (tvRecentHeader != null) {
            tvRecentHeader.setText(isHome ? "Recent Notes" : currentActiveCategory);
        }

        if (btnFoldersViewAll != null) {
            btnFoldersViewAll.setOnClickListener(v -> openNavigationDrawer());
        }

        if (btnRecentViewAll != null) {
            btnRecentViewAll.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, AllNotesActivity.class);
                startActivity(intent);
            });
        }

        EditText etSearch = findViewById(R.id.et_home_search_bar);
        if (etSearch != null && etSearch.getTag() == null) {
            etSearch.setTag("initialized");
            etSearch.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    String query = s.toString().trim();
                    if (query.isEmpty()) {
                        applySortingAndSetNotes(allNotesList);
                    } else {
                        noteViewModel.searchNotes(query).observe(MainActivity.this, notes -> {
                            applySortingAndSetNotes(notes);
                        });
                    }
                }
                @Override public void afterTextChanged(android.text.Editable s) {}
            });
        }

        // isHome already defined at method start
        if (foldersSection != null) {
            foldersSection.setVisibility((isHome && isNotesTabActive) ? View.VISIBLE : View.GONE);
        }

        if (folderContainer == null || !isHome) return;
        folderContainer.removeAllViews();

        android.content.SharedPreferences prefs = getSharedPreferences("NotesAppPrefs", android.content.Context.MODE_PRIVATE);
        java.util.Set<String> savedCategories = prefs.getStringSet("custom_categories", new java.util.HashSet<>());
        java.util.Set<String> allCustomCats = new java.util.TreeSet<>(savedCategories);
        allCustomCats.add("Personal");
        allCustomCats.add("Work");

        allCustomCats.remove("Trash");
        allCustomCats.remove("Recently deleted");
        allCustomCats.remove("Favorites");
        allCustomCats.remove("Pinned Notes");
        allCustomCats.remove("Locked notes");
        allCustomCats.remove("Default notebook");
        allCustomCats.remove("Work Notes");
        allCustomCats.remove("Study");
        allCustomCats.remove("Study Notes");
        allCustomCats.remove("Work 💼");
        allCustomCats.remove("Personal 🏠");
        allCustomCats.remove("Study 📚");
        allCustomCats.remove("Ideas 💡");
        allCustomCats.remove("Friendship");
        allCustomCats.remove("friendship");

        java.util.Map<String, Integer> folderCounts = new java.util.HashMap<>();
        for (Note n : allNotesList) {
            if (!isNoteInTrash(n)) {
                if (isHandwrittenNote(n)) {
                    folderCounts.put("Handwritten notes", folderCounts.getOrDefault("Handwritten notes", 0) + 1);
                } else if (n.getCategory() != null && !n.getCategory().isEmpty()) {
                    folderCounts.put(n.getCategory(), folderCounts.getOrDefault(n.getCategory(), 0) + 1);
                }
            }
        }

        java.util.List<String> homeFolders = new java.util.ArrayList<>();
        homeFolders.add("Handwritten notes");
        homeFolders.add("Personal");
        for (String c : allCustomCats) {
            if (!c.equalsIgnoreCase("Handwritten notes") && !c.equalsIgnoreCase("Personal") && !c.equalsIgnoreCase("Handwritten") && !c.equalsIgnoreCase("Drawing") && !c.equalsIgnoreCase("Drawings")) {
                homeFolders.add(c);
            }
        }

        int[] folderColors = {
            android.graphics.Color.parseColor("#AB47BC"), // Purple for Handwritten notes
            android.graphics.Color.parseColor("#42A5F5"), // Blue
            android.graphics.Color.parseColor("#66BB6A"), // Green
            android.graphics.Color.parseColor("#FFA726"), // Orange
            android.graphics.Color.parseColor("#FFD54F")  // Yellow
        };

        int colorIdx = 0;
        for (String cat : homeFolders) {
            View card = getLayoutInflater().inflate(R.layout.item_home_folder_card, folderContainer, false);
            ImageView ivIcon = card.findViewById(R.id.iv_folder_card_icon);
            TextView tvName = card.findViewById(R.id.tv_folder_card_name);
            TextView tvCount = card.findViewById(R.id.tv_folder_card_count);

            int count = folderCounts.getOrDefault(cat, 0);
            if (tvName != null) tvName.setText(cat);
            if (tvCount != null) tvCount.setText(count + (count == 1 ? " note" : " notes"));

            int defaultColor = cat.equalsIgnoreCase("Handwritten notes") ? android.graphics.Color.parseColor("#AB47BC") : folderColors[colorIdx % folderColors.length];
            int color = prefs.getInt("folder_color_" + cat, defaultColor);
            if (ivIcon != null) ivIcon.setColorFilter(color);

            card.setOnClickListener(v -> {
                currentActiveCategory = cat;
                filterNotesByCategory(cat);
            });

            folderContainer.addView(card);
            colorIdx++;
        }
    }

    private void openNavigationDrawer() {
        if (drawerLayout == null) return;

        java.util.Map<String, Integer> categoryCounts = new java.util.HashMap<>();
        int pinnedCount = 0;
        int favoritesCount = 0;
        int activeNotesCount = 0;
        int recentlyDeletedCount = 0;
        int handwrittenCount = 0;
        
        for (Note note : allNotesList) {
            String cat = note.getCategory();
            if (isNoteInTrash(note)) {
                recentlyDeletedCount++;
                continue;
            }
            activeNotesCount++;
            if (note.isPinned()) {
                pinnedCount++;
            }
            if ("Favorites".equalsIgnoreCase(cat)) {
                favoritesCount++;
            }
            if (isHandwrittenNote(note)) {
                handwrittenCount++;
                categoryCounts.put("Handwritten notes", categoryCounts.getOrDefault("Handwritten notes", 0) + 1);
            } else if (cat != null && !cat.isEmpty()) {
                categoryCounts.put(cat, categoryCounts.getOrDefault(cat, 0) + 1);
            }
        }

        TextView tvAllNotes = findViewById(R.id.tv_count_all_notes);
        TextView tvPinned = findViewById(R.id.tv_count_pinned_notes);
        TextView tvFav = findViewById(R.id.tv_count_favorites);
        TextView tvRecentlyDeleted = findViewById(R.id.tv_count_recently_deleted);
        
        if (tvAllNotes != null) tvAllNotes.setText(String.valueOf(activeNotesCount));
        if (tvPinned != null) tvPinned.setText(String.valueOf(pinnedCount));
        if (tvFav != null) tvFav.setText(String.valueOf(favoritesCount));
        if (tvRecentlyDeleted != null) tvRecentlyDeleted.setText(String.valueOf(recentlyDeletedCount));

        View navAll = findViewById(R.id.nav_item_all_notes);
        if (navAll != null) navAll.setOnClickListener(v -> {
            drawerLayout.closeDrawer(androidx.core.view.GravityCompat.START);
            Intent intent = new Intent(MainActivity.this, AllNotesActivity.class);
            startActivity(intent);
        });

        View navPinned = findViewById(R.id.nav_item_pinned_notes);
        if (navPinned != null) navPinned.setOnClickListener(v -> {
            drawerLayout.closeDrawer(androidx.core.view.GravityCompat.START);
            currentActiveCategory = "Pinned Notes";
            filterNotesByCategory("Pinned Notes");
        });

        View navFav = findViewById(R.id.nav_item_favorites);
        if (navFav != null) navFav.setOnClickListener(v -> {
            drawerLayout.closeDrawer(androidx.core.view.GravityCompat.START);
            currentActiveCategory = "Favorites";
            filterNotesByCategory("Favorites");
        });

        View navRecentlyDeleted = findViewById(R.id.nav_item_recently_deleted);
        if (navRecentlyDeleted != null) navRecentlyDeleted.setOnClickListener(v -> {
            drawerLayout.closeDrawer(androidx.core.view.GravityCompat.START);
            Intent intent = new Intent(MainActivity.this, RecentlyDeletedActivity.class);
            startActivity(intent);
        });

        View navSettings = findViewById(R.id.nav_item_settings);
        if (navSettings != null) navSettings.setOnClickListener(v -> {
            drawerLayout.closeDrawer(androidx.core.view.GravityCompat.START);
            Intent intent = new Intent(this, SettingsActivity.class);
            startActivity(intent);
        });

        View btnNewFolder = findViewById(R.id.btn_nav_new_folder);
        if (btnNewFolder != null) btnNewFolder.setOnClickListener(v -> {
            drawerLayout.closeDrawer(androidx.core.view.GravityCompat.START);
            showCreateCategoryDialog();
        });

        android.content.SharedPreferences prefs = getSharedPreferences("NotesAppPrefs", android.content.Context.MODE_PRIVATE);
        java.util.Set<String> savedCategories = prefs.getStringSet("custom_categories", new java.util.HashSet<>());
        java.util.Set<String> allCustomCats = new java.util.TreeSet<>(savedCategories);
        allCustomCats.remove("Trash");
        allCustomCats.remove("Recently deleted");
        allCustomCats.remove("Favorites");
        allCustomCats.remove("Pinned Notes");
        allCustomCats.remove("Locked notes");
        allCustomCats.remove("Handwritten notes");
        allCustomCats.remove("Handwritten");
        allCustomCats.remove("Drawing");
        allCustomCats.remove("Drawings");
        allCustomCats.remove("Default notebook");
        allCustomCats.remove("Work Notes");
        allCustomCats.remove("Study");
        allCustomCats.remove("Study Notes");
        allCustomCats.remove("Work 💼");
        allCustomCats.remove("Personal 🏠");
        allCustomCats.remove("Study 📚");
        allCustomCats.remove("Ideas 💡");
        allCustomCats.remove("Friendship");
        allCustomCats.remove("friendship");
        allCustomCats.remove("College Notes");
        allCustomCats.add("Personal");
        allCustomCats.add("Work");

        for (String cat : categoryCounts.keySet()) {
            if (!cat.equalsIgnoreCase("Default notebook") && !cat.equalsIgnoreCase("All notes") && !cat.equalsIgnoreCase("All Notes") && !cat.equalsIgnoreCase("Favorites") && !cat.equalsIgnoreCase("Pinned Notes") && !cat.equalsIgnoreCase("Locked notes") && !cat.equalsIgnoreCase("Handwritten notes") && !cat.equalsIgnoreCase("Handwritten") && !cat.equalsIgnoreCase("Drawing") && !cat.equalsIgnoreCase("Recently deleted") && !cat.equalsIgnoreCase("Trash") && !cat.equalsIgnoreCase("Voice") && !cat.equalsIgnoreCase("Friendship") && !cat.equalsIgnoreCase("College Notes") && !cat.equalsIgnoreCase("Work Notes") && !cat.equalsIgnoreCase("Study") && !cat.equalsIgnoreCase("Study Notes")) {
                allCustomCats.add(cat);
            }
        }

        allCustomCats.remove("Work Notes");
        allCustomCats.remove("Study");
        allCustomCats.remove("Study Notes");

        android.content.SharedPreferences.Editor editor = prefs.edit();
        editor.putStringSet("custom_categories", new java.util.HashSet<>(allCustomCats));
        if (!prefs.contains("folder_color_Personal")) editor.putInt("folder_color_Personal", android.graphics.Color.parseColor("#42A5F5"));
        if (!prefs.contains("folder_color_Work")) editor.putInt("folder_color_Work", android.graphics.Color.parseColor("#4CAF50"));
        editor.apply();

        LinearLayout folderContainer = findViewById(R.id.layout_custom_folders_container);
        View layoutNoFolders = findViewById(R.id.layout_no_folders);
        
        if (folderContainer != null) {
            folderContainer.removeAllViews();
            java.util.List<String> drawerFolders = new java.util.ArrayList<>();
            drawerFolders.add("Handwritten notes");
            drawerFolders.add("Personal");
            for (String c : allCustomCats) {
                if (!c.equalsIgnoreCase("Handwritten notes") && !c.equalsIgnoreCase("Personal") && !c.equalsIgnoreCase("Handwritten") && !c.equalsIgnoreCase("Drawing") && !c.equalsIgnoreCase("Drawings")) {
                    drawerFolders.add(c);
                }
            }
            if (layoutNoFolders != null) layoutNoFolders.setVisibility(View.GONE);
            for (String cat : drawerFolders) {
                int count = categoryCounts.getOrDefault(cat, 0);
                View foldView = getLayoutInflater().inflate(R.layout.item_nav_folder, folderContainer, false);
                ImageView ivIcon = foldView.findViewById(R.id.iv_folder_icon);
                if (ivIcon != null) {
                    int fColor = prefs.getInt("folder_color_" + cat, cat.equalsIgnoreCase("Handwritten notes") ? android.graphics.Color.parseColor("#AB47BC") : android.graphics.Color.parseColor("#FF5722"));
                    ivIcon.setColorFilter(fColor);
                }
                TextView tvName = foldView.findViewById(R.id.tv_folder_name);
                TextView tvCount = foldView.findViewById(R.id.tv_folder_count);
                if (tvName != null) tvName.setText(cat);
                if (tvCount != null) tvCount.setText(String.valueOf(count));
                if (cat.equalsIgnoreCase(currentActiveCategory)) {
                    if (tvName != null) {
                        tvName.setTextColor(android.graphics.Color.parseColor("#FFC107"));
                        tvName.setTypeface(null, Typeface.BOLD);
                    }
                }
                foldView.setOnClickListener(v -> {
                    drawerLayout.closeDrawer(androidx.core.view.GravityCompat.START);
                    currentActiveCategory = cat;
                    filterNotesByCategory(cat);
                });
                ImageView ivMore = foldView.findViewById(R.id.iv_folder_more);
                if (cat.equalsIgnoreCase("Handwritten notes")) {
                    if (ivMore != null) ivMore.setVisibility(View.INVISIBLE);
                    foldView.setOnLongClickListener(null);
                    foldView.setLongClickable(false);
                } else {
                    foldView.setOnLongClickListener(v -> {
                        showFolderOptionsDialog(cat);
                        return true;
                    });
                    if (ivMore != null) {
                        ivMore.setVisibility(View.VISIBLE);
                        ivMore.setOnClickListener(v -> showFolderOptionsDialog(cat));
                    }
                }
                folderContainer.addView(foldView);
            }
        }

        drawerLayout.openDrawer(androidx.core.view.GravityCompat.START);
    }

    private void showFolderOptionsDialog(String folderName) {
        androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_folder_options, null);
        builder.setView(dialogView);
        androidx.appcompat.app.AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        TextView tvTitle = dialogView.findViewById(R.id.tv_options_title);
        if (tvTitle != null) tvTitle.setText(folderName);

        View btnRename = dialogView.findViewById(R.id.btn_option_rename);
        View btnDelete = dialogView.findViewById(R.id.btn_option_delete);
        View btnMove = dialogView.findViewById(R.id.btn_option_move);

        if (btnRename != null) {
            btnRename.setOnClickListener(v -> {
                dialog.dismiss();
                renameFolderDialog(folderName);
            });
        }
        if (btnDelete != null) {
            btnDelete.setOnClickListener(v -> {
                dialog.dismiss();
                deleteFolderConfirmation(folderName);
            });
        }
        if (btnMove != null) {
            btnMove.setOnClickListener(v -> {
                dialog.dismiss();
                showBulkMoveDialog(folderName);
            });
        }

        dialog.show();
    }

    private void showBulkMoveDialog(String sourceFolder) {
        android.content.SharedPreferences prefs = getSharedPreferences("NotesAppPrefs", android.content.Context.MODE_PRIVATE);
        java.util.Set<String> saved = new java.util.TreeSet<>(prefs.getStringSet("custom_categories", new java.util.HashSet<>()));
        saved.remove(sourceFolder);
        java.util.List<String> destList = new java.util.ArrayList<>(saved);
        destList.add(0, "Default notebook");

        String[] destArray = new String[destList.size()];
        for (int i = 0; i < destList.size(); i++) {
            destArray[i] = "Default notebook".equalsIgnoreCase(destList.get(i)) ? "All Notes" : destList.get(i);
        }

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Move notes from '" + sourceFolder + "' to:")
                .setItems(destArray, (dialog, which) -> {
                    String targetCat = destList.get(which);
                    int count = 0;
                    for (Note n : allNotesList) {
                        if (sourceFolder.equalsIgnoreCase(n.getCategory())) {
                            n.setCategory(targetCat);
                            noteViewModel.update(n);
                            count++;
                        }
                    }
                    Toast.makeText(this, "✅ Moved " + count + " notes to " + destArray[which], Toast.LENGTH_SHORT).show();
                    openNavigationDrawer();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showBulkMoveSelectedNotesDialog(List<Note> selectedNotes) {
        android.content.SharedPreferences prefs = getSharedPreferences("NotesAppPrefs", android.content.Context.MODE_PRIVATE);
        java.util.Set<String> savedCategories = prefs.getStringSet("custom_categories", new java.util.HashSet<>());
        java.util.TreeSet<String> cleanSet = new java.util.TreeSet<>(savedCategories);
        cleanSet.remove("Trash");
        cleanSet.remove("Recently deleted");
        cleanSet.remove("Favorites");
        cleanSet.remove("Pinned Notes");
        cleanSet.remove("Locked notes");
        cleanSet.remove("Default notebook");
        cleanSet.remove("Work Notes");
        cleanSet.remove("Study");
        cleanSet.remove("Study Notes");
        cleanSet.remove("Work 💼");
        cleanSet.remove("Personal 🏠");
        cleanSet.remove("Study 📚");
        cleanSet.remove("Ideas 💡");
        cleanSet.remove("Friendship");
        cleanSet.remove("friendship");
        cleanSet.remove("College Notes");
        cleanSet.add("Personal");
        cleanSet.add("Work");

        java.util.List<String> folderList = new java.util.ArrayList<>();
        folderList.add("Default notebook");
        folderList.add("Handwritten notes");
        folderList.add("Personal");
        for (String c : cleanSet) {
            if (!c.equalsIgnoreCase("Handwritten notes") && !c.equalsIgnoreCase("Personal") && !c.equalsIgnoreCase("Handwritten") && !c.equalsIgnoreCase("Drawing") && !c.equalsIgnoreCase("Drawings")) {
                folderList.add(c);
            }
        }

        final String[] tempSelectedCategory = { "Default notebook" };
        if (selectedNotes.size() == 1 && selectedNotes.get(0).getCategory() != null && !selectedNotes.get(0).getCategory().isEmpty()) {
            tempSelectedCategory[0] = selectedNotes.get(0).getCategory();
        }

        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_move_to_folder, null);
        dialog.setContentView(dialogView);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dialog.getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        LinearLayout listContainer = dialogView.findViewById(R.id.layout_folders_list);
        java.util.List<ImageView> radioButtons = new java.util.ArrayList<>();
        java.util.List<TextView> folderTextViews = new java.util.ArrayList<>();

        for (int i = 0; i < folderList.size(); i++) {
            final String fName = folderList.get(i);
            View rowView = getLayoutInflater().inflate(R.layout.item_move_folder_row, listContainer, false);
            TextView tvName = rowView.findViewById(R.id.tv_folder_name);
            ImageView ivIcon = rowView.findViewById(R.id.iv_folder_icon);
            ImageView ivRadio = rowView.findViewById(R.id.iv_radio_button);

            String displayName = "Default notebook".equalsIgnoreCase(fName) ? "All Notes" : fName;
            if (tvName != null) {
                tvName.setText(displayName);
                folderTextViews.add(tvName);
            }
            if (ivRadio != null) {
                radioButtons.add(ivRadio);
            }

            if ("Default notebook".equalsIgnoreCase(fName)) {
                if (ivIcon != null) ivIcon.setColorFilter(android.graphics.Color.parseColor("#FFC107"));
            } else {
                int fColor = prefs.getInt("folder_color_" + fName, android.graphics.Color.parseColor("#FFC107"));
                if (ivIcon != null) ivIcon.setColorFilter(fColor);
            }

            boolean isSelected = fName.equalsIgnoreCase(tempSelectedCategory[0]) || ("Default notebook".equalsIgnoreCase(fName) && "All Notes".equalsIgnoreCase(tempSelectedCategory[0]));
            if (isSelected) {
                if (ivRadio != null) ivRadio.setImageResource(R.drawable.ic_radio_selected_yellow);
                if (tvName != null) {
                    tvName.setTextColor(android.graphics.Color.parseColor("#FFC107"));
                    tvName.setTypeface(null, android.graphics.Typeface.BOLD);
                }
            } else {
                if (ivRadio != null) ivRadio.setImageResource(R.drawable.ic_radio_unselected);
                if (tvName != null) {
                    tvName.setTextColor(android.graphics.Color.parseColor("#FFFFFF"));
                    tvName.setTypeface(null, android.graphics.Typeface.NORMAL);
                }
            }

            final int idx = i;
            rowView.setOnClickListener(v -> {
                tempSelectedCategory[0] = fName;
                for (int j = 0; j < radioButtons.size(); j++) {
                    ImageView radio = radioButtons.get(j);
                    TextView text = folderTextViews.get(j);
                    if (j == idx) {
                        if (radio != null) radio.setImageResource(R.drawable.ic_radio_selected_yellow);
                        if (text != null) {
                            text.setTextColor(android.graphics.Color.parseColor("#FFC107"));
                            text.setTypeface(null, android.graphics.Typeface.BOLD);
                        }
                    } else {
                        if (radio != null) radio.setImageResource(R.drawable.ic_radio_unselected);
                        if (text != null) {
                            text.setTextColor(android.graphics.Color.parseColor("#FFFFFF"));
                            text.setTypeface(null, android.graphics.Typeface.NORMAL);
                        }
                    }
                }
            });

            listContainer.addView(rowView);
        }

        View newFolderRow = getLayoutInflater().inflate(R.layout.item_move_folder_row, listContainer, false);
        TextView tvNew = newFolderRow.findViewById(R.id.tv_folder_name);
        ImageView ivNewIcon = newFolderRow.findViewById(R.id.iv_folder_icon);
        ImageView ivNewRadio = newFolderRow.findViewById(R.id.iv_radio_button);
        if (tvNew != null) {
            tvNew.setText("➕ Create New Folder...");
            tvNew.setTextColor(android.graphics.Color.parseColor("#FF9800"));
        }
        if (ivNewIcon != null) ivNewIcon.setColorFilter(android.graphics.Color.parseColor("#FF9800"));
        if (ivNewRadio != null) ivNewRadio.setVisibility(View.INVISIBLE);
        newFolderRow.setOnClickListener(v -> {
            dialog.dismiss();
            showCreateCategoryDialogForMove(selectedNotes);
        });
        listContainer.addView(newFolderRow);

        dialogView.findViewById(R.id.btn_move_cancel).setOnClickListener(v -> dialog.dismiss());
        dialogView.findViewById(R.id.btn_move_confirm).setOnClickListener(v -> {
            String targetCategory = tempSelectedCategory[0];
            String displayCatName = "Default notebook".equalsIgnoreCase(targetCategory) ? "All Notes" : targetCategory;
            for (Note n : selectedNotes) {
                n.setCategory(targetCategory);
                noteViewModel.update(n);
            }
            Toast.makeText(this, "📁 Moved " + selectedNotes.size() + (selectedNotes.size() == 1 ? " note" : " notes") + " to " + displayCatName, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            adapter.endSelectionMode();
            filterNotesByCategory(currentActiveCategory);
        });

        dialog.show();
    }

    private void showCreateCategoryDialogForMove(List<Note> selectedNotes) {
        selectedFolderColor = android.graphics.Color.parseColor("#4CAF50");
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_create_folder, null);
        dialog.setContentView(dialogView);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dialog.getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        EditText etName = dialogView.findViewById(R.id.et_folder_name);
        View[] checkViews = {
            dialogView.findViewById(R.id.iv_check_pink),
            dialogView.findViewById(R.id.iv_check_orange),
            dialogView.findViewById(R.id.iv_check_yellow),
            dialogView.findViewById(R.id.iv_check_green),
            dialogView.findViewById(R.id.iv_check_blue),
            dialogView.findViewById(R.id.iv_check_purple),
            dialogView.findViewById(R.id.iv_check_grey)
        };

        int[] colors = {
            android.graphics.Color.parseColor("#FF7043"),
            android.graphics.Color.parseColor("#FF9800"),
            android.graphics.Color.parseColor("#FFD54F"),
            android.graphics.Color.parseColor("#4CAF50"),
            android.graphics.Color.parseColor("#42A5F5"),
            android.graphics.Color.parseColor("#AB47BC"),
            android.graphics.Color.parseColor("#9E9E9E")
        };

        int[] containerIds = {
            R.id.container_color_pink,
            R.id.container_color_orange,
            R.id.container_color_yellow,
            R.id.container_color_green,
            R.id.container_color_blue,
            R.id.container_color_purple,
            R.id.container_color_grey
        };

        for (int i = 0; i < containerIds.length; i++) {
            final int index = i;
            dialogView.findViewById(containerIds[i]).setOnClickListener(v -> {
                selectedFolderColor = colors[index];
                for (View check : checkViews) {
                    if (check != null) check.setVisibility(View.GONE);
                }
                if (checkViews[index] != null) checkViews[index].setVisibility(View.VISIBLE);
            });
        }

        dialogView.findViewById(R.id.btn_dialog_cancel).setOnClickListener(v -> dialog.dismiss());
        dialogView.findViewById(R.id.btn_dialog_create).setOnClickListener(v -> {
            String newCat = etName.getText().toString().trim();
            if (!newCat.isEmpty()) {
                android.content.SharedPreferences prefs = getSharedPreferences("NotesAppPrefs", android.content.Context.MODE_PRIVATE);
                java.util.Set<String> saved = new java.util.HashSet<>(prefs.getStringSet("custom_categories", new java.util.HashSet<>()));
                saved.remove("Work Notes");
                saved.remove("Study");
                saved.remove("Study Notes");
                saved.remove("Work 💼");
                saved.remove("Personal 🏠");
                saved.remove("Study 📚");
                saved.remove("Ideas 💡");
                saved.remove("Friendship");
                saved.remove("friendship");
                saved.remove("College Notes");
                saved.add(newCat);
                prefs.edit().putStringSet("custom_categories", saved)
                     .putInt("folder_color_" + newCat, selectedFolderColor)
                     .apply();
                for (Note n : selectedNotes) {
                    n.setCategory(newCat);
                    noteViewModel.update(n);
                }
                Toast.makeText(this, "✅ Created folder '" + newCat + "' and moved " + selectedNotes.size() + (selectedNotes.size() == 1 ? " note!" : " notes!"), Toast.LENGTH_SHORT).show();
                currentActiveCategory = newCat;
                filterNotesByCategory(newCat);
                dialog.dismiss();
                adapter.endSelectionMode();
            } else {
                Toast.makeText(this, "Folder name cannot be empty", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.show();
    }

    private void renameFolderDialog(String oldName) {
        final EditText input = new EditText(this);
        input.setText(oldName);
        input.setTextColor(android.graphics.Color.WHITE);
        input.setPadding(40, 40, 40, 40);
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Rename Folder")
                .setView(input)
                .setPositiveButton("Rename", (dialog, which) -> {
                    String newName = input.getText().toString().trim();
                    if (!newName.isEmpty() && !newName.equalsIgnoreCase(oldName)) {
                        android.content.SharedPreferences prefs = getSharedPreferences("NotesAppPrefs", android.content.Context.MODE_PRIVATE);
                        java.util.Set<String> saved = new java.util.HashSet<>(prefs.getStringSet("custom_categories", new java.util.HashSet<>()));
                        saved.remove(oldName);
                        saved.add(newName);
                        int color = prefs.getInt("folder_color_" + oldName, android.graphics.Color.parseColor("#4CAF50"));
                        prefs.edit().putStringSet("custom_categories", saved)
                             .remove("folder_color_" + oldName)
                             .putInt("folder_color_" + newName, color)
                             .apply();

                        for (Note n : allNotesList) {
                            if (oldName.equalsIgnoreCase(n.getCategory())) {
                                n.setCategory(newName);
                                noteViewModel.update(n);
                            }
                        }
                        if (oldName.equalsIgnoreCase(currentActiveCategory)) {
                            currentActiveCategory = newName;
                            filterNotesByCategory(newName);
                        }
                        Toast.makeText(this, "✅ Folder renamed to '" + newName + "'", Toast.LENGTH_SHORT).show();
                        openNavigationDrawer();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteFolderConfirmation(String folderName) {
        androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_delete_folder, null);
        builder.setView(dialogView);
        androidx.appcompat.app.AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        View btnCancel = dialogView.findViewById(R.id.btn_delete_cancel);
        View btnConfirm = dialogView.findViewById(R.id.btn_delete_confirm);

        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }
        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> {
                dialog.dismiss();
                android.content.SharedPreferences prefs = getSharedPreferences("NotesAppPrefs", android.content.Context.MODE_PRIVATE);
                java.util.Set<String> saved = new java.util.HashSet<>(prefs.getStringSet("custom_categories", new java.util.HashSet<>()));
                saved.remove(folderName);
                prefs.edit().putStringSet("custom_categories", saved)
                     .remove("folder_color_" + folderName)
                     .apply();

                for (Note n : allNotesList) {
                    if (folderName.equalsIgnoreCase(n.getCategory())) {
                        n.setCategory("Recently deleted");
                        n.setPinned(false);
                        noteViewModel.update(n);
                    }
                }
                if (folderName.equalsIgnoreCase(currentActiveCategory)) {
                    currentActiveCategory = "All Notes";
                    filterNotesByCategory("All Notes");
                }
                Toast.makeText(this, "Folder '" + folderName + "' and its notes deleted", Toast.LENGTH_SHORT).show();
                openNavigationDrawer();
            });
        }

        dialog.show();
    }

    private int selectedFolderColor = android.graphics.Color.parseColor("#4CAF50");

    private void showCreateCategoryDialog() {
        selectedFolderColor = android.graphics.Color.parseColor("#4CAF50");
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_create_folder, null);
        dialog.setContentView(dialogView);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dialog.getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        EditText etName = dialogView.findViewById(R.id.et_folder_name);
        View[] checkViews = {
            dialogView.findViewById(R.id.iv_check_pink),
            dialogView.findViewById(R.id.iv_check_orange),
            dialogView.findViewById(R.id.iv_check_yellow),
            dialogView.findViewById(R.id.iv_check_green),
            dialogView.findViewById(R.id.iv_check_blue),
            dialogView.findViewById(R.id.iv_check_purple),
            dialogView.findViewById(R.id.iv_check_grey)
        };

        int[] colors = {
            android.graphics.Color.parseColor("#FF7043"),
            android.graphics.Color.parseColor("#FF9800"),
            android.graphics.Color.parseColor("#FFD54F"),
            android.graphics.Color.parseColor("#4CAF50"),
            android.graphics.Color.parseColor("#42A5F5"),
            android.graphics.Color.parseColor("#AB47BC"),
            android.graphics.Color.parseColor("#9E9E9E")
        };

        int[] containerIds = {
            R.id.container_color_pink,
            R.id.container_color_orange,
            R.id.container_color_yellow,
            R.id.container_color_green,
            R.id.container_color_blue,
            R.id.container_color_purple,
            R.id.container_color_grey
        };

        for (int i = 0; i < containerIds.length; i++) {
            final int index = i;
            dialogView.findViewById(containerIds[i]).setOnClickListener(v -> {
                selectedFolderColor = colors[index];
                for (View check : checkViews) {
                    if (check != null) check.setVisibility(View.GONE);
                }
                if (checkViews[index] != null) checkViews[index].setVisibility(View.VISIBLE);
            });
        }

        dialogView.findViewById(R.id.btn_dialog_cancel).setOnClickListener(v -> dialog.dismiss());
        dialogView.findViewById(R.id.btn_dialog_create).setOnClickListener(v -> {
            String newCat = etName.getText().toString().trim();
            if (!newCat.isEmpty()) {
                android.content.SharedPreferences prefs = getSharedPreferences("NotesAppPrefs", android.content.Context.MODE_PRIVATE);
                java.util.Set<String> saved = new java.util.HashSet<>(prefs.getStringSet("custom_categories", new java.util.HashSet<>()));
                saved.remove("Work Notes");
                saved.remove("Study");
                saved.remove("Study Notes");
                saved.remove("Work 💼");
                saved.remove("Personal 🏠");
                saved.remove("Study 📚");
                saved.remove("Ideas 💡");
                saved.remove("Friendship");
                saved.remove("friendship");
                saved.remove("College Notes");
                saved.add(newCat);
                prefs.edit().putStringSet("custom_categories", saved)
                     .putInt("folder_color_" + newCat, selectedFolderColor)
                     .apply();
                Toast.makeText(this, "✅ Folder '" + newCat + "' created!", Toast.LENGTH_SHORT).show();
                currentActiveCategory = newCat;
                filterNotesByCategory(newCat);
                dialog.dismiss();
                if (drawerLayout != null) {
                    openNavigationDrawer();
                }
            } else {
                Toast.makeText(this, "Folder name cannot be empty", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.show();
    }

    private void showHomeScreenColorPicker(List<Note> selectedNotes, androidx.appcompat.view.ActionMode mode) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Choose Card Color");
        final String[] colorNames = {
            "Default (Dark Theme)", 
            "Warm Yellow", 
            "Soft Red / Coral", 
            "Sky Blue", 
            "Mint Green", 
            "Lavender Purple", 
            "Golden Amber", 
            "Rose Pink", 
            "Warm Mocha"
        };
        final String[] colorCodes = {
            "", 
            "#FFF9C4", 
            "#FFCDD2", 
            "#BBDEFB", 
            "#C8E6C9", 
            "#E1BEE7", 
            "#FFE082", 
            "#F8BBD0", 
            "#D7CCC8"
        };
        builder.setItems(colorNames, (dialog, which) -> {
            String newColor = colorCodes[which];
            for (Note n : selectedNotes) {
                n.setColor(newColor);
                noteViewModel.update(n);
            }
            String colorMsg = (selectedNotes.size() == 1 ? "Color updated for 1 note!" : "Color updated for " + selectedNotes.size() + " notes!");
            showCustomSnackbar(recyclerViewNotes, colorMsg, null, null);
            mode.finish();
        });
        builder.show();
    }

    private void showUnlockDialog(Note note) {
        android.app.Dialog dialog = new android.app.Dialog(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_unlock_note, null);
        dialog.setContentView(dialogView);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dialog.getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        TextView dot1 = dialogView.findViewById(R.id.unlock_dot_1);
        TextView dot2 = dialogView.findViewById(R.id.unlock_dot_2);
        TextView dot3 = dialogView.findViewById(R.id.unlock_dot_3);
        TextView dot4 = dialogView.findViewById(R.id.unlock_dot_4);
        TextView tvError = dialogView.findViewById(R.id.tv_unlock_error);
        TextView btnCancel = dialogView.findViewById(R.id.btn_cancel_unlock);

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
                String targetPin = (note.getPin() != null && !note.getPin().isEmpty()) ? note.getPin() : "1234";
                if (pinBuffer.toString().equals(targetPin)) {
                    dialog.dismiss();
                    openNoteEditor(note);
                } else {
                    if (tvError != null) tvError.setVisibility(View.VISIBLE);
                    pinBuffer.setLength(0);
                    if (dot1 != null) {
                        dot1.postDelayed(() -> {
                            if (dot1 != null) { dot1.setText(""); dot1.setBackgroundResource(R.drawable.bg_pin_box_selected); }
                            if (dot2 != null) { dot2.setText(""); dot2.setBackgroundResource(R.drawable.bg_pin_box_unselected); }
                            if (dot3 != null) { dot3.setText(""); dot3.setBackgroundResource(R.drawable.bg_pin_box_unselected); }
                            if (dot4 != null) { dot4.setText(""); dot4.setBackgroundResource(R.drawable.bg_pin_box_unselected); }
                        }, 400);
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
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }

    private void showLockNoteDialogForSelection(List<Note> sel) {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        View view = getLayoutInflater().inflate(R.layout.dialog_lock_note, null);
        dialog.setContentView(view);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dialog.getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        TextView box1 = view.findViewById(R.id.pin_box_1);
        TextView box2 = view.findViewById(R.id.pin_box_2);
        TextView box3 = view.findViewById(R.id.pin_box_3);
        TextView box4 = view.findViewById(R.id.pin_box_4);
        android.widget.EditText etHidden = view.findViewById(R.id.et_hidden_pin_input);

        TextView btnCancel = view.findViewById(R.id.btn_cancel_lock);
        TextView btnLock = view.findViewById(R.id.btn_confirm_lock);

        final StringBuilder currentPin = new StringBuilder();

        Runnable updatePinBoxes = () -> {
            int len = currentPin.length();
            if (box1 != null) {
                box1.setText(len >= 1 ? "•" : "");
                box1.setBackgroundResource(len == 0 ? R.drawable.bg_pin_box_selected : R.drawable.bg_pin_box_unselected);
            }
            if (box2 != null) {
                box2.setText(len >= 2 ? "•" : "");
                box2.setBackgroundResource(len == 1 ? R.drawable.bg_pin_box_selected : R.drawable.bg_pin_box_unselected);
            }
            if (box3 != null) {
                box3.setText(len >= 3 ? "•" : "");
                box3.setBackgroundResource(len == 2 ? R.drawable.bg_pin_box_selected : R.drawable.bg_pin_box_unselected);
            }
            if (box4 != null) {
                box4.setText(len >= 4 ? "•" : "");
                box4.setBackgroundResource(len == 3 ? R.drawable.bg_pin_box_selected : R.drawable.bg_pin_box_unselected);
            }
        };

        updatePinBoxes.run();

        if (etHidden != null) {
            etHidden.requestFocus();
            etHidden.postDelayed(() -> {
                android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(etHidden, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            }, 200);

            etHidden.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    currentPin.setLength(0);
                    currentPin.append(s);
                    updatePinBoxes.run();
                }
                @Override public void afterTextChanged(android.text.Editable s) {}
            });
        }

        if (btnCancel != null) btnCancel.setOnClickListener(v -> dialog.dismiss());

        if (btnLock != null) {
            btnLock.setOnClickListener(v -> {
                if (currentPin.length() < 4) {
                    android.widget.Toast.makeText(this, "Please enter a 4-digit PIN", android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                String pin = currentPin.toString();
                for (Note n : sel) {
                    n.setLocked(true);
                    n.setPin(pin);
                    noteViewModel.update(n);
                }
                dialog.dismiss();
                showNoteLockStatusToast(true, sel.size());
                adapter.endSelectionMode();
            });
        }

        dialog.show();
    }

    private void showUnlockDialogForRemovingLock(List<Note> sel) {
        android.app.Dialog dialog = new android.app.Dialog(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_unlock_note, null);
        dialog.setContentView(dialogView);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dialog.getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        TextView tvTitle = dialogView.findViewById(R.id.tv_pin_title);
        TextView tvSubtitle = dialogView.findViewById(R.id.tv_pin_subtitle);
        if (tvTitle != null) tvTitle.setText("Unlock Note");
        if (tvSubtitle != null) tvSubtitle.setText("Enter 4-digit PIN to unlock\nselected notes");

        TextView dot1 = dialogView.findViewById(R.id.unlock_dot_1);
        TextView dot2 = dialogView.findViewById(R.id.unlock_dot_2);
        TextView dot3 = dialogView.findViewById(R.id.unlock_dot_3);
        TextView dot4 = dialogView.findViewById(R.id.unlock_dot_4);
        TextView tvError = dialogView.findViewById(R.id.tv_unlock_error);
        TextView btnCancel = dialogView.findViewById(R.id.btn_cancel_unlock);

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
                String targetPin = (sel.get(0).getPin() != null && !sel.get(0).getPin().isEmpty()) ? sel.get(0).getPin() : "1234";
                if (pinBuffer.toString().equals(targetPin)) {
                    dialog.dismiss();
                    for (Note n : sel) {
                        n.setLocked(false);
                        n.setPin("");
                        if (n.getCategory() != null && n.getCategory().equalsIgnoreCase("Locked notes")) {
                            n.setCategory("Default notebook");
                        }
                        noteViewModel.update(n);
                    }
                    showNoteLockStatusToast(false, sel.size());
                    adapter.endSelectionMode();
                } else {
                    if (tvError != null) tvError.setVisibility(View.VISIBLE);
                    pinBuffer.setLength(0);
                    if (dot1 != null) {
                        dot1.postDelayed(() -> {
                            if (dot1 != null) { dot1.setText(""); dot1.setBackgroundResource(R.drawable.bg_pin_box_selected); }
                            if (dot2 != null) { dot2.setText(""); dot2.setBackgroundResource(R.drawable.bg_pin_box_unselected); }
                            if (dot3 != null) { dot3.setText(""); dot3.setBackgroundResource(R.drawable.bg_pin_box_unselected); }
                            if (dot4 != null) { dot4.setText(""); dot4.setBackgroundResource(R.drawable.bg_pin_box_unselected); }
                        }, 400);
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
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }

    private void showNoteLockStatusToast(boolean locked, int count) {
        android.widget.Toast toast = new android.widget.Toast(this);
        View bannerView = getLayoutInflater().inflate(R.layout.layout_locked_success_toast, null);
        android.widget.ImageView ivIcon = bannerView.findViewById(R.id.iv_toast_icon);
        TextView tvMsg = bannerView.findViewById(R.id.tv_toast_message);
        if (ivIcon != null) {
            ivIcon.setImageResource(locked ? R.drawable.ic_lock_outline : R.drawable.ic_unlock_outline);
        }
        if (tvMsg != null) {
            String action = locked ? "locked" : "unlocked";
            tvMsg.setText(count == 1 ? "Note " + action + " successfully" : count + " notes " + action + " successfully");
        }
        toast.setView(bannerView);
        toast.setDuration(android.widget.Toast.LENGTH_SHORT);
        toast.setGravity(android.view.Gravity.BOTTOM | android.view.Gravity.CENTER_HORIZONTAL, 0, (int) (100 * getResources().getDisplayMetrics().density));
        toast.show();
    }

    private void showAppLockDialog() {
        android.app.Dialog dialog = new android.app.Dialog(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_unlock_note, null);
        dialog.setContentView(dialogView);
        dialog.setCancelable(false);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dialog.getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        TextView tvTitle = dialogView.findViewById(R.id.tv_pin_title);
        TextView tvSubtitle = dialogView.findViewById(R.id.tv_pin_subtitle);
        TextView dot1 = dialogView.findViewById(R.id.unlock_dot_1);
        TextView dot2 = dialogView.findViewById(R.id.unlock_dot_2);
        TextView dot3 = dialogView.findViewById(R.id.unlock_dot_3);
        TextView dot4 = dialogView.findViewById(R.id.unlock_dot_4);
        TextView tvError = dialogView.findViewById(R.id.tv_unlock_error);
        TextView btnCancel = dialogView.findViewById(R.id.btn_cancel_unlock);

        if (tvTitle != null) tvTitle.setText("App Locked");
        if (tvSubtitle != null) tvSubtitle.setText("Enter 4-digit security PIN to access the app");
        if (btnCancel != null) btnCancel.setText("EXIT APP");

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
                android.content.SharedPreferences settingsPrefs = getSharedPreferences("settings", MODE_PRIVATE);
                String targetPin = settingsPrefs.getString("master_pin", "1234");
                if (pinBuffer.toString().equals(targetPin)) {
                    dialog.dismiss();
                } else {
                    if (tvError != null) tvError.setVisibility(View.VISIBLE);
                    pinBuffer.setLength(0);
                    if (dot1 != null) {
                        dot1.postDelayed(() -> {
                            if (dot1 != null) { dot1.setText(""); dot1.setBackgroundResource(R.drawable.bg_pin_box_selected); }
                            if (dot2 != null) { dot2.setText(""); dot2.setBackgroundResource(R.drawable.bg_pin_box_unselected); }
                            if (dot3 != null) { dot3.setText(""); dot3.setBackgroundResource(R.drawable.bg_pin_box_unselected); }
                            if (dot4 != null) { dot4.setText(""); dot4.setBackgroundResource(R.drawable.bg_pin_box_unselected); }
                        }, 400);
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
                finish();
            });
        }

        dialog.setOnKeyListener((dialogInterface, keyCode, event) -> {
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK) {
                finish();
                return true;
            }
            return false;
        });

        dialog.show();
    }

    private void showCustomSnackbar(View view, String message, String actionText, View.OnClickListener actionListener) {
        if (view == null) return;
        if (actionText == null || actionListener == null) {
            Toast.makeText(view.getContext(), message, Toast.LENGTH_SHORT).show();
            return;
        }
        Snackbar snackbar = Snackbar.make(view, message, Snackbar.LENGTH_LONG);
        snackbar.setBackgroundTint(android.graphics.Color.parseColor("#14141A"));
        snackbar.setTextColor(android.graphics.Color.parseColor("#FFFFFF"));
        snackbar.setAction(actionText, actionListener);
        snackbar.setActionTextColor(android.graphics.Color.parseColor("#C084FC"));
        snackbar.show();
    }
}

