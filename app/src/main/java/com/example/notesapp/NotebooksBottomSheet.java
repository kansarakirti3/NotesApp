package com.example.notesapp;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.example.notesapp.viewmodel.NoteViewModel;

public class NotebooksBottomSheet extends BottomSheetDialogFragment {

    private NoteViewModel noteViewModel;
    private TextView tvAllNotesCount;
    private TextView tvDefaultNotebookCount;

    public NotebooksBottomSheet() {
        // Required empty public constructor
    }

    @Override
    public int getTheme() {
        return R.style.BottomSheetDialogTheme;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.layout_notebooks_sheet, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvAllNotesCount = view.findViewById(R.id.tv_all_notes_count);
        tvDefaultNotebookCount = view.findViewById(R.id.tv_default_notebook_count);

        ImageView btnClose = view.findViewById(R.id.btn_close_sheet);
        btnClose.setOnClickListener(v -> dismiss());

        noteViewModel = new ViewModelProvider(requireActivity()).get(NoteViewModel.class);

        noteViewModel.getAllNotes().observe(getViewLifecycleOwner(), notes -> {
            if (notes != null) {
                tvAllNotesCount.setText(String.valueOf(notes.size()));
                int hwCount = 0;
                if (requireActivity() instanceof MainActivity) {
                    for (com.example.notesapp.data.Note n : notes) {
                        if (((MainActivity) requireActivity()).isHandwrittenNote(n)) {
                            hwCount++;
                        }
                    }
                }
                TextView tvHw = view.findViewById(R.id.tv_handwritten_notes_count);
                if (tvHw != null) tvHw.setText(String.valueOf(hwCount));
            }
        });
        
        noteViewModel.getNotesByCategory("").observe(getViewLifecycleOwner(), notes -> {
            if (notes != null) {
                tvDefaultNotebookCount.setText(String.valueOf(notes.size()));
            }
        });

        View layoutAllNotes = view.findViewById(R.id.layout_all_notes);
        if (layoutAllNotes != null) {
            layoutAllNotes.setOnClickListener(v -> {
                if (requireActivity() instanceof MainActivity) {
                    ((MainActivity) requireActivity()).selectCategory("All notes");
                }
                dismiss();
            });
        }

        View layoutDefaultNotebook = view.findViewById(R.id.layout_default_notebook);
        if (layoutDefaultNotebook != null) {
            layoutDefaultNotebook.setOnClickListener(v -> {
                if (requireActivity() instanceof MainActivity) {
                    ((MainActivity) requireActivity()).selectCategory("Default notebook");
                }
                dismiss();
            });
        }

        View layoutHandwritten = view.findViewById(R.id.layout_handwritten_notes);
        if (layoutHandwritten != null) {
            layoutHandwritten.setOnClickListener(v -> {
                if (requireActivity() instanceof MainActivity) {
                    ((MainActivity) requireActivity()).selectCategory("Handwritten notes");
                }
                dismiss();
            });
        }

        View layoutLockedNotes = view.findViewById(R.id.layout_locked_notes);
        if (layoutLockedNotes != null) {
            layoutLockedNotes.setOnClickListener(v -> {
                showPasswordDialog();
            });
        }
    }

    private void showPasswordDialog() {
        android.content.SharedPreferences prefs = requireContext().getSharedPreferences("NotesAppPrefs", android.content.Context.MODE_PRIVATE);
        String savedPassword = prefs.getString("locked_notes_password", null);

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(requireContext());
        
        if (savedPassword == null) {
            builder.setTitle("Set Password for Locked Notes");
        } else {
            builder.setTitle("Enter Password");
        }

        final android.widget.EditText input = new android.widget.EditText(requireContext());
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        if (savedPassword == null) {
            input.setHint("Create a new password");
        } else {
            input.setHint("Enter your password");
        }
        builder.setView(input);

        builder.setPositiveButton("OK", (dialog, which) -> {
            String enteredPassword = input.getText().toString();
            
            if (enteredPassword.isEmpty()) {
                android.widget.Toast.makeText(requireContext(), "Password cannot be empty", android.widget.Toast.LENGTH_SHORT).show();
                return;
            }

            if (savedPassword == null) {
                // Set the new password
                prefs.edit().putString("locked_notes_password", enteredPassword).apply();
                android.widget.Toast.makeText(requireContext(), "Password set successfully!", android.widget.Toast.LENGTH_SHORT).show();
                openLockedNotes();
            } else {
                // Verify password
                if (savedPassword.equals(enteredPassword)) {
                    openLockedNotes();
                } else {
                    android.widget.Toast.makeText(requireContext(), "Incorrect password", android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        });
        
        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());

        builder.show();
    }

    private void openLockedNotes() {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).selectCategory("Locked notes");
        }
        dismiss();
    }
}
