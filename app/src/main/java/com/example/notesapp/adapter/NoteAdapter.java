package com.example.notesapp.adapter;

import android.content.Intent;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.notesapp.R;
import com.example.notesapp.data.Note;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.NoteHolder> {

    private List<Note> notes = new ArrayList<>();
    private Set<Note> selectedNotes = new HashSet<>();
    private boolean isMultiSelectMode = false;
    private OnNoteSelectionListener listener;

    public interface OnNoteSelectionListener {
        void onSelectionModeStarted();
        void onSelectionChanged(int count);
        void onSelectionModeEnded();
        void onNoteClicked(Note note);
    }

    public void setOnNoteSelectionListener(OnNoteSelectionListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public NoteHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.note_item, parent, false);
        return new NoteHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull NoteHolder holder, int position) {
        View target = holder.cardView != null ? holder.cardView : holder.itemView;
        float density = target.getResources().getDisplayMetrics().density;
        target.setCameraDistance(3000 * density);
        target.setRotationX(3.0f);
        target.setRotationY(-2.5f);
        target.setTranslationZ(10.0f * density);
        com.example.notesapp.utils.Card3DEffectHelper.apply3DTouchEffect(target);

        Note currentNote = notes.get(position);
        String cat = currentNote.getCategory();

        if (currentNote.isLocked() || (cat != null && cat.equalsIgnoreCase("Locked notes"))) {
            holder.textViewTitle.setText(currentNote.getTitle() != null && !currentNote.getTitle().isEmpty() ? currentNote.getTitle() : "Locked Note");
            holder.textViewContent.setText(currentNote.getContent() != null && !currentNote.getContent().isEmpty() ? currentNote.getContent() : "This note is password protected.");
        } else {
            holder.textViewTitle.setText(currentNote.getTitle());
            String c = currentNote.getContent();
            if (c != null && c.contains("AUDIO_PATH:")) {
                int startIdx = c.indexOf("AUDIO_PATH:") + 11;
                int endIdx = c.indexOf("\n", startIdx);
                String displayTxt = (endIdx != -1) ? c.substring(endIdx).trim() : "📎 Audio Recording";
                if (displayTxt.isEmpty()) displayTxt = "📎 Audio Recording";
                holder.textViewContent.setText(displayTxt);
            } else if (c != null && c.contains("DRAWING_PATH:")) {
                int startIdx = c.indexOf("DRAWING_PATH:") + 13;
                int endIdx = c.indexOf("\n", startIdx);
                String displayTxt = (endIdx != -1) ? c.substring(endIdx).trim() : "🎨 Handwritten Sketch / Drawing";
                holder.textViewContent.setText(displayTxt);
            } else {
                holder.textViewContent.setText(c);
            }
        }

        if (holder.ivDrawingPreview != null) {
            String content = currentNote.getContent();
            if (content != null && content.contains("DRAWING_PATH:")) {
                try {
                    int start = content.indexOf("DRAWING_PATH:") + 13;
                    int end = content.indexOf("\n", start);
                    String imgPath = (end != -1) ? content.substring(start, end).trim() : content.substring(start).trim();
                    java.io.File imgFile = new java.io.File(imgPath);
                    if (imgFile.exists()) {
                        android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(imgFile.getAbsolutePath());
                        if (b != null) {
                            holder.ivDrawingPreview.setImageBitmap(b);
                            holder.ivDrawingPreview.setVisibility(View.VISIBLE);
                        } else {
                            holder.ivDrawingPreview.setVisibility(View.GONE);
                        }
                    } else {
                        holder.ivDrawingPreview.setVisibility(View.GONE);
                    }
                } catch (Exception e) {
                    holder.ivDrawingPreview.setVisibility(View.GONE);
                }
            } else {
                holder.ivDrawingPreview.setVisibility(View.GONE);
            }
        }
        
        if (cat == null || cat.trim().isEmpty() || cat.equalsIgnoreCase("Default notebook") || 
            cat.equalsIgnoreCase("Favorites") || cat.equalsIgnoreCase("Voice") || 
            cat.equalsIgnoreCase("Trash") || cat.equalsIgnoreCase("Recently deleted") || cat.startsWith("Trash_Folder_")) {
            holder.textViewCategory.setVisibility(View.GONE);
        } else {
            holder.textViewCategory.setVisibility(View.VISIBLE);
            holder.textViewCategory.setText(cat);
        }
        
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
        holder.textViewTimestamp.setText(sdf.format(new Date(currentNote.getTimestamp())));

        if (holder.viewDot != null) {
            holder.viewDot.setVisibility(View.GONE);
        }

        if (holder.iconPin != null) {
            if (currentNote.isLocked() || (cat != null && cat.equalsIgnoreCase("Locked notes"))) {
                holder.iconPin.setImageResource(R.drawable.ic_lock_outline);
                holder.iconPin.setVisibility(View.VISIBLE);
                holder.iconPin.setColorFilter(Color.parseColor("#A855F7"));
            } else if (currentNote.isPinned()) {
                holder.iconPin.setImageResource(R.drawable.ic_card_pin);
                holder.iconPin.setVisibility(View.VISIBLE);
                holder.iconPin.setColorFilter(Color.parseColor("#FFC107"));
            } else {
                holder.iconPin.setVisibility(View.GONE);
            }
        }

        try {
            if (currentNote.getColor() != null && !currentNote.getColor().isEmpty() && !currentNote.getColor().equals("#1E1E1E")) {
                holder.cardView.setCardBackgroundColor(Color.parseColor(currentNote.getColor()));
                holder.textViewTitle.setTextColor(Color.parseColor("#1C1C1E"));
                holder.textViewContent.setTextColor(Color.parseColor("#3B3B3D"));
                holder.textViewTimestamp.setTextColor(Color.parseColor("#5F5F62"));
            } else {
                holder.cardView.setCardBackgroundColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.dark_surface));
                holder.textViewTitle.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.white));
                holder.textViewContent.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.text_hint));
                holder.textViewTimestamp.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.text_hint));
            }
        } catch (Exception e) {
            // Default colors fallback
        }

        // Bottom right status/action icon
        if (currentNote.isPinned()) {
            holder.iconShare.setImageResource(R.drawable.ic_card_pin);
            holder.iconShare.setColorFilter(Color.parseColor("#FF5722")); // Bright orange pin
        } else if (cat != null && "Favorites".equalsIgnoreCase(cat)) {
            holder.iconShare.setImageResource(R.drawable.ic_card_star);
            holder.iconShare.setColorFilter(Color.parseColor("#FFC107")); // Golden star
        } else if ((cat != null && "Voice".equalsIgnoreCase(cat)) ||
                   (currentNote.getTitle() != null && currentNote.getTitle().toLowerCase().contains("voice")) ||
                   (currentNote.getContent() != null && (currentNote.getContent().contains("🎙️") || currentNote.getContent().toLowerCase().contains("voice")))) {
            holder.iconShare.setImageResource(R.drawable.ic_card_mic);
            holder.iconShare.setColorFilter(Color.parseColor("#8E8E93")); // Silver mic
        } else if ((currentNote.getTitle() != null && currentNote.getTitle().contains("Drawing Note")) ||
                   (currentNote.getContent() != null && currentNote.getContent().contains("🎨"))) {
            holder.iconShare.setImageResource(R.drawable.ic_pencil_sketch);
            holder.iconShare.setColorFilter(Color.parseColor("#A855F7")); // Purple drawing icon
        } else if (cat != null && ("Trash".equalsIgnoreCase(cat) || "Recently deleted".equalsIgnoreCase(cat) || cat.startsWith("Trash_Folder_"))) {
            holder.iconShare.setImageResource(R.drawable.ic_delete);
            holder.iconShare.setColorFilter(Color.parseColor("#F44336")); // Red trash icon
        } else {
            holder.iconShare.setImageResource(R.drawable.ic_share);
            try {
                if (currentNote.getColor() != null && !currentNote.getColor().isEmpty() && !currentNote.getColor().equals("#1E1E1E")) {
                    holder.iconShare.setColorFilter(Color.parseColor("#555555"));
                } else {
                    holder.iconShare.setColorFilter(Color.parseColor("#666666"));
                }
            } catch (Exception e) {
                holder.iconShare.setColorFilter(Color.parseColor("#666666"));
            }
        }

        if (selectedNotes.contains(currentNote)) {
            holder.cardView.setStrokeWidth(8);
            holder.cardView.setStrokeColor(Color.parseColor("#FFD54F")); // Highlight yellow border
            holder.cardView.setCardBackgroundColor(Color.parseColor("#3D3517")); // Selected golden tint
        } else {
            holder.cardView.setStrokeWidth(2);
            holder.cardView.setStrokeColor(Color.parseColor("#2C2C2E"));
        }

        holder.itemView.setOnClickListener(v -> {
            if (isMultiSelectMode) {
                toggleSelection(currentNote);
            } else if (listener != null) {
                listener.onNoteClicked(currentNote);
            }
        });

        holder.itemView.setOnLongClickListener(v -> {
            if (!isMultiSelectMode) {
                startSelectionMode();
                toggleSelection(currentNote);
            } else {
                toggleSelection(currentNote);
            }
            return true;
        });

        holder.iconShare.setOnClickListener(v -> {
            Intent sendIntent = new Intent();
            sendIntent.setAction(Intent.ACTION_SEND);
            sendIntent.putExtra(Intent.EXTRA_TEXT, currentNote.getTitle() + "\n" + currentNote.getContent());
            sendIntent.setType("text/plain");
            Intent shareIntent = Intent.createChooser(sendIntent, null);
            v.getContext().startActivity(shareIntent);
        });
    }

    public void startSelectionMode() {
        if (!isMultiSelectMode) {
            isMultiSelectMode = true;
            if (listener != null) listener.onSelectionModeStarted();
            notifyDataSetChanged();
        }
    }

    public void toggleSelection(Note note) {
        if (selectedNotes.contains(note)) {
            selectedNotes.remove(note);
        } else {
            selectedNotes.add(note);
        }
        notifyDataSetChanged();
        if (listener != null) listener.onSelectionChanged(selectedNotes.size());
        if (selectedNotes.isEmpty()) {
            endSelectionMode();
        }
    }

    public void endSelectionMode() {
        isMultiSelectMode = false;
        selectedNotes.clear();
        notifyDataSetChanged();
        if (listener != null) listener.onSelectionModeEnded();
    }

    public List<Note> getSelectedNotes() {
        return new ArrayList<>(selectedNotes);
    }

    public void selectAll() {
        selectedNotes.clear();
        selectedNotes.addAll(notes);
        notifyDataSetChanged();
        if (listener != null) listener.onSelectionChanged(selectedNotes.size());
    }

    public void deselectAll() {
        selectedNotes.clear();
        notifyDataSetChanged();
        if (listener != null) listener.onSelectionChanged(0);
    }

    public boolean areAllSelected() {
        return !notes.isEmpty() && selectedNotes.containsAll(notes);
    }

    @Override
    public int getItemCount() {
        return notes.size();
    }

    public void setNotes(List<Note> notes) {
        this.notes = notes;
        notifyDataSetChanged();
    }

    public Note getNoteAt(int position) {
        return notes.get(position);
    }

    class NoteHolder extends RecyclerView.ViewHolder {
        private TextView textViewTitle;
        private TextView textViewContent;
        private TextView textViewCategory;
        private TextView textViewTimestamp;
        private ImageView iconPin;
        private ImageView iconShare;
        private MaterialCardView cardView;
        private View viewDot;

        private ImageView ivDrawingPreview;

        public NoteHolder(View itemView) {
            super(itemView);
            textViewTitle = itemView.findViewById(R.id.text_view_title);
            textViewContent = itemView.findViewById(R.id.text_view_content);
            textViewCategory = itemView.findViewById(R.id.text_view_category);
            textViewTimestamp = itemView.findViewById(R.id.text_view_timestamp);
            iconPin = itemView.findViewById(R.id.icon_pin);
            iconShare = itemView.findViewById(R.id.icon_share);
            cardView = itemView.findViewById(R.id.card_view_note);
            viewDot = itemView.findViewById(R.id.view_note_dot);
            ivDrawingPreview = itemView.findViewById(R.id.iv_drawing_preview);
        }
    }
}
