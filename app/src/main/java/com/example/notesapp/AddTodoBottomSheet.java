package com.example.notesapp;

import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.example.notesapp.data.Todo;
import com.example.notesapp.viewmodel.TodoViewModel;

public class AddTodoBottomSheet extends BottomSheetDialogFragment {

    private TodoViewModel todoViewModel;
    private final boolean[] isReminderSet = new boolean[]{false};
    private Todo existingTodo;

    public static AddTodoBottomSheet newInstance(Todo todo) {
        AddTodoBottomSheet fragment = new AddTodoBottomSheet();
        if (todo != null) {
            Bundle args = new Bundle();
            args.putInt("todo_id", todo.getId());
            args.putString("todo_title", todo.getTitle());
            args.putBoolean("todo_completed", todo.isCompleted());
            fragment.setArguments(args);
        }
        return fragment;
    }

    public AddTodoBottomSheet() {
        // Required empty public constructor
    }

    @Override
    public int getTheme() {
        return R.style.BottomSheetDialogTheme;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.layout_add_todo_sheet, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        todoViewModel = new ViewModelProvider(requireActivity()).get(TodoViewModel.class);

        EditText etTitle = view.findViewById(R.id.et_todo_title);
        TextView btnSave = view.findViewById(R.id.btn_save_todo);
        TextView btnCancel = view.findViewById(R.id.btn_cancel_todo);
        ImageView btnReminder = view.findViewById(R.id.btn_todo_reminder);

        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dismiss());
        }
        com.example.notesapp.utils.Card3DEffectHelper.apply3DToButtons(btnCancel, btnSave, etTitle, btnReminder);

        if (getArguments() != null && getArguments().containsKey("todo_id")) {
            int id = getArguments().getInt("todo_id");
            String title = getArguments().getString("todo_title");
            boolean completed = getArguments().getBoolean("todo_completed");
            existingTodo = new Todo(title, completed);
            existingTodo.setId(id);
            if (etTitle != null) {
                etTitle.setText(title);
                etTitle.setSelection(title.length());
            }
            if (btnSave != null) {
                btnSave.setText("Update");
                btnSave.setEnabled(true);
                btnSave.setTextColor(Color.parseColor("#A855F7"));
            }
        }

        if (btnSave != null && etTitle != null) {
            if (existingTodo == null) {
                btnSave.setEnabled(false);
                btnSave.setTextColor(Color.parseColor("#606065"));
            }

            etTitle.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    boolean hasText = s != null && !s.toString().trim().isEmpty();
                    btnSave.setEnabled(hasText);
                    btnSave.setTextColor(Color.parseColor(hasText ? "#A855F7" : "#606065"));
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });

            btnSave.setOnClickListener(v -> {
                String title = etTitle.getText().toString().trim();
                if (!title.isEmpty()) {
                    if (existingTodo != null) {
                        existingTodo.setTitle(title);
                        todoViewModel.update(existingTodo);
                    } else {
                        todoViewModel.insert(new Todo(title, false));
                    }
                    if (isReminderSet[0]) {
                        Toast.makeText(requireContext(), "🔔 Reminder set for: " + title, Toast.LENGTH_SHORT).show();
                    }
                    dismiss();
                }
            });
        }

        if (btnReminder != null) {
            btnReminder.setOnClickListener(v -> {
                isReminderSet[0] = !isReminderSet[0];
                btnReminder.setColorFilter(Color.parseColor(isReminderSet[0] ? "#A855F7" : "#8E8E93"));
                String msg = isReminderSet[0] ? "🔔 Reminder enabled for today" : "🔕 Reminder removed";
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
            });
        }
    }
}
