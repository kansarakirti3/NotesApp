package com.example.notesapp;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.example.notesapp.data.Note;
import com.example.notesapp.ui.NoteViewModel;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class AddNoteBottomSheet extends BottomSheetDialogFragment {

    private NoteViewModel noteViewModel;

    public static AddNoteBottomSheet newInstance() {
        return new AddNoteBottomSheet();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.layout_add_note_bottom_sheet, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Make the bottom sheet background transparent to show rounded corners of our layout
        if (getView() != null && getView().getParent() != null) {
            ((View) getView().getParent()).setBackgroundColor(Color.TRANSPARENT);
        }

        noteViewModel = new ViewModelProvider(requireActivity()).get(NoteViewModel.class);

        TextView btnCancel = view.findViewById(R.id.btnCancel);
        TextView btnSave = view.findViewById(R.id.btnSave);
        EditText etTitle = view.findViewById(R.id.etTitle);
        EditText etContent = view.findViewById(R.id.etContent);
        Spinner spinnerCategory = view.findViewById(R.id.spinnerCategory);

        setupCategorySpinner(spinnerCategory);

        btnCancel.setOnClickListener(v -> dismiss());
        com.example.notesapp.utils.Card3DEffectHelper.apply3DToButtons(btnCancel, btnSave, etTitle, etContent, spinnerCategory);

        btnSave.setOnClickListener(v -> {
            String title = etTitle.getText() != null ? etTitle.getText().toString().trim() : "";
            String content = etContent.getText() != null ? etContent.getText().toString().trim() : "";
            String category = spinnerCategory.getSelectedItem().toString();

            if (title.isEmpty() || content.isEmpty()) {
                Toast.makeText(getContext(), "Please write a title and content.", Toast.LENGTH_SHORT).show();
                return;
            }

            Note newNote = new Note(title, content, category, System.currentTimeMillis(), "", false);
            noteViewModel.insert(newNote);
            dismiss();
        });
    }

    private void setupCategorySpinner(Spinner spinnerCategory) {
        String[] categoriesArray = getResources().getStringArray(R.array.categories_array);
        List<String> categories = new ArrayList<>(Arrays.asList(categoriesArray));
        categories.remove("All");

        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, categories);
        spinnerCategory.setAdapter(adapter);
    }
}
