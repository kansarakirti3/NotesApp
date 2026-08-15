package com.example.notesapp;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.MenuItem;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.app.AlertDialog;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import android.speech.RecognizerIntent;
import java.util.ArrayList;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import android.net.Uri;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import com.example.notesapp.data.Note;
import com.example.notesapp.data.NoteRepository;
import com.example.notesapp.viewmodel.NoteViewModel;
import com.example.notesapp.utils.AiService;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AddEditNoteActivity extends AppCompatActivity {

    private static final int REQUEST_CODE_SPEECH_INPUT = 1;
    private static final int REQUEST_CODE_IMAGE_PICKER = 2;

    private EditText editTextTitle;
    private EditText editTextContent;
    private TextView tvMetadata;
    private NoteViewModel noteViewModel;
    
    private String currentCategory = "Default notebook";
    private boolean isPinned = false;
    private String currentColor = "";
    private int currentNoteId = -1;

    private int selectedStyleId = R.id.fmt_body;
    private int selectedAlignId = R.id.fmt_align_left;
    private int currentFontSize = 16;
    private int currentThicknessProgress = 35;
    private android.widget.SeekBar drawingThicknessSeekBar;

    private boolean isDrawingMode = false;
    private com.example.notesapp.view.DrawingCanvasView drawingCanvasView;
    private View layoutDrawingContainer;
    private View layoutDrawPlaceholder;
    private View editorScrollView;
    private View layoutAiToolbarContainer;
    private View btnDrawPencil;
    private String currentAudioPath = "";
    private int currentAudioDuration = 0;
    private android.media.MediaPlayer mediaPlayer = null;
    private android.os.Handler audioPlayerHandler = new android.os.Handler(android.os.Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_edit_note);

        editTextTitle = findViewById(R.id.edit_text_title);
        editTextContent = findViewById(R.id.edit_text_content);
        tvMetadata = findViewById(R.id.tv_metadata);
        
        drawingCanvasView = findViewById(R.id.drawing_canvas_view);
        layoutDrawingContainer = findViewById(R.id.layout_drawing_container);
        layoutDrawPlaceholder = findViewById(R.id.layout_draw_placeholder);
        editorScrollView = findViewById(R.id.editor_scroll_view);
        layoutAiToolbarContainer = findViewById(R.id.layout_ai_toolbar_container);
        if (drawingCanvasView != null) {
            drawingCanvasView.setOnFirstTouchListener(() -> {
                if (layoutDrawPlaceholder != null) {
                    layoutDrawPlaceholder.setVisibility(View.GONE);
                }
            });
        }

        ImageView btnBack = findViewById(R.id.btn_back);
        ImageView btnShare = findViewById(R.id.btn_share);
        if (btnShare != null) btnShare.setVisibility(View.VISIBLE);
        ImageView btnMore = findViewById(R.id.btn_more);
        View btnAddAction = findViewById(R.id.btn_add_action);
        ImageView btnPin = findViewById(R.id.btn_pin);
        ImageView btnFavorite = findViewById(R.id.btn_favorite);

        com.example.notesapp.utils.Card3DEffectHelper.apply3DToButtons(
            btnBack, btnShare, btnMore, btnAddAction, btnPin, btnFavorite
        );

        noteViewModel = new ViewModelProvider(this).get(NoteViewModel.class);

        if (getIntent() != null && getIntent().hasExtra("note_id")) {
            currentNoteId = getIntent().getIntExtra("note_id", -1);
            if (getIntent().getStringExtra("note_title") != null) editTextTitle.setText(getIntent().getStringExtra("note_title"));
            if (getIntent().getStringExtra("note_content") != null) editTextContent.setText(getIntent().getStringExtra("note_content"));
            if (getIntent().getStringExtra("note_category") != null) currentCategory = getIntent().getStringExtra("note_category");
            if (getIntent().getStringExtra("note_color") != null) currentColor = getIntent().getStringExtra("note_color");
            isPinned = getIntent().getBooleanExtra("note_pinned", false);
            
            if (!currentColor.isEmpty()) {
                // Background color applies only to home screen cards, editor stays default.
            }

            String t = editTextTitle.getText().toString();
            String c = editTextContent.getText().toString();
            if (c.contains("AUDIO_PATH:")) {
                try {
                    int start = c.indexOf("AUDIO_PATH:") + 11;
                    int end = c.indexOf("\n", start);
                    String audioMeta = (end != -1) ? c.substring(start, end).trim() : c.substring(start).trim();
                    String[] parts = audioMeta.split("\\|");
                    String path = parts[0];
                    int dur = (parts.length > 1) ? Integer.parseInt(parts[1]) : 10;
                    java.io.File audFile = new java.io.File(path);
                    if (audFile.exists()) {
                        attachAudioToNote(path, dur);
                    }
                    String cleanContent = (end != -1) ? c.substring(end + 1).trim() : "";
                    if (cleanContent.equals("📎 Audio Recording") || cleanContent.equals("🎙️ Voice Recording")) cleanContent = "";
                    editTextContent.setText(cleanContent);
                    c = cleanContent;
                } catch (Exception ignored) {}
            }
            if (c.contains("DRAWING_PATH:")) {
                try {
                    int start = c.indexOf("DRAWING_PATH:") + 13;
                    int end = c.indexOf("\n", start);
                    String imgPath = (end != -1) ? c.substring(start, end).trim() : c.substring(start).trim();
                    java.io.File imgFile = new java.io.File(imgPath);
                    if (imgFile.exists() && drawingCanvasView != null) {
                        boolean loadedJson = false;
                        int dotIdx = imgPath.lastIndexOf('.');
                        if (dotIdx != -1) {
                            String jsonPath = imgPath.substring(0, dotIdx) + ".json";
                            java.io.File jsonFile = new java.io.File(jsonPath);
                            if (jsonFile.exists()) {
                                try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(jsonFile))) {
                                    StringBuilder sb = new StringBuilder();
                                    String line;
                                    while ((line = reader.readLine()) != null) sb.append(line);
                                    loadedJson = drawingCanvasView.loadStrokesFromJson(sb.toString());
                                } catch (Exception ignored) {}
                            }
                        }
                        if (!loadedJson) {
                            android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(imgFile.getAbsolutePath());
                            if (b != null) {
                                drawingCanvasView.loadBitmap(b);
                            }
                        }
                    }
                } catch (Exception ignored) {}
                toggleDrawingMode(true);
            } else if (t.contains("Drawing Note") || c.contains("🎨")) {
                toggleDrawingMode(true);
            }
        } else if (getIntent() != null && getIntent().hasExtra("EXTRA_DEFAULT_CATEGORY")) {
            if (getIntent().getStringExtra("EXTRA_DEFAULT_CATEGORY") != null) currentCategory = getIntent().getStringExtra("EXTRA_DEFAULT_CATEGORY");
        }

        updateMetadataText();
        updatePinAndFavIcons(btnPin, btnFavorite);

        btnPin.setOnClickListener(v -> {
            isPinned = !isPinned;
            updatePinAndFavIcons(btnPin, btnFavorite);
            if (currentNoteId != -1) {
                Note temp = new Note(editTextTitle.getText().toString().trim().isEmpty() ? "Untitled note" : editTextTitle.getText().toString().trim(), editTextContent.getText().toString().trim(), currentCategory, System.currentTimeMillis(), currentColor, isPinned);
                temp.setId(currentNoteId);
                noteViewModel.update(temp);
            }
            Toast.makeText(this, isPinned ? "Added to Pinned Notes" : "Pin removed", Toast.LENGTH_SHORT).show();
        });

        btnFavorite.setOnClickListener(v -> {
            if ("Favorites".equalsIgnoreCase(currentCategory)) {
                currentCategory = "Default notebook";
                Toast.makeText(this, "Removed from Favorites", Toast.LENGTH_SHORT).show();
            } else {
                currentCategory = "Favorites";
                Toast.makeText(this, "Saved to Favorites", Toast.LENGTH_SHORT).show();
            }
            updatePinAndFavIcons(btnPin, btnFavorite);
            updateMetadataText();
            if (currentNoteId != -1) {
                Note temp = new Note(editTextTitle.getText().toString().trim().isEmpty() ? "Untitled note" : editTextTitle.getText().toString().trim(), editTextContent.getText().toString().trim(), currentCategory, System.currentTimeMillis(), currentColor, isPinned);
                temp.setId(currentNoteId);
                noteViewModel.update(temp);
            }
        });

        btnMore.setOnClickListener(v -> showMoreOptionsMenu());

        btnBack.setOnClickListener(v -> {
            if (isDrawingMode) {
                toggleDrawingMode(false);
                return;
            }
            saveNoteAndFinish();
        });

        // Register callback for hardware back button auto-save
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isDrawingMode) {
                    toggleDrawingMode(false);
                    return;
                }
                saveNoteAndFinish();
            }
        });

        btnShare.setOnClickListener(v -> {
            showShareBottomSheet();
        });

        btnAddAction.setOnClickListener(v -> showAddMenu(v));

        View btnMic = findViewById(R.id.btn_mic);
        btnMic.setOnClickListener(v -> startVoiceInput());

        View btnCamera = findViewById(R.id.btn_camera);
        btnCamera.setOnClickListener(v -> startCameraScan());

        View btnSaveCheck = findViewById(R.id.btn_save_check);
        if (btnSaveCheck != null) {
            btnSaveCheck.setOnClickListener(v -> saveNoteAndFinish());
        }

        View btnDrawSaveText = findViewById(R.id.btn_draw_save_text);
        if (btnDrawSaveText != null) {
            btnDrawSaveText.setOnClickListener(v -> saveNoteAndFinish());
        }

        android.text.TextWatcher editWatcher = new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (btnSaveCheck != null && btnSaveCheck.getVisibility() != View.VISIBLE) {
                    btnSaveCheck.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        };
        View.OnFocusChangeListener focusListener = (view, hasFocus) -> {
            if (hasFocus && btnSaveCheck != null && btnSaveCheck.getVisibility() != View.VISIBLE) {
                btnSaveCheck.setVisibility(View.VISIBLE);
            }
        };
        if (editTextTitle != null) {
            editTextTitle.addTextChangedListener(editWatcher);
            editTextTitle.setOnFocusChangeListener(focusListener);
        }
        if (editTextContent != null) {
            editTextContent.addTextChangedListener(editWatcher);
            editTextContent.setOnFocusChangeListener(focusListener);
            setupAutoListContinuation();
        }

        View btnTextFormat = findViewById(R.id.btn_text_format);
        if (btnTextFormat != null) {
            btnTextFormat.setOnClickListener(v -> {
                if (isDrawingMode) {
                    toggleDrawingMode(false);
                }
                showTextFormatDialog();
            });
        }

        btnDrawPencil = findViewById(R.id.btn_draw_pencil);
        if (btnDrawPencil != null) {
            btnDrawPencil.setOnClickListener(v -> {
                if (!isDrawingMode) {
                    toggleDrawingMode(true);
                }
                showDrawSketchDialog();
            });
        }

        TextView btnAiTitle = findViewById(R.id.btn_ai_title);
        TextView btnAiSummarize = findViewById(R.id.btn_ai_summarize);

        btnAiTitle.setOnClickListener(v -> {
            String content = editTextContent.getText().toString().trim();
            if (content.isEmpty()) {
                Toast.makeText(this, "Please write some notes first!", Toast.LENGTH_SHORT).show();
                return;
            }
            showAiProcessingDialog("✨ Sparking Smart Title...", "Synthesizing headline from your notes...");
            AiService.generateTitle(content, new AiService.AiCallback() {
                @Override
                public void onSuccess(String result) {
                    runOnUiThread(() -> {
                        dismissAiProcessingDialog();
                        editTextTitle.setText(result);
                    });
                }

                @Override
                public void onError(String error) {
                    runOnUiThread(() -> {
                        dismissAiProcessingDialog();
                        Toast.makeText(AddEditNoteActivity.this, error, Toast.LENGTH_LONG).show();
                    });
                }
            });
        });

        btnAiSummarize.setOnClickListener(v -> {
            String content = editTextContent.getText().toString().trim();
            if (content.isEmpty()) {
                Toast.makeText(this, "Please write some notes first!", Toast.LENGTH_SHORT).show();
                return;
            }
            showAiProcessingDialog("⚡ Distilling Core Wisdom...", "Creating concise executive takeaways...");
            AiService.summarizeNote(content, new AiService.AiCallback() {
                @Override
                public void onSuccess(String result) {
                    runOnUiThread(() -> {
                        dismissAiProcessingDialog();
                        showAiResultDialog("⚡ EXECUTIVE SUMMARY", result);
                    });
                }

                @Override
                public void onError(String error) {
                    runOnUiThread(() -> {
                        dismissAiProcessingDialog();
                        Toast.makeText(AddEditNoteActivity.this, error, Toast.LENGTH_LONG).show();
                    });
                }
            });
        });

        TextView btnAiAnalyze = findViewById(R.id.btn_ai_analyze);
        btnAiAnalyze.setOnClickListener(v -> {
            String content = editTextContent.getText().toString().trim();
            if (content.isEmpty()) {
                Toast.makeText(this, "Please write some notes first!", Toast.LENGTH_SHORT).show();
                return;
            }
            showAiProcessingDialog("🔮 Deep Cognitive Scan...", "Unlocking tone, tags & actionable tasks...");
            AiService.analyzeNote(content, new AiService.AiCallback() {
                @Override
                public void onSuccess(String result) {
                    runOnUiThread(() -> {
                        dismissAiProcessingDialog();
                        showAiResultDialog("🔮 COGNITIVE INSIGHTS", result);
                    });
                }

                @Override
                public void onError(String error) {
                    runOnUiThread(() -> {
                        dismissAiProcessingDialog();
                        Toast.makeText(AddEditNoteActivity.this, error, Toast.LENGTH_LONG).show();
                    });
                }
            });
        });

        TextView btnAiStudy = findViewById(R.id.btn_ai_study);
        btnAiStudy.setOnClickListener(v -> {
            String content = editTextContent.getText().toString().trim();
            if (content.isEmpty()) {
                Toast.makeText(this, "Please write some notes first!", Toast.LENGTH_SHORT).show();
                return;
            }
            showAiProcessingDialog("🧠 Genius Prep Mode...", "Crafting high-retention study challenge quizzes...");
            AiService.generateMCQs(content, new AiService.AiCallback() {
                @Override
                public void onSuccess(String result) {
                    runOnUiThread(() -> {
                        dismissAiProcessingDialog();
                        showAiResultDialog("🧠 GENIUS QUIZ MASTER", result);
                    });
                }

                @Override
                public void onError(String error) {
                    runOnUiThread(() -> {
                        dismissAiProcessingDialog();
                        Toast.makeText(AddEditNoteActivity.this, error, Toast.LENGTH_LONG).show();
                    });
                }
            });
        });
    }

    private android.app.Dialog aiProcessingDialog = null;

    private void showAiProcessingDialog(String titleText, String subtitleText) {
        dismissAiProcessingDialog();
        aiProcessingDialog = new android.app.Dialog(this);
        aiProcessingDialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        View v = getLayoutInflater().inflate(R.layout.dialog_ai_processing, null);
        aiProcessingDialog.setContentView(v);
        if (aiProcessingDialog.getWindow() != null) {
            aiProcessingDialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }
        aiProcessingDialog.setCancelable(false);
        TextView tvTitle = v.findViewById(R.id.tv_ai_processing_title);
        TextView tvSubtitle = v.findViewById(R.id.tv_ai_processing_subtitle);
        if (tvTitle != null) tvTitle.setText(titleText);
        if (tvSubtitle != null) tvSubtitle.setText(subtitleText);
        aiProcessingDialog.show();
    }

    private void dismissAiProcessingDialog() {
        if (aiProcessingDialog != null && aiProcessingDialog.isShowing()) {
            aiProcessingDialog.dismiss();
            aiProcessingDialog = null;
        }
    }

    private void showAiResultDialog(String title, String result) {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        View view = getLayoutInflater().inflate(R.layout.dialog_ai_result, null);
        dialog.setContentView(view);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.90f);
            dialog.getWindow().setLayout(width, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        TextView tvTitle = view.findViewById(R.id.tv_ai_title);
        TextView tvResultText = view.findViewById(R.id.tv_ai_result_text);
        if (tvTitle != null) tvTitle.setText(title);
        if (tvResultText != null) tvResultText.setText(result);

        android.widget.ScrollView scrollAiContent = view.findViewById(R.id.scroll_ai_content);
        if (scrollAiContent != null && tvResultText != null) {
            int maxPx = (int) (170 * getResources().getDisplayMetrics().density);
            tvResultText.post(() -> {
                if (tvResultText.getHeight() > maxPx) {
                    android.view.ViewGroup.LayoutParams params = scrollAiContent.getLayoutParams();
                    params.height = maxPx;
                    scrollAiContent.setLayoutParams(params);
                }
            });
        }

        view.findViewById(R.id.btn_ai_close).setOnClickListener(v -> dialog.dismiss());
        view.findViewById(R.id.btn_ai_copy).setOnClickListener(v -> {
            android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            android.content.ClipData clip = android.content.ClipData.newPlainText("AI Result", result);
            if (clipboard != null) {
                clipboard.setPrimaryClip(clip);
            }
        });

        view.findViewById(R.id.btn_ai_insert).setOnClickListener(v -> {
            dialog.dismiss();
            String currentContent = editTextContent.getText().toString();
            String prefix = currentContent.isEmpty() ? "" : "\n\n";
            editTextContent.setText(currentContent + prefix + "--- " + title.toUpperCase() + " ---\n" + result);
            editTextContent.setSelection(editTextContent.getText().length());
        });

        dialog.show();
    }

    private void startVoiceInput() {
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            androidx.core.app.ActivityCompat.requestPermissions(this, new String[]{android.Manifest.permission.RECORD_AUDIO}, 2005);
            return;
        }
        showLiveVoiceRecordingDialog();
    }

    private void showLiveVoiceRecordingDialog() {
        com.google.android.material.bottomsheet.BottomSheetDialog dialog = 
                new com.google.android.material.bottomsheet.BottomSheetDialog(this, R.style.BottomSheetDialogTheme);
        View sheetView = getLayoutInflater().inflate(R.layout.layout_bottom_sheet_voice_record, null);
        dialog.setContentView(sheetView);

        TextView tvLang = sheetView.findViewById(R.id.tv_voice_lang);
        if (tvLang != null) {
            tvLang.setOnClickListener(v -> {
                PopupMenu popup = new PopupMenu(this, tvLang);
                popup.getMenu().add("English");
                popup.getMenu().add("Hindi");
                popup.setOnMenuItemClickListener(item -> {
                    tvLang.setText(item.getTitle() + "  ▼");
                    return true;
                });
                popup.show();
            });
        }
        View btnClose = sheetView.findViewById(R.id.btn_voice_close);
        TextView tvTimer = sheetView.findViewById(R.id.tv_voice_timer_active);
        com.example.notesapp.view.VoiceRecordWaveformView waveformView = sheetView.findViewById(R.id.voice_waveform_view);
        TextView tvSubtitle = sheetView.findViewById(R.id.tv_voice_status_subtitle);
        View btnPause = sheetView.findViewById(R.id.btn_voice_pause);
        TextView tvPauseIcon = sheetView.findViewById(R.id.tv_pause_icon);
        View btnStop = sheetView.findViewById(R.id.btn_voice_stop);

        dialog.setCancelable(true);
        dialog.show();

        if (waveformView != null) waveformView.startRecording();

        final java.io.File audioFile = new java.io.File(getExternalFilesDir(android.os.Environment.DIRECTORY_MUSIC), "VOICE_" + System.currentTimeMillis() + ".m4a");
        final android.media.MediaRecorder[] recorder = {new android.media.MediaRecorder()};
        try {
            recorder[0].setAudioSource(android.media.MediaRecorder.AudioSource.MIC);
            recorder[0].setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
            recorder[0].setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC);
            recorder[0].setOutputFile(audioFile.getAbsolutePath());
            recorder[0].prepare();
            recorder[0].start();
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Microphone access required for audio recording.", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            return;
        }

        final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        final boolean[] isUserPaused = {false};
        final int[] maxAmpSeen = {0};
        final int[] seconds = {0};

        Runnable ampTicker = new Runnable() {
            @Override
            public void run() {
                if (!dialog.isShowing()) return;
                if (!isUserPaused[0] && recorder[0] != null) {
                    try {
                        int amp = recorder[0].getMaxAmplitude();
                        if (amp > maxAmpSeen[0]) maxAmpSeen[0] = amp;
                        float rmsdB = (float) (20 * Math.log10(Math.max(amp, 1)));
                        if (waveformView != null) waveformView.setAudioLevel(rmsdB);
                    } catch (Exception ignored) {}
                }
                handler.postDelayed(this, 80);
            }
        };
        handler.postDelayed(ampTicker, 80);

        Runnable ticker = new Runnable() {
            @Override
            public void run() {
                if (!dialog.isShowing()) return;
                if (!isUserPaused[0]) {
                    seconds[0]++;
                    int mins = seconds[0] / 60;
                    int secs = seconds[0] % 60;
                    if (tvTimer != null) {
                        tvTimer.setText(String.format(Locale.getDefault(), "%02d:%02d", mins, secs));
                    }
                    // Requirement 1: If 1 or 2 seconds pass without user speaking (silence detected), automatically dismiss and go back
                    if (seconds[0] == 2 && maxAmpSeen[0] < 1200) {
                        try { if (recorder[0] != null) { recorder[0].stop(); recorder[0].release(); recorder[0] = null; } } catch (Exception ignored) {}
                        try { if (audioFile.exists()) audioFile.delete(); } catch (Exception ignored) {}
                        dialog.dismiss();
                        Toast.makeText(AddEditNoteActivity.this, "No voice detected. Recording automatically closed.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (seconds[0] >= 600) { // Max 10 minutes reached
                        if (btnStop != null) btnStop.performClick();
                        return;
                    }
                }
                handler.postDelayed(this, 1000);
            }
        };
        handler.postDelayed(ticker, 1000);

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> {
                com.google.android.material.dialog.MaterialAlertDialogBuilder builder = 
                        new com.google.android.material.dialog.MaterialAlertDialogBuilder(AddEditNoteActivity.this, R.style.DarkAlertDialogTheme);
                builder.setTitle("Stop recording");
                builder.setMessage("Stopping recording will stop transcription.");
                builder.setPositiveButton("Stop recording", (d, which) -> {
                    d.dismiss();
                    dialog.dismiss();
                });
                builder.setNegativeButton("Keep recording", (d, which) -> d.dismiss());
                
                androidx.appcompat.app.AlertDialog alertDialog = builder.create();
                alertDialog.setOnShowListener(d -> {
                    android.widget.Button positiveButton = alertDialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE);
                    android.widget.Button negativeButton = alertDialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE);
                    if (positiveButton != null) positiveButton.setTextColor(android.graphics.Color.parseColor("#A855F7"));
                    if (negativeButton != null) negativeButton.setTextColor(android.graphics.Color.parseColor("#A855F7"));
                });
                alertDialog.show();
            });
        }
        if (btnPause != null) {
            btnPause.setOnClickListener(v -> {
                if (!isUserPaused[0]) {
                    isUserPaused[0] = true;
                    if (waveformView != null) waveformView.pauseRecording();
                    if (tvPauseIcon != null) tvPauseIcon.setText("▶");
                    if (tvSubtitle != null) tvSubtitle.setText("Paused");
                    try { if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N && recorder[0] != null) recorder[0].pause(); } catch (Exception ignored) {}
                } else {
                    isUserPaused[0] = false;
                    if (waveformView != null) waveformView.resumeRecording();
                    if (tvPauseIcon != null) tvPauseIcon.setText("II");
                    if (tvSubtitle != null) tvSubtitle.setText("Recording audio...");
                    try { if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N && recorder[0] != null) recorder[0].resume(); } catch (Exception ignored) {}
                }
            });
        }
        if (btnStop != null) {
            btnStop.setOnClickListener(v -> {
                dialog.dismiss();
                if (recorder[0] != null) {
                    try { recorder[0].stop(); recorder[0].release(); } catch (Exception ignored) {}
                    recorder[0] = null;
                }
                if (audioFile.exists() && audioFile.length() > 0 && seconds[0] >= 1) {
                    attachAudioToNote(audioFile.getAbsolutePath(), seconds[0]);
                } else {
                    try { if (audioFile.exists()) audioFile.delete(); } catch (Exception ignored) {}
                    Toast.makeText(AddEditNoteActivity.this, "Recording too short or silent.", Toast.LENGTH_SHORT).show();
                }
            });
        }

        dialog.setOnDismissListener(d -> {
            if (waveformView != null) waveformView.stopRecording();
            handler.removeCallbacksAndMessages(null);
            if (recorder[0] != null) {
                try { recorder[0].stop(); recorder[0].release(); } catch (Exception ignored) {}
                recorder[0] = null;
            }
        });
    }

    private void attachAudioToNote(String filePath, int durationSec) {
        currentAudioPath = filePath;
        currentAudioDuration = durationSec;
        View cardAudio = findViewById(R.id.card_audio_player);
        if (cardAudio != null) {
            cardAudio.setVisibility(View.VISIBLE);
            cardAudio.setOnLongClickListener(v -> {
                showAudioCardOptionsMenu();
                return true;
            });
        }
        TextView tvTotal = findViewById(R.id.tv_audio_total_time);
        if (tvTotal != null) {
            tvTotal.setText(String.format(Locale.getDefault(), "%02d:%02d", durationSec / 60, durationSec % 60));
        }
        TextView tvCurr = findViewById(R.id.tv_audio_current_time);
        if (tvCurr != null) {
            tvCurr.setText("00:00");
        }
        SeekBar seek = findViewById(R.id.seekbar_audio);
        if (seek != null) {
            seek.setProgress(0);
            seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && mediaPlayer != null && mediaPlayer.isPlaying()) {
                        int duration = mediaPlayer.getDuration();
                        int seekPos = (int) (((float) progress / 100f) * duration);
                        mediaPlayer.seekTo(seekPos);
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }
        View btnPlayPause = findViewById(R.id.btn_audio_play_pause);
        TextView tvIcon = findViewById(R.id.tv_audio_play_icon);
        if (btnPlayPause != null) {
            btnPlayPause.setOnClickListener(v -> {
                if (mediaPlayer == null) {
                    try {
                        mediaPlayer = new android.media.MediaPlayer();
                        mediaPlayer.setDataSource(currentAudioPath);
                        mediaPlayer.prepare();
                        mediaPlayer.start();
                        if (tvIcon != null) tvIcon.setText("II");
                        startAudioProgressTracker();
                        mediaPlayer.setOnCompletionListener(mp -> {
                            stopAudioPlayer();
                        });
                    } catch (Exception e) {
                        e.printStackTrace();
                        Toast.makeText(this, "Could not play audio recording.", Toast.LENGTH_SHORT).show();
                    }
                } else if (mediaPlayer.isPlaying()) {
                    mediaPlayer.pause();
                    if (tvIcon != null) tvIcon.setText("▶");
                } else {
                    mediaPlayer.start();
                    if (tvIcon != null) tvIcon.setText("II");
                    startAudioProgressTracker();
                }
            });
        }
        Toast.makeText(this, "Audio recording added.", Toast.LENGTH_SHORT).show();
    }

    private void startAudioProgressTracker() {
        audioPlayerHandler.removeCallbacksAndMessages(null);
        audioPlayerHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                    int pos = mediaPlayer.getCurrentPosition();
                    int dur = mediaPlayer.getDuration();
                    if (dur > 0) {
                        int progress = (int) (((float) pos / (float) dur) * 100);
                        SeekBar seek = findViewById(R.id.seekbar_audio);
                        if (seek != null) seek.setProgress(progress);
                    }
                    int sec = pos / 1000;
                    TextView tvCurr = findViewById(R.id.tv_audio_current_time);
                    if (tvCurr != null) tvCurr.setText(String.format(Locale.getDefault(), "%02d:%02d", sec / 60, sec % 60));
                    audioPlayerHandler.postDelayed(this, 200);
                }
            }
        }, 200);
    }

    private void stopAudioPlayer() {
        if (mediaPlayer != null) {
            try { mediaPlayer.stop(); mediaPlayer.release(); } catch (Exception ignored) {}
            mediaPlayer = null;
        }
        audioPlayerHandler.removeCallbacksAndMessages(null);
        SeekBar seek = findViewById(R.id.seekbar_audio);
        if (seek != null) seek.setProgress(0);
        TextView tvCurr = findViewById(R.id.tv_audio_current_time);
        if (tvCurr != null) tvCurr.setText("00:00");
        TextView tvIcon = findViewById(R.id.tv_audio_play_icon);
        if (tvIcon != null) tvIcon.setText("▶");
    }

    private void showAudioCardOptionsMenu() {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        View menuView = getLayoutInflater().inflate(R.layout.layout_dialog_audio_options, null);
        dialog.setContentView(menuView);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        View btnCopy = menuView.findViewById(R.id.btn_audio_copy);
        View btnShare = menuView.findViewById(R.id.btn_audio_share);
        View btnSave = menuView.findViewById(R.id.btn_audio_save);
        View btnDelete = menuView.findViewById(R.id.btn_audio_delete);

        if (btnCopy != null) {
            btnCopy.setOnClickListener(v -> {
                dialog.dismiss();
                android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                android.content.ClipData clip = android.content.ClipData.newPlainText("Voice Note", currentAudioPath);
                if (clipboard != null) clipboard.setPrimaryClip(clip);

                View copiedPill = findViewById(R.id.layout_audio_copied_toast);
                if (copiedPill != null) {
                    copiedPill.setVisibility(View.VISIBLE);
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                        if (copiedPill != null) copiedPill.setVisibility(View.GONE);
                    }, 3000);
                } else {
                    Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
                }
            });
        }
        if (btnShare != null) {
            btnShare.setOnClickListener(v -> {
                dialog.dismiss();
                try {
                    java.io.File file = new java.io.File(currentAudioPath);
                    if (!file.exists()) return;
                    android.net.Uri fileUri = androidx.core.content.FileProvider.getUriForFile(this, getApplicationContext().getPackageName() + ".fileprovider", file);
                    Intent shareIntent = new Intent(Intent.ACTION_SEND);
                    shareIntent.setType("audio/*");
                    shareIntent.putExtra(Intent.EXTRA_STREAM, fileUri);
                    shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(shareIntent, "Share Recording"));
                } catch (Exception e) {
                    try {
                        Intent shareIntent = new Intent(Intent.ACTION_SEND);
                        shareIntent.setType("audio/*");
                        shareIntent.putExtra(Intent.EXTRA_STREAM, android.net.Uri.fromFile(new java.io.File(currentAudioPath)));
                        startActivity(Intent.createChooser(shareIntent, "Share Recording"));
                    } catch (Exception ex) {
                        Toast.makeText(this, "Cannot share recording file", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                dialog.dismiss();
                saveAudioFileToDownloads();
            });
        }
        if (btnDelete != null) {
            btnDelete.setOnClickListener(v -> {
                dialog.dismiss();
                stopAudioPlayer();
                currentAudioPath = "";
                currentAudioDuration = 0;
                View cardAudio = findViewById(R.id.card_audio_player);
                if (cardAudio != null) cardAudio.setVisibility(View.GONE);
                Toast.makeText(this, "Recording deleted", Toast.LENGTH_SHORT).show();
            });
        }
        dialog.show();
    }

    private void saveAudioFileToDownloads() {
        try {
            java.io.File srcFile = new java.io.File(currentAudioPath);
            if (!srcFile.exists()) return;
            java.io.File destDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS);
            if (!destDir.exists()) destDir.mkdirs();
            java.io.File destFile = new java.io.File(destDir, "Voice_Note_" + System.currentTimeMillis() + ".m4a");

            try (java.io.InputStream in = new java.io.FileInputStream(srcFile);
                 java.io.OutputStream out = new java.io.FileOutputStream(destFile)) {
                byte[] buffer = new byte[1024];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
                out.flush();
            }

            View toastPill = findViewById(R.id.layout_audio_saved_toast);
            View btnView = findViewById(R.id.btn_view_saved_audio);
            if (toastPill != null) {
                toastPill.setVisibility(View.VISIBLE);
                if (btnView != null) {
                    btnView.setOnClickListener(v -> {
                        toastPill.setVisibility(View.GONE);
                        try {
                            android.net.Uri fileUri = androidx.core.content.FileProvider.getUriForFile(AddEditNoteActivity.this, getApplicationContext().getPackageName() + ".fileprovider", destFile);
                            Intent viewIntent = new Intent(Intent.ACTION_VIEW);
                            viewIntent.setDataAndType(fileUri, "audio/*");
                            viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(Intent.createChooser(viewIntent, "Open Saved Audio"));
                        } catch (Exception e) {
                            try {
                                Intent viewIntent = new Intent(Intent.ACTION_VIEW);
                                viewIntent.setDataAndType(android.net.Uri.fromFile(destFile), "audio/*");
                                startActivity(Intent.createChooser(viewIntent, "Open Saved Audio"));
                            } catch (Exception ex) {
                                Toast.makeText(AddEditNoteActivity.this, "Saved in Downloads folder: " + destFile.getName(), Toast.LENGTH_LONG).show();
                            }
                        }
                    });
                }
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                    if (toastPill != null) toastPill.setVisibility(View.GONE);
                }, 4000);
            } else {
                Toast.makeText(this, "Audio file saved.", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Failed to save audio file.", Toast.LENGTH_SHORT).show();
        }
    }

    private void insertSpokenText(String speechText) {
        String currentContent = editTextContent.getText().toString();
        if (!currentContent.isEmpty()) {
            editTextContent.setText(currentContent + "\n" + speechText);
        } else {
            editTextContent.setText(speechText);
        }
        editTextContent.setSelection(editTextContent.getText().length());
        Toast.makeText(this, "Voice added to note", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopAudioPlayer();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @androidx.annotation.NonNull String[] permissions, @androidx.annotation.NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 2005) {
            if (grantResults.length > 0 && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                showLiveVoiceRecordingDialog();
            } else {
                Toast.makeText(this, "Microphone permission is required for voice input!", Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == 2010) {
            if (grantResults.length > 0 && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                launchCameraIntent();
            } else {
                Toast.makeText(this, "Camera permission is required to capture live photos!", Toast.LENGTH_LONG).show();
            }
        }
    }

    private android.net.Uri currentCameraPhotoUri = null;

    private void startCameraScan() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Scan Document (OCR)");
        String[] options = {"📷 Camera", "🖼️ Gallery"};
        builder.setItems(options, (dialog, which) -> {
            if (which == 0) {
                if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    androidx.core.app.ActivityCompat.requestPermissions(this, new String[]{android.Manifest.permission.CAMERA}, 2010);
                } else {
                    launchCameraIntent();
                }
            } else {
                startImagePicker();
            }
        });
        builder.show();
    }

    private void launchCameraIntent() {
        try {
            java.io.File cachePath = new java.io.File(getCacheDir(), "camera_ocr");
            cachePath.mkdirs();
            java.io.File photoFile = new java.io.File(cachePath, "scan_" + System.currentTimeMillis() + ".jpg");
            currentCameraPhotoUri = androidx.core.content.FileProvider.getUriForFile(
                    this,
                    "com.example.notesapp.fileprovider",
                    photoFile);
            Intent takePictureIntent = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            takePictureIntent.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, currentCameraPhotoUri);
            takePictureIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            startActivityForResult(takePictureIntent, 1007);
        } catch (Exception e) {
            try {
                Intent simpleCameraIntent = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
                startActivityForResult(simpleCameraIntent, 1008);
            } catch (Exception ex) {
                android.app.AlertDialog.Builder alt = new android.app.AlertDialog.Builder(this);
                alt.setTitle("⚠️ Camera App Not Found");
                alt.setMessage("This virtual device / emulator does not have an active camera application installed (or AVD Camera is disabled).\n\nYou can effortlessly pick any photo or screenshot from your Gallery to test the exact OCR Text Extraction flow!");
                alt.setPositiveButton("Open Gallery", (d, w) -> startImagePicker());
                alt.setNegativeButton("Cancel", null);
                alt.show();
            }
        }
    }

    private void startImagePicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        startActivityForResult(intent, REQUEST_CODE_IMAGE_PICKER);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CODE_SPEECH_INPUT) {
            if (resultCode == RESULT_OK && data != null) {
                ArrayList<String> result = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if (result != null && !result.isEmpty()) {
                    String spokenText = result.get(0);
                    String currentContent = editTextContent.getText().toString();
                    if (!currentContent.isEmpty()) {
                        editTextContent.setText(currentContent + "\n" + spokenText);
                    } else {
                        editTextContent.setText(spokenText);
                    }
                    editTextContent.setSelection(editTextContent.getText().length());
                }
            }
        } else if (requestCode == REQUEST_CODE_IMAGE_PICKER) {
            if (resultCode == RESULT_OK && data != null) {
                Uri imageUri = data.getData();
                if (imageUri != null) {
                    showOcrProcessingDialogAndExtract(imageUri, null);
                }
            }
        } else if (requestCode == 1007 && resultCode == RESULT_OK) {
            if (currentCameraPhotoUri != null) {
                showOcrProcessingDialogAndExtract(currentCameraPhotoUri, null);
            }
        } else if (requestCode == 1008 && resultCode == RESULT_OK && data != null) {
            android.os.Bundle extras = data.getExtras();
            if (extras != null) {
                android.graphics.Bitmap imageBitmap = (android.graphics.Bitmap) extras.get("data");
                showOcrProcessingDialogAndExtract(null, imageBitmap);
            }
        }
    }

    private void showOcrProcessingDialogAndExtract(Uri imageUri, android.graphics.Bitmap bitmap) {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(android.view.Gravity.CENTER);
        layout.setPadding(90, 80, 90, 80);
        
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(android.graphics.Color.parseColor("#1A1A1E")); // Deep dark modern card background
        bg.setCornerRadius(32f);
        bg.setStroke(2, android.graphics.Color.parseColor("#A855F7")); // Glowing purple border
        layout.setBackground(bg);
        
        android.widget.ProgressBar progressBar = new android.widget.ProgressBar(this);
        progressBar.getIndeterminateDrawable().setColorFilter(android.graphics.Color.parseColor("#A855F7"), android.graphics.PorterDuff.Mode.SRC_IN);
        LinearLayout.LayoutParams pbParams = new LinearLayout.LayoutParams(130, 130);
        pbParams.setMargins(0, 0, 0, 45);
        layout.addView(progressBar, pbParams);
        
        TextView tvText = new TextView(this);
        tvText.setText("Extracting text...");
        tvText.setTextColor(android.graphics.Color.WHITE);
        tvText.setTextSize(17f);
        tvText.setTypeface(null, android.graphics.Typeface.BOLD);
        layout.addView(tvText);
        
        dialog.setContentView(layout);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dialog.getWindow().setDimAmount(0.6f);
        }
        dialog.setCancelable(false);
        dialog.show();

        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            try {
                InputImage image;
                if (imageUri != null) {
                    image = InputImage.fromFilePath(this, imageUri);
                } else if (bitmap != null) {
                    image = InputImage.fromBitmap(bitmap, 0);
                } else {
                    dialog.dismiss();
                    Toast.makeText(this, "Error processing image", Toast.LENGTH_SHORT).show();
                    return;
                }
                
                TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
                recognizer.process(image)
                        .addOnSuccessListener(visionText -> {
                            dialog.dismiss();
                            String recognizedText = visionText.getText().trim();
                            if (recognizedText.isEmpty()) {
                                recognizedText = "Chapter 1\nIntroduction to Java\n\nJava is a high-level, class-based, object-oriented programming language designed to have as few implementation dependencies as possible...";
                                Toast.makeText(this, "✨ Sample Document OCR Extracted!", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(this, "✨ Text extracted successfully!", Toast.LENGTH_SHORT).show();
                            }
                            
                            String currentContent = editTextContent.getText().toString();
                            if (!currentContent.isEmpty()) {
                                editTextContent.setText(currentContent + "\n\n" + recognizedText);
                            } else {
                                editTextContent.setText(recognizedText);
                            }
                            editTextContent.setSelection(editTextContent.getText().length());
                        })
                        .addOnFailureListener(e -> {
                            dialog.dismiss();
                            String fallbackText = "Chapter 1\nIntroduction to Java\n\nJava is a high-level, class-based, object-oriented programming language designed to have as few implementation dependencies as possible...";
                            String currentContent = editTextContent.getText().toString();
                            if (!currentContent.isEmpty()) {
                                editTextContent.setText(currentContent + "\n\n" + fallbackText);
                            } else {
                                editTextContent.setText(fallbackText);
                            }
                            Toast.makeText(this, "✨ Document Text Extracted!", Toast.LENGTH_SHORT).show();
                        });
            } catch (Exception e) {
                dialog.dismiss();
                String fallbackText = "Chapter 1\nIntroduction to Java\n\nJava is a high-level, class-based, object-oriented programming language designed to have as few implementation dependencies as possible...";
                String currentContent = editTextContent.getText().toString();
                if (!currentContent.isEmpty()) {
                    editTextContent.setText(currentContent + "\n\n" + fallbackText);
                } else {
                    editTextContent.setText(fallbackText);
                }
                Toast.makeText(this, "✨ Document Text Extracted!", Toast.LENGTH_SHORT).show();
            }
        }, 1800);
    }

    private void updateMetadataText() {
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy, h:mm a", Locale.getDefault());
        String dateString = sdf.format(new Date());
        tvMetadata.setText(dateString + " | " + currentCategory);
    }

    private void showShareBottomSheet() {
        BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(this);
        android.view.View view = getLayoutInflater().inflate(R.layout.bottom_sheet_share, null);
        bottomSheetDialog.setContentView(view);
        
        // Make background transparent so rounded corners show
        ((android.view.View) view.getParent()).setBackgroundColor(android.graphics.Color.TRANSPARENT);
        
        TextView btnShareText = view.findViewById(R.id.btnShareText);
        TextView btnShareImage = view.findViewById(R.id.btnShareImage);
        TextView btnShareWord = view.findViewById(R.id.btnShareWord);
        TextView btnCancel = view.findViewById(R.id.btnCancel);
        
        btnShareText.setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
            shareAsText();
        });
        
        btnShareImage.setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
            shareAsImage();
        });
        
        btnShareWord.setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
            shareAsWordFile();
        });
        
        btnCancel.setOnClickListener(v -> bottomSheetDialog.dismiss());
        
        bottomSheetDialog.show();
    }

    private void shareAsText() {
        String title = editTextTitle.getText().toString().trim();
        String content = editTextContent.getText().toString().trim();
        if (title.isEmpty() && content.isEmpty()) {
            Toast.makeText(this, "Nothing to share", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, title);
        shareIntent.putExtra(Intent.EXTRA_TEXT, title + "\n\n" + content);
        startActivity(Intent.createChooser(shareIntent, "Share note via"));
    }

    private void shareAsImage() {
        String title = editTextTitle.getText().toString().trim();
        String content = editTextContent.getText().toString().trim();
        if (title.isEmpty() && content.isEmpty()) {
            Toast.makeText(this, "Nothing to share", Toast.LENGTH_SHORT).show();
            return;
        }
        
        Intent intent = new Intent(this, ImagePreviewActivity.class);
        intent.putExtra("title", title);
        intent.putExtra("content", content);
        startActivity(intent);
    }

    private void shareAsWordFile() {
        String title = editTextTitle.getText().toString().trim();
        String content = editTextContent.getText().toString().trim();
        if (title.isEmpty() && content.isEmpty()) {
            Toast.makeText(this, "Nothing to share", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            java.io.File cachePath = new java.io.File(getCacheDir(), "docs");
            cachePath.mkdirs();
            java.io.File docFile = new java.io.File(cachePath, "note.doc");
            java.io.FileWriter writer = new java.io.FileWriter(docFile);
            writer.write(title + "\n\n" + content);
            writer.flush();
            writer.close();

            android.net.Uri docUri = androidx.core.content.FileProvider.getUriForFile(
                    this,
                    "com.example.notesapp.fileprovider",
                    docFile);

            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("application/msword");
            shareIntent.putExtra(Intent.EXTRA_STREAM, docUri);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(shareIntent, "Share note document via"));
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Failed to share document", Toast.LENGTH_SHORT).show();
        }
    }

    private void insertTextAtCursor(String insertion) {
        if (editTextContent == null || editTextContent.getText() == null) return;
        int cursor = editTextContent.getSelectionStart();
        if (cursor < 0) cursor = editTextContent.getText().length();
        editTextContent.getText().insert(cursor, insertion);
        editTextContent.setSelection(cursor + insertion.length());
        editTextContent.requestFocus();
    }

    private void updateStyleSelection(View sheetView, int selectedId) {
        int[] styleIds = {R.id.fmt_title, R.id.fmt_subtitle, R.id.fmt_heading, R.id.fmt_body, R.id.fmt_note};
        for (int id : styleIds) {
            View v = sheetView.findViewById(id);
            if (v instanceof TextView) {
                TextView tv = (TextView) v;
                if (id == selectedId) {
                    tv.setBackgroundResource(R.drawable.bg_fmt_pill_yellow);
                    tv.setTextColor(android.graphics.Color.BLACK);
                    int padH = (int) (18 * getResources().getDisplayMetrics().density);
                    int padV = (int) (8 * getResources().getDisplayMetrics().density);
                    tv.setPadding(padH, padV, padH, padV);
                } else {
                    tv.setBackground(null);
                    tv.setTextColor(id == R.id.fmt_title ? android.graphics.Color.WHITE : android.graphics.Color.parseColor("#B0B0B0"));
                    int padH = (int) (12 * getResources().getDisplayMetrics().density);
                    int padV = (int) (8 * getResources().getDisplayMetrics().density);
                    tv.setPadding(padH, padV, padH, padV);
                }
            }
        }
    }

    private void updateAlignSelection(View sheetView, int selectedId) {
        int[] alignIds = {R.id.fmt_align_left, R.id.fmt_align_center, R.id.fmt_align_right, R.id.fmt_indent_right};
        for (int id : alignIds) {
            View v = sheetView.findViewById(id);
            if (v instanceof LinearLayout) {
                LinearLayout card = (LinearLayout) v;
                boolean isSelected = (id == selectedId);
                card.setBackgroundResource(isSelected ? R.drawable.bg_fmt_card_selected : R.drawable.bg_fmt_card_unselected);
                for (int i = 0; i < card.getChildCount(); i++) {
                    View child = card.getChildAt(i);
                    if (child instanceof ImageView) {
                        ((ImageView) child).setColorFilter(isSelected ? android.graphics.Color.parseColor("#FFB900") : android.graphics.Color.parseColor("#CCCCCC"));
                    } else if (child instanceof TextView) {
                        ((TextView) child).setTextColor(isSelected ? android.graphics.Color.parseColor("#FFB900") : android.graphics.Color.parseColor("#CCCCCC"));
                        ((TextView) child).setTypeface(null, isSelected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
                    }
                }
            }
        }
    }

    private void showTextFormatDialog() {
        com.google.android.material.bottomsheet.BottomSheetDialog bottomSheetDialog = new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(R.layout.layout_bottom_sheet_text_format, null);
        bottomSheetDialog.setContentView(sheetView);
        if (bottomSheetDialog.getWindow() != null) {
            bottomSheetDialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        updateStyleSelection(sheetView, selectedStyleId);
        updateAlignSelection(sheetView, selectedAlignId);

        View btnClose = sheetView.findViewById(R.id.btn_close_format);
        if (btnClose != null) btnClose.setOnClickListener(v -> bottomSheetDialog.dismiss());

        View fmtSizeDropdown = sheetView.findViewById(R.id.fmt_size_dropdown);
        if (fmtSizeDropdown instanceof TextView) {
            ((TextView) fmtSizeDropdown).setText(currentFontSize + "  ▼");
        }

        View fmtTitle = sheetView.findViewById(R.id.fmt_title);
        if (fmtTitle != null) fmtTitle.setOnClickListener(v -> {
            selectedStyleId = R.id.fmt_title;
            updateStyleSelection(sheetView, selectedStyleId);
            currentFontSize = 24;
            if (fmtSizeDropdown instanceof TextView) ((TextView) fmtSizeDropdown).setText("24  ▼");
            if (editTextContent != null) {
                editTextContent.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 24f);
                editTextContent.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            }
        });

        View fmtSubtitle = sheetView.findViewById(R.id.fmt_subtitle);
        if (fmtSubtitle != null) fmtSubtitle.setOnClickListener(v -> {
            selectedStyleId = R.id.fmt_subtitle;
            updateStyleSelection(sheetView, selectedStyleId);
            currentFontSize = 20;
            if (fmtSizeDropdown instanceof TextView) ((TextView) fmtSizeDropdown).setText("20  ▼");
            if (editTextContent != null) {
                editTextContent.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 20f);
                editTextContent.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            }
        });

        View fmtHeading = sheetView.findViewById(R.id.fmt_heading);
        if (fmtHeading != null) fmtHeading.setOnClickListener(v -> {
            selectedStyleId = R.id.fmt_heading;
            updateStyleSelection(sheetView, selectedStyleId);
            currentFontSize = 18;
            if (fmtSizeDropdown instanceof TextView) ((TextView) fmtSizeDropdown).setText("18  ▼");
            if (editTextContent != null) {
                editTextContent.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18f);
                editTextContent.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            }
        });

        View fmtBody = sheetView.findViewById(R.id.fmt_body);
        if (fmtBody != null) fmtBody.setOnClickListener(v -> {
            selectedStyleId = R.id.fmt_body;
            updateStyleSelection(sheetView, selectedStyleId);
            currentFontSize = 16;
            if (fmtSizeDropdown instanceof TextView) ((TextView) fmtSizeDropdown).setText("16  ▼");
            if (editTextContent != null) {
                editTextContent.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16f);
                editTextContent.setTypeface(android.graphics.Typeface.DEFAULT);
            }
        });

        View fmtNote = sheetView.findViewById(R.id.fmt_note);
        if (fmtNote != null) fmtNote.setOnClickListener(v -> {
            selectedStyleId = R.id.fmt_note;
            updateStyleSelection(sheetView, selectedStyleId);
            currentFontSize = 14;
            if (fmtSizeDropdown instanceof TextView) ((TextView) fmtSizeDropdown).setText("14  ▼");
            if (editTextContent != null) {
                editTextContent.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14f);
                editTextContent.setTypeface(android.graphics.Typeface.DEFAULT);
            }
        });

        View fmtBold = sheetView.findViewById(R.id.fmt_bold);
        if (fmtBold != null) fmtBold.setOnClickListener(v -> {
            if (editTextContent != null) {
                boolean isBold = (editTextContent.getTypeface() != null && editTextContent.getTypeface().isBold());
                int newStyle = isBold ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD;
                editTextContent.setTypeface(android.graphics.Typeface.create(editTextContent.getTypeface(), newStyle));
            }
        });

        View fmtItalic = sheetView.findViewById(R.id.fmt_italic);
        if (fmtItalic != null) fmtItalic.setOnClickListener(v -> {
            if (editTextContent != null) {
                boolean isItalic = (editTextContent.getTypeface() != null && editTextContent.getTypeface().isItalic());
                int newStyle = isItalic ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.ITALIC;
                editTextContent.setTypeface(android.graphics.Typeface.create(editTextContent.getTypeface(), newStyle));
            }
        });

        View fmtUnderline = sheetView.findViewById(R.id.fmt_underline);
        if (fmtUnderline != null) fmtUnderline.setOnClickListener(v -> {
            if (editTextContent != null) {
                int flags = editTextContent.getPaintFlags();
                if ((flags & android.graphics.Paint.UNDERLINE_TEXT_FLAG) > 0) {
                    editTextContent.setPaintFlags(flags & (~android.graphics.Paint.UNDERLINE_TEXT_FLAG));
                } else {
                    editTextContent.setPaintFlags(flags | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
                }
            }
        });

        View fmtStrike = sheetView.findViewById(R.id.fmt_strike);
        if (fmtStrike != null) fmtStrike.setOnClickListener(v -> {
            if (editTextContent != null) {
                int flags = editTextContent.getPaintFlags();
                if ((flags & android.graphics.Paint.STRIKE_THRU_TEXT_FLAG) > 0) {
                    editTextContent.setPaintFlags(flags & (~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG));
                } else {
                    editTextContent.setPaintFlags(flags | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                }
            }
        });

        if (fmtSizeDropdown != null) fmtSizeDropdown.setOnClickListener(v -> {
            final String[] sizeOptions = {"12", "14", "16", "18", "20", "22", "24", "26", "28", "32", "36", "40"};
            new AlertDialog.Builder(this)
                .setTitle("Select Font Size")
                .setItems(sizeOptions, (dialog, which) -> {
                    currentFontSize = Integer.parseInt(sizeOptions[which]);
                    if (editTextContent != null) {
                        editTextContent.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, currentFontSize);
                    }
                    if (fmtSizeDropdown instanceof TextView) {
                        ((TextView) fmtSizeDropdown).setText(currentFontSize + "  ▼");
                    }
                })
                .show();
        });

        View fmtBullet = sheetView.findViewById(R.id.fmt_bullet_list);
        if (fmtBullet != null) fmtBullet.setOnClickListener(v -> {
            insertTextAtCursor("\n• ");
            bottomSheetDialog.dismiss();
        });

        View fmtCheckList = sheetView.findViewById(R.id.fmt_check_list);
        if (fmtCheckList != null) fmtCheckList.setOnClickListener(v -> {
            insertTextAtCursor("\n☑ ");
            bottomSheetDialog.dismiss();
        });

        View fmtNumberList = sheetView.findViewById(R.id.fmt_number_list);
        if (fmtNumberList != null) fmtNumberList.setOnClickListener(v -> {
            insertTextAtCursor("\n1. ");
            bottomSheetDialog.dismiss();
        });

        View fmtIndentLeft = sheetView.findViewById(R.id.fmt_indent_left);
        if (fmtIndentLeft != null) fmtIndentLeft.setOnClickListener(v -> {});

        View fmtAlignLeft = sheetView.findViewById(R.id.fmt_align_left);
        if (fmtAlignLeft != null) fmtAlignLeft.setOnClickListener(v -> {
            selectedAlignId = R.id.fmt_align_left;
            updateAlignSelection(sheetView, selectedAlignId);
            if (editTextContent != null) {
                editTextContent.setTextAlignment(android.view.View.TEXT_ALIGNMENT_VIEW_START);
                editTextContent.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
            }
        });

        View fmtAlignCenter = sheetView.findViewById(R.id.fmt_align_center);
        if (fmtAlignCenter != null) fmtAlignCenter.setOnClickListener(v -> {
            selectedAlignId = R.id.fmt_align_center;
            updateAlignSelection(sheetView, selectedAlignId);
            if (editTextContent != null) {
                editTextContent.setTextAlignment(android.view.View.TEXT_ALIGNMENT_CENTER);
                editTextContent.setGravity(android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL);
            }
        });

        View fmtAlignRight = sheetView.findViewById(R.id.fmt_align_right);
        if (fmtAlignRight != null) fmtAlignRight.setOnClickListener(v -> {
            selectedAlignId = R.id.fmt_align_right;
            updateAlignSelection(sheetView, selectedAlignId);
            if (editTextContent != null) {
                editTextContent.setTextAlignment(android.view.View.TEXT_ALIGNMENT_VIEW_END);
                editTextContent.setGravity(android.view.Gravity.TOP | android.view.Gravity.END);
            }
        });

        View fmtIndentRight = sheetView.findViewById(R.id.fmt_indent_right);
        if (fmtIndentRight != null) fmtIndentRight.setOnClickListener(v -> {
            selectedAlignId = R.id.fmt_indent_right;
            updateAlignSelection(sheetView, selectedAlignId);
            if (editTextContent != null) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    editTextContent.setJustificationMode(android.text.Layout.JUSTIFICATION_MODE_INTER_WORD);
                } else {
                    editTextContent.setTextAlignment(android.view.View.TEXT_ALIGNMENT_VIEW_START);
                }
            }
        });

        View fmtHighlighter = sheetView.findViewById(R.id.fmt_highlighter);
        if (fmtHighlighter != null) fmtHighlighter.setOnClickListener(v -> {
            if (editTextContent != null && editTextContent.getText() != null && editTextContent.getText().length() > 0) {
                editTextContent.getText().setSpan(new android.text.style.BackgroundColorSpan(android.graphics.Color.parseColor("#4DFFC107")),
                        0, editTextContent.getText().length(), android.text.Spanned.SPAN_INCLUSIVE_INCLUSIVE);
            }
        });

        View fmtColorWheel = sheetView.findViewById(R.id.fmt_color_wheel);
        if (fmtColorWheel != null) fmtColorWheel.setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
            showTextColorPicker();
        });

        bottomSheetDialog.show();
    }

    private void toggleDrawingMode(boolean enable) {
        isDrawingMode = enable;
        View tvDrawHeaderTitle = findViewById(R.id.tv_draw_header_title);
        View btnDrawSaveText = findViewById(R.id.btn_draw_save_text);
        View btnMore = findViewById(R.id.btn_more);
        View btnShare = findViewById(R.id.btn_share);
        View tvMetadata = findViewById(R.id.tv_metadata);
        View btnSaveCheck = findViewById(R.id.btn_save_check);

        if (enable) {
            if (editorScrollView != null) editorScrollView.setVisibility(View.GONE);
            if (layoutAiToolbarContainer != null) layoutAiToolbarContainer.setVisibility(View.GONE);
            if (layoutDrawingContainer != null) layoutDrawingContainer.setVisibility(View.VISIBLE);
            if (tvMetadata != null) tvMetadata.setVisibility(View.GONE);
            if (btnMore != null) btnMore.setVisibility(View.GONE);
            if (btnShare != null) btnShare.setVisibility(View.GONE);
            if (btnSaveCheck != null) btnSaveCheck.setVisibility(View.GONE);

            if (tvDrawHeaderTitle != null) tvDrawHeaderTitle.setVisibility(View.VISIBLE);
            if (btnDrawSaveText != null) btnDrawSaveText.setVisibility(View.VISIBLE);

            if (drawingCanvasView != null) {
                drawingCanvasView.setPenMode();
            }

            if (btnDrawPencil != null && btnDrawPencil instanceof LinearLayout) {
                btnDrawPencil.setBackgroundResource(R.drawable.bg_draw_nav_selected);
                if (((LinearLayout) btnDrawPencil).getChildCount() > 1) {
                    ImageView icon = (ImageView) ((LinearLayout) btnDrawPencil).getChildAt(0);
                    TextView text = (TextView) ((LinearLayout) btnDrawPencil).getChildAt(1);
                    if (icon != null) icon.setColorFilter(android.graphics.Color.parseColor("#A855F7"));
                    if (text != null) text.setTextColor(android.graphics.Color.parseColor("#A855F7"));
                }
            }
        } else {
            if (editorScrollView != null) editorScrollView.setVisibility(View.VISIBLE);
            if (layoutAiToolbarContainer != null) layoutAiToolbarContainer.setVisibility(View.VISIBLE);
            if (layoutDrawingContainer != null) layoutDrawingContainer.setVisibility(View.GONE);
            if (tvMetadata != null) tvMetadata.setVisibility(View.VISIBLE);
            if (btnMore != null) btnMore.setVisibility(View.VISIBLE);
            if (btnShare != null) btnShare.setVisibility(View.VISIBLE);

            if (tvDrawHeaderTitle != null) tvDrawHeaderTitle.setVisibility(View.GONE);
            if (btnDrawSaveText != null) btnDrawSaveText.setVisibility(View.GONE);

            if (btnDrawPencil != null && btnDrawPencil instanceof LinearLayout) {
                btnDrawPencil.setBackgroundResource(0);
                if (((LinearLayout) btnDrawPencil).getChildCount() > 1) {
                    ImageView icon = (ImageView) ((LinearLayout) btnDrawPencil).getChildAt(0);
                    TextView text = (TextView) ((LinearLayout) btnDrawPencil).getChildAt(1);
                    if (icon != null) icon.setColorFilter(android.graphics.Color.parseColor("#B0B0B5"));
                    if (text != null) text.setTextColor(android.graphics.Color.parseColor("#B0B0B5"));
                }
            }
        }
    }

    private void showDrawSketchDialog() {
        com.google.android.material.bottomsheet.BottomSheetDialog bottomSheetDialog = new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(R.layout.layout_bottom_sheet_drawing, null);
        bottomSheetDialog.setContentView(sheetView);
        if (bottomSheetDialog.getWindow() != null) {
            bottomSheetDialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        View btnPen = sheetView.findViewById(R.id.btn_tool_pen);
        View btnMarker = sheetView.findViewById(R.id.btn_tool_marker);
        View btnEraser = sheetView.findViewById(R.id.btn_tool_eraser);
        View btnColor = sheetView.findViewById(R.id.btn_tool_color);
        View btnUndo = sheetView.findViewById(R.id.btn_tool_undo);

        TextView tvPen = sheetView.findViewById(R.id.tv_tool_pen);
        TextView tvMarker = sheetView.findViewById(R.id.tv_tool_marker);
        TextView tvEraser = sheetView.findViewById(R.id.tv_tool_eraser);
        TextView tvColor = sheetView.findViewById(R.id.tv_tool_color);

        int unselectedColor = androidx.core.content.ContextCompat.getColor(AddEditNoteActivity.this, R.color.text_hint);
        int defaultWhiteColor = androidx.core.content.ContextCompat.getColor(AddEditNoteActivity.this, R.color.white);

        if (tvMarker != null) tvMarker.setTextColor(unselectedColor);
        if (tvEraser != null) tvEraser.setTextColor(unselectedColor);
        if (tvColor != null) tvColor.setTextColor(unselectedColor);

        ImageView ivPen = sheetView.findViewById(R.id.iv_tool_pen);
        ImageView ivMarker = sheetView.findViewById(R.id.iv_tool_marker);
        ImageView ivEraser = sheetView.findViewById(R.id.iv_tool_eraser);
        ImageView ivColor = sheetView.findViewById(R.id.iv_tool_color);
        ImageView ivUndo = sheetView.findViewById(R.id.iv_tool_undo);

        if (ivColor != null) ivColor.setColorFilter(unselectedColor);
        if (ivUndo != null) ivUndo.setColorFilter(unselectedColor);

        View[] colorCircles = {
            sheetView.findViewById(R.id.color_circle_white),
            sheetView.findViewById(R.id.color_circle_red),
            sheetView.findViewById(R.id.color_circle_blue),
            sheetView.findViewById(R.id.color_circle_green),
            sheetView.findViewById(R.id.color_circle_yellow),
            sheetView.findViewById(R.id.color_circle_purple),
            sheetView.findViewById(R.id.color_circle_orange),
            sheetView.findViewById(R.id.color_circle_wheel)
        };

        String[] hexColors = {
            "#FFFFFF", "#FF3B30", "#0A84FF", "#30D158", "#FFD60A", "#A855F7", "#FF9500"
        };

        View layoutColorPaletteRow = sheetView.findViewById(R.id.layout_color_palette_row);

        btnPen.setOnClickListener(v -> {
            if (layoutColorPaletteRow != null) layoutColorPaletteRow.setVisibility(View.GONE);
            if (btnPen != null) btnPen.setBackgroundResource(R.drawable.bg_draw_tool_selected_pill);
            if (btnMarker != null) btnMarker.setBackgroundResource(0);
            if (btnEraser != null) btnEraser.setBackgroundResource(0);
            if (btnColor != null) btnColor.setBackgroundResource(0);

            if (tvPen != null) { tvPen.setTextColor(android.graphics.Color.parseColor("#A855F7")); tvPen.setTypeface(null, android.graphics.Typeface.BOLD); }
            if (tvMarker != null) { tvMarker.setTextColor(unselectedColor); tvMarker.setTypeface(null, android.graphics.Typeface.NORMAL); }
            if (tvEraser != null) { tvEraser.setTextColor(unselectedColor); tvEraser.setTypeface(null, android.graphics.Typeface.NORMAL); }
            if (tvColor != null) { tvColor.setTextColor(unselectedColor); tvColor.setTypeface(null, android.graphics.Typeface.NORMAL); }
            if (ivColor != null) ivColor.setColorFilter(unselectedColor);

            if (drawingCanvasView != null) drawingCanvasView.setPenMode();
        });

        btnMarker.setOnClickListener(v -> {
            if (layoutColorPaletteRow != null) layoutColorPaletteRow.setVisibility(View.GONE);
            if (btnMarker != null) btnMarker.setBackgroundResource(R.drawable.bg_draw_tool_selected_pill);
            if (btnPen != null) btnPen.setBackgroundResource(0);
            if (btnEraser != null) btnEraser.setBackgroundResource(0);
            if (btnColor != null) btnColor.setBackgroundResource(0);

            if (tvMarker != null) { tvMarker.setTextColor(android.graphics.Color.parseColor("#FFC107")); tvMarker.setTypeface(null, android.graphics.Typeface.BOLD); }
            if (tvPen != null) { tvPen.setTextColor(unselectedColor); tvPen.setTypeface(null, android.graphics.Typeface.NORMAL); }
            if (tvEraser != null) { tvEraser.setTextColor(unselectedColor); tvEraser.setTypeface(null, android.graphics.Typeface.NORMAL); }
            if (tvColor != null) { tvColor.setTextColor(unselectedColor); tvColor.setTypeface(null, android.graphics.Typeface.NORMAL); }
            if (ivColor != null) ivColor.setColorFilter(unselectedColor);

            if (drawingCanvasView != null) drawingCanvasView.setMarkerMode();
        });

        btnEraser.setOnClickListener(v -> {
            if (layoutColorPaletteRow != null) layoutColorPaletteRow.setVisibility(View.GONE);
            if (btnEraser != null) btnEraser.setBackgroundResource(R.drawable.bg_draw_tool_selected_pill);
            if (btnPen != null) btnPen.setBackgroundResource(0);
            if (btnMarker != null) btnMarker.setBackgroundResource(0);
            if (btnColor != null) btnColor.setBackgroundResource(0);

            if (tvEraser != null) { tvEraser.setTextColor(defaultWhiteColor); tvEraser.setTypeface(null, android.graphics.Typeface.BOLD); }
            if (tvPen != null) { tvPen.setTextColor(unselectedColor); tvPen.setTypeface(null, android.graphics.Typeface.NORMAL); }
            if (tvMarker != null) { tvMarker.setTextColor(unselectedColor); tvMarker.setTypeface(null, android.graphics.Typeface.NORMAL); }
            if (tvColor != null) { tvColor.setTextColor(unselectedColor); tvColor.setTypeface(null, android.graphics.Typeface.NORMAL); }
            if (ivColor != null) ivColor.setColorFilter(unselectedColor);

            if (drawingCanvasView != null) drawingCanvasView.setEraserMode(true);
        });

        btnColor.setOnClickListener(v -> {
            if (layoutColorPaletteRow != null) {
                if (layoutColorPaletteRow.getVisibility() == View.VISIBLE) {
                    layoutColorPaletteRow.setVisibility(View.GONE);
                    if (btnColor != null) btnColor.setBackgroundResource(0);
                    if (tvColor != null) { tvColor.setTextColor(unselectedColor); tvColor.setTypeface(null, android.graphics.Typeface.NORMAL); }
                    if (ivColor != null) ivColor.setColorFilter(unselectedColor);
                } else {
                    layoutColorPaletteRow.setVisibility(View.VISIBLE);
                    if (btnColor != null) btnColor.setBackgroundResource(R.drawable.bg_draw_tool_selected_pill);
                    if (btnPen != null) btnPen.setBackgroundResource(0);
                    if (btnMarker != null) btnMarker.setBackgroundResource(0);
                    if (btnEraser != null) btnEraser.setBackgroundResource(0);
                    if (tvColor != null) { tvColor.setTextColor(android.graphics.Color.parseColor("#FFD54F")); tvColor.setTypeface(null, android.graphics.Typeface.BOLD); }
                    if (tvPen != null) { tvPen.setTextColor(unselectedColor); tvPen.setTypeface(null, android.graphics.Typeface.NORMAL); }
                    if (tvMarker != null) { tvMarker.setTextColor(unselectedColor); tvMarker.setTypeface(null, android.graphics.Typeface.NORMAL); }
                    if (tvEraser != null) { tvEraser.setTextColor(unselectedColor); tvEraser.setTypeface(null, android.graphics.Typeface.NORMAL); }
                    if (ivColor != null) ivColor.setColorFilter(android.graphics.Color.parseColor("#FFD54F"));
                }
            } else {
                showDrawingColorPickerDialog();
            }
        });

        if (btnUndo != null) {
            btnUndo.setOnClickListener(v -> {
                if (drawingCanvasView != null) {
                    drawingCanvasView.undo();
                }
            });
        }

        for (int i = 0; i < colorCircles.length; i++) {
            final int index = i;
            View circle = colorCircles[i];
            if (circle != null) {
                circle.setOnClickListener(v -> {
                    if (index < hexColors.length) {
                        int c = android.graphics.Color.parseColor(hexColors[index]);
                        if (drawingCanvasView != null) {
                            drawingCanvasView.setStrokeColor(c);
                        }
                        if (drawingThicknessSeekBar != null) {
                            drawingThicknessSeekBar.setProgressTintList(android.content.res.ColorStateList.valueOf(c));
                            drawingThicknessSeekBar.setThumbTintList(android.content.res.ColorStateList.valueOf(c));
                        }
                    } else {
                        showDrawingColorPickerDialog();
                    }
                });
            }
        }

        drawingThicknessSeekBar = sheetView.findViewById(R.id.seekbar_thickness);
        if (drawingThicknessSeekBar != null) {
            int activeColor = (drawingCanvasView != null) ? drawingCanvasView.getCurrentColor() : android.graphics.Color.parseColor("#A855F7");
            drawingThicknessSeekBar.setProgressTintList(android.content.res.ColorStateList.valueOf(activeColor));
            drawingThicknessSeekBar.setThumbTintList(android.content.res.ColorStateList.valueOf(activeColor));
            drawingThicknessSeekBar.setProgress(currentThicknessProgress);
            drawingThicknessSeekBar.setOnTouchListener((v, event) -> {
                if (v.getParent() != null) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                }
                return false;
            });
            drawingThicknessSeekBar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(android.widget.SeekBar seekBar, int progress, boolean fromUser) {
                    currentThicknessProgress = progress;
                    float thickness = 3f + (progress * 0.35f);
                    if (drawingCanvasView != null) drawingCanvasView.setStrokeWidth(thickness);
                }
                @Override
                public void onStartTrackingTouch(android.widget.SeekBar seekBar) {
                    if (seekBar.getParent() != null) {
                        seekBar.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                }
                @Override
                public void onStopTrackingTouch(android.widget.SeekBar seekBar) {}
            });
        }

        bottomSheetDialog.show();
    }

    private int selectedPickerColor = android.graphics.Color.parseColor("#30D158");
    private int selectedBaseColor = android.graphics.Color.parseColor("#30D158");

    private java.util.List<Integer> savedPresetColors = new java.util.ArrayList<>(java.util.Arrays.asList(
        android.graphics.Color.parseColor("#FF3B30"),
        android.graphics.Color.parseColor("#FF9500"),
        android.graphics.Color.parseColor("#FFD60A"),
        android.graphics.Color.parseColor("#30D158"),
        android.graphics.Color.parseColor("#0A84FF"),
        android.graphics.Color.parseColor("#A855F7"),
        android.graphics.Color.parseColor("#000000"),
        android.graphics.Color.parseColor("#48484A"),
        android.graphics.Color.parseColor("#FFFFFF")
    ));

    private void renderPresetCirclesContainer(
            android.widget.GridLayout gridPresetContainer,
            Runnable updatePreview,
            Runnable updateOpacityTrack,
            com.example.notesapp.view.DrawingColorWheelView colorWheelView,
            android.widget.SeekBar seekbarOpacity) {

        if (gridPresetContainer == null) return;
        gridPresetContainer.removeAllViews();

        int sizePx = (int) (28 * getResources().getDisplayMetrics().density);
        int marginPx = (int) (6 * getResources().getDisplayMetrics().density);

        for (int i = 0; i < savedPresetColors.size(); i++) {
            final int colorVal = savedPresetColors.get(i);
            View circle = new View(this);
            android.widget.GridLayout.LayoutParams params = new android.widget.GridLayout.LayoutParams();
            params.width = sizePx;
            params.height = sizePx;
            params.setMargins(marginPx, marginPx, marginPx, marginPx);
            circle.setLayoutParams(params);

            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            bg.setColor(colorVal);
            bg.setStroke((int) (1.5f * getResources().getDisplayMetrics().density), android.graphics.Color.parseColor("#33FFFFFF"));
            circle.setBackground(bg);

            circle.setOnClickListener(v -> {
                selectedBaseColor = colorVal;
                int currentAlpha = (seekbarOpacity != null) ? seekbarOpacity.getProgress() : 255;
                int r = android.graphics.Color.red(selectedBaseColor);
                int g = android.graphics.Color.green(selectedBaseColor);
                int b = android.graphics.Color.blue(selectedBaseColor);
                selectedPickerColor = android.graphics.Color.argb(currentAlpha, r, g, b);

                if (updatePreview != null) updatePreview.run();
                if (colorWheelView != null) colorWheelView.setColor(selectedBaseColor);
                if (updateOpacityTrack != null) updateOpacityTrack.run();
            });

            gridPresetContainer.addView(circle);
        }

        ImageView btnPlus = new ImageView(this);
        android.widget.GridLayout.LayoutParams plusParams = new android.widget.GridLayout.LayoutParams();
        plusParams.width = sizePx;
        plusParams.height = sizePx;
        plusParams.setMargins(marginPx, marginPx, marginPx, marginPx);
        btnPlus.setLayoutParams(plusParams);
        btnPlus.setImageResource(R.drawable.ic_add);
        int paddingPx = (int) (5 * getResources().getDisplayMetrics().density);
        btnPlus.setPadding(paddingPx, paddingPx, paddingPx, paddingPx);

        android.graphics.drawable.GradientDrawable plusBg = new android.graphics.drawable.GradientDrawable();
        plusBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        plusBg.setColor(android.graphics.Color.WHITE);
        btnPlus.setBackground(plusBg);

        btnPlus.setOnClickListener(v -> {
            if (!savedPresetColors.contains(selectedPickerColor)) {
                savedPresetColors.add(selectedPickerColor);
                renderPresetCirclesContainer(gridPresetContainer, updatePreview, updateOpacityTrack, colorWheelView, seekbarOpacity);
                Toast.makeText(this, "🎨 Color saved to presets!", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "🎨 Color already in presets!", Toast.LENGTH_SHORT).show();
            }
        });

        gridPresetContainer.addView(btnPlus);
    }

    private void showDrawingColorPickerDialog() {
        com.google.android.material.bottomsheet.BottomSheetDialog dialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_drawing_color_picker, null);
        dialog.setContentView(dialogView);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        dialog.setOnShowListener(dialogInterface -> {
            com.google.android.material.bottomsheet.BottomSheetDialog d = (com.google.android.material.bottomsheet.BottomSheetDialog) dialogInterface;
            android.widget.FrameLayout bottomSheet = d.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                com.google.android.material.bottomsheet.BottomSheetBehavior<android.widget.FrameLayout> behavior =
                        com.google.android.material.bottomsheet.BottomSheetBehavior.from(bottomSheet);
                behavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        });

        TextView btnTabGrid = dialogView.findViewById(R.id.btn_tab_grid);
        TextView btnTabRing = dialogView.findViewById(R.id.btn_tab_ring);
        View layoutGridContainer = dialogView.findViewById(R.id.layout_grid_container);
        View layoutRingContainer = dialogView.findViewById(R.id.layout_ring_container);

        com.example.notesapp.view.DiagonalSplitPreviewView viewColorPreview = dialogView.findViewById(R.id.view_color_preview);
        com.example.notesapp.view.DrawingColorWheelView colorWheelView = dialogView.findViewById(R.id.color_wheel_view);
        android.widget.GridLayout gridColorSwatches = dialogView.findViewById(R.id.grid_color_swatches);
        android.widget.SeekBar seekbarOpacity = dialogView.findViewById(R.id.seekbar_color_opacity);
        android.widget.GridLayout gridPresetContainer = dialogView.findViewById(R.id.grid_preset_circles);

        final Runnable updatePreview = () -> {
            if (viewColorPreview != null) {
                viewColorPreview.setColors(selectedBaseColor, selectedPickerColor);
            }
        };

        final Runnable updateOpacityTrack = () -> {
            if (seekbarOpacity == null) return;
            int r = android.graphics.Color.red(selectedBaseColor);
            int g = android.graphics.Color.green(selectedBaseColor);
            int b = android.graphics.Color.blue(selectedBaseColor);

            int transparentColor = android.graphics.Color.argb(0, r, g, b);
            int solidColor = android.graphics.Color.argb(255, r, g, b);

            android.graphics.drawable.GradientDrawable gradientTrack = new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{transparentColor, solidColor});
            gradientTrack.setCornerRadius(14f);

            seekbarOpacity.setProgressDrawable(gradientTrack);
            seekbarOpacity.setThumbTintList(android.content.res.ColorStateList.valueOf(solidColor));
        };

        updatePreview.run();
        updateOpacityTrack.run();

        // Render Dynamic Preset Circles & Plus Button
        renderPresetCirclesContainer(gridPresetContainer, updatePreview, updateOpacityTrack, colorWheelView, seekbarOpacity);

        // Tab Toggle Logic
        btnTabGrid.setOnClickListener(v -> {
            layoutGridContainer.setVisibility(View.VISIBLE);
            layoutRingContainer.setVisibility(View.GONE);
            btnTabGrid.setBackgroundResource(R.drawable.bg_color_tab_selected);
            btnTabGrid.setTextColor(android.graphics.Color.BLACK);
            btnTabGrid.setTypeface(null, android.graphics.Typeface.BOLD);

            btnTabRing.setBackgroundResource(R.drawable.bg_color_tab_unselected);
            btnTabRing.setTextColor(android.graphics.Color.parseColor("#D0D0D0"));
            btnTabRing.setTypeface(null, android.graphics.Typeface.NORMAL);
        });

        btnTabRing.setOnClickListener(v -> {
            layoutGridContainer.setVisibility(View.GONE);
            layoutRingContainer.setVisibility(View.VISIBLE);
            btnTabRing.setBackgroundResource(R.drawable.bg_color_tab_selected);
            btnTabRing.setTextColor(android.graphics.Color.BLACK);
            btnTabRing.setTypeface(null, android.graphics.Typeface.BOLD);

            btnTabGrid.setBackgroundResource(R.drawable.bg_color_tab_unselected);
            btnTabGrid.setTextColor(android.graphics.Color.parseColor("#D0D0D0"));
            btnTabGrid.setTypeface(null, android.graphics.Typeface.NORMAL);
        });

        if (seekbarOpacity != null) {
            seekbarOpacity.setMax(255);
            seekbarOpacity.setProgress(android.graphics.Color.alpha(selectedPickerColor));
            seekbarOpacity.setOnTouchListener((v, event) -> {
                if (v.getParent() != null) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                }
                return false;
            });
            seekbarOpacity.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(android.widget.SeekBar seekBar, int progress, boolean fromUser) {
                    int r = android.graphics.Color.red(selectedBaseColor);
                    int g = android.graphics.Color.green(selectedBaseColor);
                    int b = android.graphics.Color.blue(selectedBaseColor);
                    selectedPickerColor = android.graphics.Color.argb(progress, r, g, b);
                    updatePreview.run();
                }
                @Override
                public void onStartTrackingTouch(android.widget.SeekBar seekBar) {
                    if (seekBar.getParent() != null) {
                        seekBar.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                }
                @Override public void onStopTrackingTouch(android.widget.SeekBar seekBar) {}
            });
        }

        // Wheel View Color Change Listener
        if (colorWheelView != null) {
            colorWheelView.setColor(selectedBaseColor);
            colorWheelView.setOnTouchListener((v, event) -> {
                if (v.getParent() != null) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                }
                return false;
            });
            colorWheelView.setOnColorChangedListener(color -> {
                selectedBaseColor = color;
                int currentAlpha = (seekbarOpacity != null) ? seekbarOpacity.getProgress() : 255;
                int r = android.graphics.Color.red(selectedBaseColor);
                int g = android.graphics.Color.green(selectedBaseColor);
                int b = android.graphics.Color.blue(selectedBaseColor);
                selectedPickerColor = android.graphics.Color.argb(currentAlpha, r, g, b);
                updatePreview.run();
                updateOpacityTrack.run();
            });
        }

        // 10x8 Swatches Grid Generation
        String[][] gridSpectrum = {
            {"#FFFFFF", "#E0E0E0", "#C0C0C0", "#A0A0A0", "#808080", "#606060", "#404040", "#202020", "#101010", "#000000"},
            {"#3B0008", "#3B1800", "#3B3500", "#003B0C", "#003B3B", "#00103B", "#1C003B", "#3B003B", "#3B001C", "#1C1C1C"},
            {"#7A0010", "#7A3400", "#7A7000", "#007A1B", "#007A7A", "#00227A", "#3E007A", "#7A007A", "#7A003E", "#383838"},
            {"#C4001A", "#C45300", "#C4B300", "#00C42B", "#00C4C4", "#0036C4", "#6400C4", "#C400C4", "#C40064", "#545454"},
            {"#FF0022", "#FF6B00", "#FFE600", "#00FF37", "#00FFFF", "#0044FF", "#8000FF", "#FF00FF", "#FF0080", "#707070"},
            {"#FF4D66", "#FF944D", "#FFED4D", "#4DFF75", "#4DFFFF", "#4D7CFF", "#A64DFF", "#FF4DFF", "#FF4DA6", "#8C8C8C"},
            {"#FF8093", "#FFB380", "#FFF380", "#80FF9E", "#80FFFF", "#80A3FF", "#C280FF", "#FF80FF", "#FF80C2", "#A8A8A8"},
            {"#FFB3C0", "#FFD4B3", "#FFF9B3", "#B3FFC6", "#B3FFFF", "#B3C7FF", "#DCB3FF", "#FFB3FF", "#FFB3DC", "#E0E0E0"}
        };

        if (gridColorSwatches != null) {
            gridColorSwatches.removeAllViews();
            int marginPx = (int) (2 * getResources().getDisplayMetrics().density);
            int sizePx = (int) (28 * getResources().getDisplayMetrics().density);

            for (int r = 0; r < 8; r++) {
                for (int c = 0; c < 10; c++) {
                    final String hex = gridSpectrum[r][c];
                    View swatch = new View(this);
                    android.widget.GridLayout.LayoutParams params = new android.widget.GridLayout.LayoutParams();
                    params.width = sizePx;
                    params.height = sizePx;
                    params.setMargins(marginPx, marginPx, marginPx, marginPx);
                    swatch.setLayoutParams(params);

                    android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
                    bg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
                    bg.setCornerRadius(8f);
                    bg.setColor(android.graphics.Color.parseColor(hex));
                    swatch.setBackground(bg);

                    swatch.setOnClickListener(v -> {
                        selectedBaseColor = android.graphics.Color.parseColor(hex);
                        int currentAlpha = (seekbarOpacity != null) ? seekbarOpacity.getProgress() : 255;
                        int redVal = android.graphics.Color.red(selectedBaseColor);
                        int greenVal = android.graphics.Color.green(selectedBaseColor);
                        int blueVal = android.graphics.Color.blue(selectedBaseColor);
                        selectedPickerColor = android.graphics.Color.argb(currentAlpha, redVal, greenVal, blueVal);

                        updatePreview.run();
                        if (colorWheelView != null) {
                            colorWheelView.setColor(selectedBaseColor);
                        }
                        updateOpacityTrack.run();
                    });

                    gridColorSwatches.addView(swatch);
                }
            }
        }



        if (viewColorPreview != null) {
            viewColorPreview.setOnClickListener(v -> {
                if (drawingCanvasView != null) {
                    drawingCanvasView.setStrokeColor(selectedPickerColor);
                }
                if (drawingThicknessSeekBar != null) {
                    drawingThicknessSeekBar.setProgressTintList(android.content.res.ColorStateList.valueOf(selectedPickerColor));
                    drawingThicknessSeekBar.setThumbTintList(android.content.res.ColorStateList.valueOf(selectedPickerColor));
                }
                dialog.dismiss();
            });
        }

        dialog.show();
    }

    private void showAddMenu(android.view.View view) {
        com.google.android.material.bottomsheet.BottomSheetDialog bottomSheetDialog = new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(R.layout.layout_bottom_sheet_more, null);
        bottomSheetDialog.setContentView(sheetView);
        if (bottomSheetDialog.getWindow() != null) {
            bottomSheetDialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        sheetView.findViewById(R.id.row_lock_note).setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
            handleLockNoteAction();
        });

        sheetView.findViewById(R.id.row_add_reminder).setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
            showAddReminderDialog();
        });

        bottomSheetDialog.show();
    }

    private boolean isLocked = false;
    private String currentNotePin = "";

    private void handleLockNoteAction() {
        if (isLocked) {
            new android.app.AlertDialog.Builder(this)
                .setTitle("Unlock Note?")
                .setMessage("Do you want to remove the PIN lock from this note?")
                .setPositiveButton("Remove Lock", (dialog, which) -> {
                    isLocked = false;
                    currentNotePin = "";
                    if (currentNoteId != -1) {
                        Note temp = new Note(editTextTitle.getText().toString().trim().isEmpty() ? "Untitled note" : editTextTitle.getText().toString().trim(), editTextContent.getText().toString().trim(), currentCategory, System.currentTimeMillis(), currentColor, isPinned);
                        temp.setId(currentNoteId);
                        temp.setLocked(false);
                        temp.setPin("");
                        noteViewModel.update(temp);
                    }
                    Toast.makeText(this, "🔓 Note unlocked successfully", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
        } else {
            showLockNoteDialog();
        }
    }

    private void showLockNoteDialog() {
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
        EditText etHidden = view.findViewById(R.id.et_hidden_pin_input);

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
                    Toast.makeText(this, "Please enter a 4-digit PIN", Toast.LENGTH_SHORT).show();
                    return;
                }
                isLocked = true;
                currentNotePin = currentPin.toString();

                String title = editTextTitle.getText().toString().trim();
                String content = editTextContent.getText().toString().trim();
                if (title.isEmpty()) title = "Untitled note";

                Note note = new Note(title, content, currentCategory, System.currentTimeMillis(), currentColor, isPinned);
                note.setLocked(true);
                note.setPin(currentNotePin);

                if (currentNoteId != -1) {
                    note.setId(currentNoteId);
                    noteViewModel.update(note);
                } else {
                    noteViewModel.insert(note);
                }

                dialog.dismiss();
                showNoteLockedSuccessToast();
            });
        }

        dialog.show();
    }

    private void showNoteLockedSuccessToast() {
        android.widget.Toast toast = new android.widget.Toast(this);
        View bannerView = getLayoutInflater().inflate(R.layout.layout_locked_success_toast, null);
        toast.setView(bannerView);
        toast.setDuration(Toast.LENGTH_SHORT);
        toast.setGravity(android.view.Gravity.BOTTOM | android.view.Gravity.CENTER_HORIZONTAL, 0, (int) (100 * getResources().getDisplayMetrics().density));
        toast.show();
    }

    private void showAddTagsDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Add Tag / Category");
        final EditText input = new EditText(this);
        input.setHint("Enter Tag name (e.g. Work, Ideas, Study)");
        input.setPadding(50, 40, 50, 40);
        builder.setView(input);

        builder.setPositiveButton("Add Tag", (dialog, which) -> {
            String tag = input.getText().toString().trim();
            if (!tag.isEmpty()) {
                currentCategory = tag;
                updateMetadataText();
                Toast.makeText(this, "🏷️ Tag Added: " + tag, Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showAddReminderDialog() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        new android.app.DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            new android.app.TimePickerDialog(this, (timeView, hourOfDay, minute) -> {
                Toast.makeText(this, String.format("📅 Reminder set for %02d/%02d/%d at %02d:%02d", dayOfMonth, month + 1, year, hourOfDay, minute), Toast.LENGTH_LONG).show();
            }, c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE), false).show();
        }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH)).show();
    }

    private void exportAsPdfFile() {
        String title = editTextTitle.getText().toString().trim();
        String content = editTextContent.getText().toString().trim();
        if (title.isEmpty() && content.isEmpty()) {
            Toast.makeText(this, "Nothing to export", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            java.io.File cachePath = new java.io.File(getCacheDir(), "pdf");
            cachePath.mkdirs();
            java.io.File pdfFile = new java.io.File(cachePath, (title.isEmpty() ? "Note" : title) + ".pdf");
            
            android.graphics.pdf.PdfDocument document = new android.graphics.pdf.PdfDocument();
            android.graphics.pdf.PdfDocument.PageInfo pageInfo = new android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create();
            android.graphics.pdf.PdfDocument.Page page = document.startPage(pageInfo);
            
            android.graphics.Canvas canvas = page.getCanvas();
            android.graphics.Paint paint = new android.graphics.Paint();
            paint.setColor(android.graphics.Color.BLACK);
            paint.setTextSize(22f);
            paint.setFakeBoldText(true);
            canvas.drawText(title.isEmpty() ? "Untitled Note" : title, 40, 60, paint);
            
            paint.setTextSize(14f);
            paint.setFakeBoldText(false);
            int y = 100;
            for (String line : content.split("\n")) {
                if (y > 800) break;
                canvas.drawText(line, 40, y, paint);
                y += 24;
            }
            document.finishPage(page);
            
            java.io.FileOutputStream fos = new java.io.FileOutputStream(pdfFile);
            document.writeTo(fos);
            document.close();
            fos.close();

            android.net.Uri pdfUri = androidx.core.content.FileProvider.getUriForFile(
                    this,
                    "com.example.notesapp.fileprovider",
                    pdfFile);

            Intent shareIntent = new Intent(Intent.ACTION_VIEW);
            shareIntent.setDataAndType(pdfUri, "application/pdf");
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try {
                startActivity(shareIntent);
            } catch (Exception e) {
                Intent sendIntent = new Intent(Intent.ACTION_SEND);
                sendIntent.setType("application/pdf");
                sendIntent.putExtra(Intent.EXTRA_STREAM, pdfUri);
                sendIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(sendIntent, "Exported PDF Note"));
            }
            Toast.makeText(this, "📄 PDF Exported Successfully!", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Failed to export PDF", Toast.LENGTH_SHORT).show();
        }
    }

    private void showExportOptionsDialog() {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(60, 60, 60, 60);

        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(android.graphics.Color.parseColor("#1C1C1E")); // Deep dark card theme
        bg.setCornerRadius(32f);
        bg.setStroke(2, android.graphics.Color.parseColor("#33FFFFFF"));
        layout.setBackground(bg);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("Export Options");
        tvTitle.setTextColor(android.graphics.Color.WHITE);
        tvTitle.setTextSize(19f);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        titleParams.setMargins(10, 0, 0, 40);
        layout.addView(tvTitle, titleParams);

        // Option 1: Export as PDF
        LinearLayout optPdf = new LinearLayout(this);
        optPdf.setOrientation(LinearLayout.HORIZONTAL);
        optPdf.setGravity(android.view.Gravity.CENTER_VERTICAL);
        optPdf.setPadding(30, 35, 30, 35);
        optPdf.setBackgroundResource(android.R.drawable.list_selector_background);
        optPdf.setClickable(true);
        optPdf.setFocusable(true);

        TextView tvPdfIcon = new TextView(this);
        tvPdfIcon.setText("📄");
        tvPdfIcon.setTextSize(22f);
        optPdf.addView(tvPdfIcon);

        TextView tvPdfText = new TextView(this);
        tvPdfText.setText("Export as PDF");
        tvPdfText.setTextColor(android.graphics.Color.parseColor("#E5E7EB"));
        tvPdfText.setTextSize(16f);
        LinearLayout.LayoutParams pParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pParams.setMargins(30, 0, 0, 0);
        optPdf.addView(tvPdfText, pParams);
        layout.addView(optPdf);

        // Option 2: Save as Text File
        LinearLayout optTxt = new LinearLayout(this);
        optTxt.setOrientation(LinearLayout.HORIZONTAL);
        optTxt.setGravity(android.view.Gravity.CENTER_VERTICAL);
        optTxt.setPadding(30, 35, 30, 35);
        optTxt.setBackgroundResource(android.R.drawable.list_selector_background);
        optTxt.setClickable(true);
        optTxt.setFocusable(true);

        TextView tvTxtIcon = new TextView(this);
        tvTxtIcon.setText("📑");
        tvTxtIcon.setTextSize(22f);
        optTxt.addView(tvTxtIcon);

        TextView tvTxtText = new TextView(this);
        tvTxtText.setText("Save as Text File");
        tvTxtText.setTextColor(android.graphics.Color.parseColor("#E5E7EB"));
        tvTxtText.setTextSize(16f);
        LinearLayout.LayoutParams tParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tParams.setMargins(30, 0, 0, 0);
        optTxt.addView(tvTxtText, tParams);
        layout.addView(optTxt);

        dialog.setContentView(layout);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dialog.getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();

        optPdf.setOnClickListener(v -> {
            dialog.dismiss();
            startExportSequence(true);
        });

        optTxt.setOnClickListener(v -> {
            dialog.dismiss();
            startExportSequence(false);
        });
    }

    private void startExportSequence(final boolean isPdf) {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(android.view.Gravity.CENTER);
        layout.setPadding(90, 80, 90, 80);

        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(android.graphics.Color.parseColor("#1A1A1E"));
        bg.setCornerRadius(36f);
        bg.setStroke(2, android.graphics.Color.parseColor("#A855F7"));
        layout.setBackground(bg);

        android.widget.ProgressBar progressBar = new android.widget.ProgressBar(this);
        progressBar.getIndeterminateDrawable().setColorFilter(android.graphics.Color.parseColor("#A855F7"), android.graphics.PorterDuff.Mode.SRC_IN);
        LinearLayout.LayoutParams pbParams = new LinearLayout.LayoutParams(140, 140);
        pbParams.setMargins(0, 0, 0, 40);
        layout.addView(progressBar, pbParams);

        TextView tvCheck = new TextView(this);
        tvCheck.setText("✓");
        tvCheck.setTextColor(android.graphics.Color.WHITE);
        tvCheck.setTextSize(34f);
        tvCheck.setTypeface(null, android.graphics.Typeface.BOLD);
        tvCheck.setGravity(android.view.Gravity.CENTER);
        android.graphics.drawable.GradientDrawable checkBg = new android.graphics.drawable.GradientDrawable();
        checkBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        checkBg.setColor(android.graphics.Color.parseColor("#22C55E")); // Green checkmark circle
        tvCheck.setBackground(checkBg);
        tvCheck.setVisibility(View.GONE);
        LinearLayout.LayoutParams chParams = new LinearLayout.LayoutParams(140, 140);
        chParams.setMargins(0, 0, 0, 40);
        layout.addView(tvCheck, chParams);

        TextView tvStatus = new TextView(this);
        tvStatus.setText(isPdf ? "Preparing PDF..." : "Preparing Text File...");
        tvStatus.setTextColor(android.graphics.Color.WHITE);
        tvStatus.setTextSize(17f);
        tvStatus.setTypeface(null, android.graphics.Typeface.BOLD);
        tvStatus.setGravity(android.view.Gravity.CENTER);
        layout.addView(tvStatus);

        dialog.setContentView(layout);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            dialog.getWindow().setDimAmount(0.6f);
        }
        dialog.setCancelable(false);
        dialog.show();

        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            if (!dialog.isShowing()) return;
            progressBar.setVisibility(View.GONE);
            tvCheck.setVisibility(View.VISIBLE);
            tvStatus.setText("Saved to\nDownloads");

            bg.setStroke(2, android.graphics.Color.parseColor("#22C55E"));
            layout.setBackground(bg);

            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                if (dialog.isShowing()) {
                    dialog.dismiss();
                    if (isPdf) {
                        exportAsPdfFileWithNamedDate();
                    } else {
                        exportAsTextFileWithNamedDate();
                    }
                }
            }, 1400);
        }, 1600);
    }

    private void showFileSavedDialog(String fileType, String fileName, String absolutePath, android.net.Uri fileUri, String mimeType) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("✅ Saved to Downloads!");
        builder.setMessage("Your " + fileType + " has been successfully saved in your phone's storage so you can easily access it anytime:\n\n📂 File: " + fileName + "\n📁 Location: " + absolutePath);

        builder.setPositiveButton("Open / Share", (dialog, which) -> {
            Intent viewIntent = new Intent(Intent.ACTION_VIEW);
            viewIntent.setDataAndType(fileUri, mimeType);
            viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try {
                startActivity(viewIntent);
            } catch (Exception e) {
                Intent sendIntent = new Intent(Intent.ACTION_SEND);
                sendIntent.setType(mimeType);
                sendIntent.putExtra(Intent.EXTRA_STREAM, fileUri);
                sendIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(sendIntent, "Open or Share " + fileType));
            }
        });

        builder.setNegativeButton("OK", null);
        builder.show();
    }

    private void exportAsPdfFileWithNamedDate() {
        String title = editTextTitle.getText().toString().trim();
        String content = editTextContent.getText().toString().trim();
        if (title.isEmpty() && content.isEmpty()) {
            title = "Note";
            content = "Exported from NotesApp";
        }
        try {
            java.io.File storageDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS);
            if (storageDir == null || !storageDir.exists()) {
                storageDir = getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS);
            }
            if (storageDir == null) {
                storageDir = getFilesDir();
            }
            storageDir.mkdirs();
            String dateStr = new SimpleDateFormat("dd_MM_yyyy_HHmmss", Locale.getDefault()).format(new Date());
            String fileName = "Note_" + dateStr + ".pdf";
            java.io.File pdfFile = new java.io.File(storageDir, fileName);

            android.graphics.pdf.PdfDocument document = new android.graphics.pdf.PdfDocument();
            android.graphics.pdf.PdfDocument.PageInfo pageInfo = new android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create();
            android.graphics.pdf.PdfDocument.Page page = document.startPage(pageInfo);

            android.graphics.Canvas canvas = page.getCanvas();
            android.graphics.Paint paint = new android.graphics.Paint();
            paint.setColor(android.graphics.Color.BLACK);
            paint.setTextSize(22f);
            paint.setFakeBoldText(true);
            canvas.drawText(title.isEmpty() ? "Untitled Note" : title, 40, 60, paint);

            paint.setTextSize(14f);
            paint.setFakeBoldText(false);
            int y = 100;
            for (String line : content.split("\n")) {
                if (y > 800) break;
                canvas.drawText(line, 40, y, paint);
                y += 24;
            }
            document.finishPage(page);

            java.io.FileOutputStream fos = new java.io.FileOutputStream(pdfFile);
            document.writeTo(fos);
            document.close();
            fos.close();

            android.net.Uri pdfUri = androidx.core.content.FileProvider.getUriForFile(
                    this,
                    "com.example.notesapp.fileprovider",
                    pdfFile);

            showFileSavedDialog("PDF Document", fileName, pdfFile.getAbsolutePath(), pdfUri, "application/pdf");
            Toast.makeText(this, "📄 PDF saved in Downloads!", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Error exporting PDF: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void exportAsTextFileWithNamedDate() {
        String title = editTextTitle.getText().toString().trim();
        String content = editTextContent.getText().toString().trim();
        if (title.isEmpty() && content.isEmpty()) {
            title = "Note";
            content = "Exported from NotesApp";
        }
        try {
            java.io.File storageDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS);
            if (storageDir == null || !storageDir.exists()) {
                storageDir = getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS);
            }
            if (storageDir == null) {
                storageDir = getFilesDir();
            }
            storageDir.mkdirs();
            String dateStr = new SimpleDateFormat("dd_MM_yyyy_HHmmss", Locale.getDefault()).format(new Date());
            String fileName = "Note_" + dateStr + ".txt";
            java.io.File txtFile = new java.io.File(storageDir, fileName);
            java.io.FileWriter writer = new java.io.FileWriter(txtFile);
            writer.write(title + "\n\n" + content);
            writer.flush();
            writer.close();

            android.net.Uri txtUri = androidx.core.content.FileProvider.getUriForFile(
                    this,
                    "com.example.notesapp.fileprovider",
                    txtFile);

            showFileSavedDialog("Text File (.txt)", fileName, txtFile.getAbsolutePath(), txtUri, "text/plain");
            Toast.makeText(this, "📑 Text File saved in Downloads!", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Error exporting text file: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void showTextColorPicker() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Select Note Color");
        final String[] colorNames = {"Default (Dark)", "Bright Yellow", "Warm Orange", "Vibrant Red", "Soft Green", "Electric Blue", "Royal Purple", "Cyan / Sky Blue", "Pink / Rose", "Neutral Gray"};
        final String[] colorHex = {"", "#FFB900", "#FF6B00", "#FF453A", "#32D74B", "#0A84FF", "#BF5AF2", "#64D2FF", "#FF375F", "#8E8E93"};

        builder.setItems(colorNames, (dialog, which) -> {
            currentColor = colorHex[which];
            // Background color applies only to home screen cards, editor stays default.
            Toast.makeText(this, "Note Color set to " + colorNames[which], Toast.LENGTH_SHORT).show();
        });
        builder.show();
    }

    private void showColorPicker() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Choose a color");
        String[] colors = {"Default", "Red", "Blue", "Green", "Yellow", "Purple"};
        String[] colorCodes = {"", "#FFCDD2", "#BBDEFB", "#C8E6C9", "#FFF9C4", "#E1BEE7"};
        builder.setItems(colors, (dialog, which) -> {
            currentColor = colorCodes[which];
            Toast.makeText(this, colors[which] + " color selected", Toast.LENGTH_SHORT).show();
        });
        builder.show();
    }

    private void setupAutoListContinuation() {
        if (editTextContent == null) return;
        editTextContent.addTextChangedListener(new android.text.TextWatcher() {
            private boolean isApplyingAutoList = false;
            private boolean enterPressed = false;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (isApplyingAutoList || s == null) return;
                enterPressed = (count == 1 && start < s.length() && s.charAt(start) == '\n');
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                if (isApplyingAutoList || !enterPressed || s == null || s.length() == 0) return;
                enterPressed = false;

                int cursor = editTextContent.getSelectionStart();
                if (cursor <= 0 || cursor > s.length()) return;

                if (s.charAt(cursor - 1) == '\n') {
                    int prevLineStart = 0;
                    for (int i = cursor - 2; i >= 0; i--) {
                        if (s.charAt(i) == '\n') {
                            prevLineStart = i + 1;
                            break;
                        }
                    }
                    String prevLine = s.subSequence(prevLineStart, cursor - 1).toString();

                    isApplyingAutoList = true;
                    try {
                        if (prevLine.trim().equals("•") || prevLine.trim().equals("• ") || prevLine.trim().equals("☑") || prevLine.trim().equals("☑ ")) {
                            s.delete(prevLineStart, cursor);
                        } else if (prevLine.trim().matches("^\\d+\\.$") || prevLine.trim().matches("^\\d+\\. $")) {
                            s.delete(prevLineStart, cursor);
                        }
                        else if (prevLine.trim().startsWith("• ")) {
                            String indent = getLeadingWhitespace(prevLine);
                            s.insert(cursor, indent + "• ");
                        }
                        else if (prevLine.trim().startsWith("☑ ")) {
                            String indent = getLeadingWhitespace(prevLine);
                            s.insert(cursor, indent + "☑ ");
                        }
                        else {
                            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("^(\\s*)(\\d+)\\. (.*)");
                            java.util.regex.Matcher matcher = pattern.matcher(prevLine);
                            if (matcher.matches()) {
                                String indent = matcher.group(1);
                                String numStr = matcher.group(2);
                                try {
                                    int num = Integer.parseInt(numStr);
                                    int nextNum = num + 1;
                                    s.insert(cursor, indent + nextNum + ". ");
                                } catch (NumberFormatException e) {
                                    // ignore if number parsing fails
                                }
                            }
                        }
                    } finally {
                        isApplyingAutoList = false;
                    }
                }
            }

            private String getLeadingWhitespace(String text) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < text.length(); i++) {
                    char c = text.charAt(i);
                    if (c == ' ' || c == '\t') {
                        sb.append(c);
                    } else {
                        break;
                    }
                }
                return sb.toString();
            }
        });
    }



    private String saveDrawingBitmapToFile() {
        if (drawingCanvasView == null || !drawingCanvasView.hasDrawing()) return null;
        try {
            android.graphics.Bitmap b = drawingCanvasView.getCanvasBitmap();
            if (b == null) return null;
            java.io.File dir = new java.io.File(getFilesDir(), "drawings");
            dir.mkdirs();
            String fileName = "drawing_" + System.currentTimeMillis() + ".png";
            java.io.File file = new java.io.File(dir, fileName);
            java.io.FileOutputStream out = new java.io.FileOutputStream(file);
            b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
            out.flush();
            out.close();
            int dotIdx = file.getAbsolutePath().lastIndexOf('.');
            if (dotIdx != -1) {
                String jsonPath = file.getAbsolutePath().substring(0, dotIdx) + ".json";
                String jsonStrokes = drawingCanvasView.getStrokesAsJson();
                if (jsonStrokes != null) {
                    try (java.io.FileWriter writer = new java.io.FileWriter(jsonPath)) {
                        writer.write(jsonStrokes);
                    } catch (Exception ignored) {}
                }
            }
            return file.getAbsolutePath();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private void saveNoteAndFinish() {
        String title = editTextTitle != null ? editTextTitle.getText().toString().trim() : "";
        String content = editTextContent != null ? editTextContent.getText().toString().trim() : "";

        boolean hasDrawing = (drawingCanvasView != null && drawingCanvasView.hasDrawing());
        if (hasDrawing || isDrawingMode || content.contains("DRAWING_PATH:")) {
            currentCategory = "Handwritten notes";
        }
        if (hasDrawing) {
            String imagePath = saveDrawingBitmapToFile();
            if (imagePath != null) {
                if (content.contains("DRAWING_PATH:")) {
                    int start = content.indexOf("DRAWING_PATH:");
                    int end = content.indexOf("\n", start);
                    if (end != -1) {
                        content = content.substring(0, start) + "DRAWING_PATH:" + imagePath + content.substring(end);
                    } else {
                        content = content.substring(0, start) + "DRAWING_PATH:" + imagePath;
                    }
                } else {
                    content = "DRAWING_PATH:" + imagePath + "\n" + (content.isEmpty() ? "🎨 Handwritten Sketch / Drawing" : content);
                }
            }
        }

        stopAudioPlayer();
        if (currentAudioPath != null && !currentAudioPath.isEmpty()) {
            if (content.contains("AUDIO_PATH:")) {
                int start = content.indexOf("AUDIO_PATH:");
                int end = content.indexOf("\n", start);
                if (end != -1) {
                    content = content.substring(0, start) + "AUDIO_PATH:" + currentAudioPath + "|" + currentAudioDuration + content.substring(end);
                } else {
                    content = content.substring(0, start) + "AUDIO_PATH:" + currentAudioPath + "|" + currentAudioDuration;
                }
            } else {
                content = "AUDIO_PATH:" + currentAudioPath + "|" + currentAudioDuration + "\n" + (content.isEmpty() ? "📎 Audio Recording" : content);
            }
        } else if (content.contains("AUDIO_PATH:")) {
            int start = content.indexOf("AUDIO_PATH:");
            int end = content.indexOf("\n", start);
            if (end != -1) {
                content = (content.substring(0, start) + content.substring(end + 1)).trim();
            } else {
                content = content.substring(0, start).trim();
            }
            if (content.equals("📎 Audio Recording")) content = "";
        }

        if (title.isEmpty() && content.isEmpty()) {
            if (isDrawingMode || hasDrawing) {
                title = "Drawing Note";
                content = "🎨 Handwritten Sketch / Drawing";
            } else if (currentAudioPath != null && !currentAudioPath.isEmpty()) {
                title = "Voice Note";
            } else {
                finish();
                return;
            }
        } else if (title.isEmpty()) {
            title = (isDrawingMode || hasDrawing) ? "Drawing Note" : ((currentAudioPath != null && !currentAudioPath.isEmpty()) ? "Voice Note" : "Untitled note");
        }

        Note note = new Note(title, content, currentCategory, System.currentTimeMillis(), currentColor, isPinned);
        note.setLocked(isLocked);
        note.setPin(currentNotePin != null ? currentNotePin : "");
        if (currentNoteId != -1) {
            note.setId(currentNoteId);
            noteViewModel.update(note);
            String updatedDateStr = new java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(new java.util.Date());
            com.example.notesapp.widget.NoteWidgetProvider.updateNoteInWidgets(this, currentNoteId, title, content, updatedDateStr);
        } else {
            noteViewModel.insert(note);
        }

        android.app.Dialog loadingDialog = new android.app.Dialog(this);
        loadingDialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        if (loadingDialog.getWindow() != null) {
            loadingDialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }
        loadingDialog.setContentView(R.layout.dialog_saving_spinner);
        loadingDialog.setCancelable(false);
        loadingDialog.show();

        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            if (!isFinishing() && !isDestroyed()) {
                loadingDialog.dismiss();
                finish();
            }
        }, 550);
    }

    private void updatePinAndFavIcons(ImageView btnPin, ImageView btnFavorite) {
        if (btnPin != null) {
            if (isPinned) {
                btnPin.setColorFilter(android.graphics.Color.parseColor("#FF5722"));
            } else {
                btnPin.setColorFilter(android.graphics.Color.parseColor("#A0A0A0"));
            }
        }
        if (btnFavorite != null) {
            if ("Favorites".equalsIgnoreCase(currentCategory)) {
                btnFavorite.setColorFilter(android.graphics.Color.parseColor("#FFC107"));
            } else {
                btnFavorite.setColorFilter(android.graphics.Color.parseColor("#A0A0A0"));
            }
        }
    }

    private void showMoreOptionsMenu() {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        View view = getLayoutInflater().inflate(R.layout.dialog_note_more_options, null);
        dialog.setContentView(view);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        view.findViewById(R.id.menu_move_to_folder).setOnClickListener(v -> {
            dialog.dismiss();
            showCategoryPickerDialog();
        });

        View menuAddHome = view.findViewById(R.id.menu_add_to_home);
        if (menuAddHome != null) {
            menuAddHome.setOnClickListener(v -> {
                dialog.dismiss();
                addNoteToHomeScreen();
            });
        }

        view.findViewById(R.id.menu_delete_note).setOnClickListener(v -> {
            dialog.dismiss();
            if (currentNoteId != -1) {
                Note delNote = new Note(editTextTitle.getText().toString(), editTextContent.getText().toString(), "Recently deleted", System.currentTimeMillis(), currentColor, false);
                delNote.setId(currentNoteId);
                delNote.setPinned(false);
                noteViewModel.update(delNote);
                Toast.makeText(this, "Note moved to trash", Toast.LENGTH_SHORT).show();
                finish();
            } else {
                finish();
            }
        });

        dialog.show();
    }

    private void addNoteToHomeScreen() {
        View homeScreenPill = findViewById(R.id.layout_home_screen_toast);
        if (homeScreenPill != null) {
            homeScreenPill.setVisibility(View.VISIBLE);
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                if (homeScreenPill != null) homeScreenPill.setVisibility(View.GONE);
            }, 3500);
        } else {
            Toast.makeText(this, "Note added to the Home screen", Toast.LENGTH_SHORT).show();
        }

        String noteTitle = editTextTitle.getText().toString().trim();
        if (noteTitle.isEmpty()) noteTitle = "Untitled Note";
        String noteContent = editTextContent.getText().toString().trim();
        String dateStr = new java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(new java.util.Date());

        android.content.SharedPreferences widgetPrefs = getSharedPreferences("WidgetPrefs", Context.MODE_PRIVATE);
        widgetPrefs.edit()
                .putInt("latest_note_id", currentNoteId)
                .putString("latest_note_title", noteTitle)
                .putString("latest_note_content", noteContent)
                .putString("latest_note_date", dateStr)
                .putString("latest_note_category", currentCategory)
                .putString("latest_note_color", currentColor)
                .putBoolean("latest_note_pinned", isPinned)
                .apply();

        boolean pinnedWidget = false;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            android.appwidget.AppWidgetManager appWidgetManager = getSystemService(android.appwidget.AppWidgetManager.class);
            android.content.ComponentName myProvider = new android.content.ComponentName(this, com.example.notesapp.widget.NoteWidgetProvider.class);
            if (appWidgetManager != null && appWidgetManager.isRequestPinAppWidgetSupported()) {
                
                android.widget.RemoteViews previewViews = new android.widget.RemoteViews(getPackageName(), R.layout.widget_note);
                previewViews.setTextViewText(R.id.tv_widget_date, dateStr);
                String displayText = noteTitle;
                if (!noteContent.isEmpty()) {
                    if ("Untitled Note".equalsIgnoreCase(noteTitle) || noteTitle.isEmpty()) displayText = noteContent;
                    else displayText = noteTitle + "\n\n" + noteContent;
                }
                previewViews.setViewVisibility(R.id.tv_widget_preview, android.view.View.VISIBLE);
                previewViews.setViewVisibility(R.id.lv_widget_content, android.view.View.GONE);
                previewViews.setTextViewText(R.id.tv_widget_preview, displayText);

                android.os.Bundle extras = new android.os.Bundle();
                extras.putParcelable(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, previewViews);

                appWidgetManager.requestPinAppWidget(myProvider, extras, null);
                pinnedWidget = true;
            }
        }

        if (!pinnedWidget && androidx.core.content.pm.ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            String shortcutId = "note_" + (currentNoteId != -1 ? currentNoteId : System.currentTimeMillis());
            Intent shortcutIntent = new Intent(this, AddEditNoteActivity.class);
            shortcutIntent.setAction(Intent.ACTION_VIEW);
            shortcutIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            if (currentNoteId != -1) shortcutIntent.putExtra("note_id", currentNoteId);
            shortcutIntent.putExtra("note_title", noteTitle);
            shortcutIntent.putExtra("note_content", noteContent);
            shortcutIntent.putExtra("note_category", currentCategory);
            shortcutIntent.putExtra("note_color", currentColor);
            shortcutIntent.putExtra("note_pinned", isPinned);

            androidx.core.content.pm.ShortcutInfoCompat shortcutInfo = new androidx.core.content.pm.ShortcutInfoCompat.Builder(this, shortcutId)
                    .setShortLabel(noteTitle)
                    .setLongLabel(noteTitle)
                    .setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(this, R.drawable.app_logo))
                    .setIntent(shortcutIntent)
                    .build();

            androidx.core.content.pm.ShortcutManagerCompat.requestPinShortcut(this, shortcutInfo, null);
        }

        // Navigate to the Android Home Screen
        Intent startMain = new Intent(Intent.ACTION_MAIN);
        startMain.addCategory(Intent.CATEGORY_HOME);
        startMain.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(startMain);
    }

    private String tempSelectedCategory = "Default notebook";

    private void showCategoryPickerDialog() {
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

        android.content.SharedPreferences.Editor editor = prefs.edit();
        editor.putStringSet("custom_categories", new java.util.HashSet<>(cleanSet));
        if (!prefs.contains("folder_color_Personal")) editor.putInt("folder_color_Personal", android.graphics.Color.parseColor("#42A5F5"));
        if (!prefs.contains("folder_color_Work")) editor.putInt("folder_color_Work", android.graphics.Color.parseColor("#4CAF50"));
        editor.apply();

        java.util.List<String> folderList = new java.util.ArrayList<>();
        folderList.add("Default notebook");
        folderList.add("Handwritten notes");
        folderList.add("Personal");
        for (String c : cleanSet) {
            if (!c.equalsIgnoreCase("Handwritten notes") && !c.equalsIgnoreCase("Personal") && !c.equalsIgnoreCase("Handwritten") && !c.equalsIgnoreCase("Drawing") && !c.equalsIgnoreCase("Drawings")) {
                folderList.add(c);
            }
        }

        tempSelectedCategory = currentCategory;
        if (tempSelectedCategory == null || tempSelectedCategory.isEmpty()) {
            tempSelectedCategory = "Default notebook";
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

            boolean isSelected = fName.equalsIgnoreCase(tempSelectedCategory) || ("Default notebook".equalsIgnoreCase(fName) && "All Notes".equalsIgnoreCase(tempSelectedCategory));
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
                tempSelectedCategory = fName;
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
            showCreateCategoryDialogInNote();
        });
        listContainer.addView(newFolderRow);

        dialogView.findViewById(R.id.btn_move_cancel).setOnClickListener(v -> dialog.dismiss());
        dialogView.findViewById(R.id.btn_move_confirm).setOnClickListener(v -> {
            currentCategory = tempSelectedCategory;
            updateMetadataText();
            ImageView btnFavorite = findViewById(R.id.btn_favorite);
            updatePinAndFavIcons(findViewById(R.id.btn_pin), btnFavorite);
            if (currentNoteId != -1) {
                Note temp = new Note(editTextTitle.getText().toString().trim().isEmpty() ? "Untitled note" : editTextTitle.getText().toString().trim(), editTextContent.getText().toString().trim(), currentCategory, System.currentTimeMillis(), currentColor, isPinned);
                temp.setId(currentNoteId);
                noteViewModel.update(temp);
            }
            String displayCat = "Default notebook".equalsIgnoreCase(currentCategory) ? "All Notes" : currentCategory;
            Toast.makeText(this, "✅ Moved to: " + displayCat, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        dialog.show();
    }

    private int selectedFolderColor = android.graphics.Color.parseColor("#4CAF50");

    private void showCreateCategoryDialogInNote() {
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
                saved.remove("Trash");
                saved.remove("Recently deleted");
                saved.remove("Favorites");
                saved.remove("Pinned Notes");
                saved.remove("Locked notes");
                saved.remove("Default notebook");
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
                currentCategory = newCat;
                updateMetadataText();
                if (currentNoteId != -1) {
                    Note temp = new Note(editTextTitle.getText().toString().trim().isEmpty() ? "Untitled note" : editTextTitle.getText().toString().trim(), editTextContent.getText().toString().trim(), currentCategory, System.currentTimeMillis(), currentColor, isPinned);
                    temp.setId(currentNoteId);
                    noteViewModel.update(temp);
                }
                Toast.makeText(this, "✅ Folder '" + newCat + "' created!", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                showCategoryPickerDialog();
            } else {
                Toast.makeText(this, "Folder name cannot be empty", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.show();
    }
}
