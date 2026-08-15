package com.example.notesapp.adapter;

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.notesapp.R;
import com.example.notesapp.data.Todo;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class TodoAdapter extends RecyclerView.Adapter<TodoAdapter.TodoHolder> {

    private List<Todo> todos = new ArrayList<>();
    private OnTodoClickListener listener;
    private final Set<Integer> starredIds = new HashSet<>();

    // Multi-select state
    private boolean isSelectMode = false;
    private final Set<Integer> selectedIds = new HashSet<>();

    @NonNull
    @Override
    public TodoHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.todo_item, parent, false);
        return new TodoHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull TodoHolder holder, int position) {
        float density = holder.itemView.getResources().getDisplayMetrics().density;
        holder.itemView.setCameraDistance(3000 * density);
        holder.itemView.setRotationX(2.5f);
        holder.itemView.setRotationY(-2.0f);
        holder.itemView.setTranslationZ(8.0f * density);
        com.example.notesapp.utils.Card3DEffectHelper.apply3DTouchEffect(holder.itemView);

        Todo currentTodo = todos.get(position);
        holder.tvTitle.setText(currentTodo.getTitle());

        applyStrikeThrough(holder.tvTitle, currentTodo.isCompleted());

        if (isSelectMode) {
            // Select mode: show selection checkbox, hide completion checkbox and star
            holder.checkboxTodo.setVisibility(View.GONE);
            holder.btnStar.setVisibility(View.GONE);
            holder.checkboxSelect.setVisibility(View.VISIBLE);
            boolean isSelected = selectedIds.contains(currentTodo.getId());
            holder.checkboxSelect.setChecked(isSelected);
            holder.itemView.setAlpha(isSelected ? 0.85f : 1.0f);
            holder.itemView.setOnClickListener(v -> {
                boolean nowSelected = !selectedIds.contains(currentTodo.getId());
                if (nowSelected) {
                    selectedIds.add(currentTodo.getId());
                } else {
                    selectedIds.remove(currentTodo.getId());
                }
                notifyItemChanged(position);
                if (listener != null) listener.onSelectionChanged(getSelectedCount());
            });
            holder.checkboxSelect.setOnClickListener(v -> {
                boolean nowSelected = !selectedIds.contains(currentTodo.getId());
                if (nowSelected) {
                    selectedIds.add(currentTodo.getId());
                } else {
                    selectedIds.remove(currentTodo.getId());
                }
                notifyItemChanged(position);
                if (listener != null) listener.onSelectionChanged(getSelectedCount());
            });
            holder.btnStar.setOnClickListener(null);
            holder.checkboxTodo.setOnClickListener(null);
        } else {
            // Normal mode
            holder.checkboxTodo.setVisibility(View.VISIBLE);
            holder.btnStar.setVisibility(View.VISIBLE);
            holder.checkboxSelect.setVisibility(View.GONE);
            holder.itemView.setAlpha(1.0f);

            holder.checkboxTodo.setChecked(currentTodo.isCompleted());

            boolean isStarred = starredIds.contains(currentTodo.getId());
            holder.btnStar.setImageResource(isStarred ? R.drawable.ic_todo_star_filled : R.drawable.ic_todo_star);

            holder.checkboxTodo.setOnClickListener(v -> {
                boolean isChecked = holder.checkboxTodo.isChecked();
                currentTodo.setCompleted(isChecked);
                applyStrikeThrough(holder.tvTitle, isChecked);
                if (listener != null) listener.onTodoStatusChanged(currentTodo);
            });

            holder.btnStar.setOnClickListener(v -> {
                boolean starred = starredIds.contains(currentTodo.getId());
                if (starred) {
                    starredIds.remove(currentTodo.getId());
                    holder.btnStar.setImageResource(R.drawable.ic_todo_star);
                } else {
                    starredIds.add(currentTodo.getId());
                    holder.btnStar.setImageResource(R.drawable.ic_todo_star_filled);
                }
            });

            holder.itemView.setOnClickListener(v -> {
                if (listener != null) listener.onTodoClicked(currentTodo);
            });
        }
    }

    private void applyStrikeThrough(TextView tvTitle, boolean isCompleted) {
        if (isCompleted) {
            tvTitle.setPaintFlags(tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            tvTitle.setAlpha(0.55f);
        } else {
            tvTitle.setPaintFlags(tvTitle.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
            tvTitle.setAlpha(1.0f);
        }
    }

    @Override
    public int getItemCount() {
        return todos.size();
    }

    public void setTodos(List<Todo> todos) {
        this.todos = todos;
        notifyDataSetChanged();
    }

    // --- Select Mode API ---
    public void setSelectMode(boolean selectMode) {
        this.isSelectMode = selectMode;
        if (!selectMode) selectedIds.clear();
        notifyDataSetChanged();
    }

    public boolean isSelectMode() {
        return isSelectMode;
    }

    public void selectAll() {
        for (Todo t : todos) selectedIds.add(t.getId());
        notifyDataSetChanged();
        if (listener != null) listener.onSelectionChanged(getSelectedCount());
    }

    public void deselectAll() {
        selectedIds.clear();
        notifyDataSetChanged();
        if (listener != null) listener.onSelectionChanged(getSelectedCount());
    }

    public boolean areAllSelected() {
        return !todos.isEmpty() && selectedIds.size() >= todos.size();
    }

    public int getSelectedCount() {
        return selectedIds.size();
    }

    public List<Todo> getSelectedTodos() {
        List<Todo> result = new ArrayList<>();
        for (Todo t : todos) {
            if (selectedIds.contains(t.getId())) result.add(t);
        }
        return result;
    }

    class TodoHolder extends RecyclerView.ViewHolder {
        TextView tvTitle;
        CheckBox checkboxTodo;
        CheckBox checkboxSelect;
        ImageView btnStar;

        public TodoHolder(View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_todo_title);
            checkboxTodo = itemView.findViewById(R.id.checkbox_todo);
            checkboxSelect = itemView.findViewById(R.id.checkbox_select);
            btnStar = itemView.findViewById(R.id.btn_star_todo);
        }
    }

    public interface OnTodoClickListener {
        void onTodoStatusChanged(Todo todo);
        void onTodoDeleted(Todo todo);
        void onSelectionChanged(int count);
        void onTodoClicked(Todo todo);
    }

    public void setOnTodoClickListener(OnTodoClickListener listener) {
        this.listener = listener;
    }
}
