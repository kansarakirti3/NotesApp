package com.example.notesapp.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.notesapp.R;
import com.example.notesapp.data.Note;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AllNotesListAdapter extends RecyclerView.Adapter<AllNotesListAdapter.NoteViewHolder> {

    private List<Note> notes = new ArrayList<>();
    private OnNoteItemClickListener listener;

    public interface OnNoteItemClickListener {
        void onNoteClick(Note note);
    }

    public void setNotes(List<Note> notes) {
        this.notes = notes;
        notifyDataSetChanged();
    }

    public void setOnNoteItemClickListener(OnNoteItemClickListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public NoteViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_all_note_row, parent, false);
        return new NoteViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull NoteViewHolder holder, int position) {
        com.example.notesapp.utils.Card3DEffectHelper.apply3DTouchEffect(holder.itemView);

        Note note = notes.get(position);
        
        String title = note.getTitle();
        if (title == null || title.trim().isEmpty()) {
            title = "Untitled Note";
        }
        holder.tvTitle.setText(title);

        holder.tvTime.setText(formatTimestamp(note.getTimestamp()));

        boolean isFavorite = "Favorites".equalsIgnoreCase(note.getCategory()) || note.isPinned();
        holder.ivStar.setVisibility(isFavorite ? View.VISIBLE : View.INVISIBLE);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onNoteClick(note);
            }
        });
    }

    @Override
    public int getItemCount() {
        return notes != null ? notes.size() : 0;
    }

    private String formatTimestamp(long timestamp) {
        if (timestamp <= 0) return "Recent";
        Calendar now = Calendar.getInstance();
        Calendar noteTime = Calendar.getInstance();
        noteTime.setTimeInMillis(timestamp);

        SimpleDateFormat timeFormat = new SimpleDateFormat("h:mm a", Locale.getDefault());
        String timeStr = timeFormat.format(new Date(timestamp)).toLowerCase();

        if (now.get(Calendar.YEAR) == noteTime.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == noteTime.get(Calendar.DAY_OF_YEAR)) {
            return "Today, " + timeStr;
        }

        now.add(Calendar.DAY_OF_YEAR, -1);
        if (now.get(Calendar.YEAR) == noteTime.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == noteTime.get(Calendar.DAY_OF_YEAR)) {
            return "Yesterday, " + timeStr;
        }

        SimpleDateFormat dateFormat = new SimpleDateFormat("d MMM, h:mm a", Locale.getDefault());
        return dateFormat.format(new Date(timestamp)).toLowerCase();
    }

    static class NoteViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvTime;
        ImageView ivStar;

        public NoteViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_row_note_title);
            tvTime = itemView.findViewById(R.id.tv_row_note_time);
            ivStar = itemView.findViewById(R.id.iv_row_note_star);
        }
    }
}
