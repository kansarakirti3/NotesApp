package com.example.notesapp.utils;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Environment;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.drawable.ColorDrawable;

import androidx.core.content.FileProvider;

import com.example.notesapp.R;
import com.example.notesapp.data.Note;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class PdfExportHelper {

    public static void exportNotesToPdf(Activity activity, List<Note> notes, View anchorView) {
        if (notes == null || notes.isEmpty()) {
            Toast.makeText(anchorView.getContext(), "No notes available to export!", Toast.LENGTH_SHORT).show();
            return;
        }

        long startTime = System.currentTimeMillis();
        Toast.makeText(anchorView.getContext(), "Generating PDF...", Toast.LENGTH_SHORT).show();

        // Run on separate thread or directly for reasonable note counts
        new Thread(() -> {
            PdfDocument pdfDocument = new PdfDocument();
            int pageWidth = 595; // Standard A4 Width in points (approx 8.27 x 11.69 inches)
            int pageHeight = 842; // Standard A4 Height
            int margin = 40;
            int maxContentWidth = pageWidth - (2 * margin);

            Paint titlePaint = new Paint();
            titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            titlePaint.setTextSize(22);
            titlePaint.setColor(Color.parseColor("#1C1C1E"));
            titlePaint.setAntiAlias(true);

            Paint subTitlePaint = new Paint();
            subTitlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
            subTitlePaint.setTextSize(12);
            subTitlePaint.setColor(Color.parseColor("#666666"));
            subTitlePaint.setAntiAlias(true);

            Paint noteTitlePaint = new Paint();
            noteTitlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            noteTitlePaint.setTextSize(15);
            noteTitlePaint.setColor(Color.parseColor("#2C3E50"));
            noteTitlePaint.setAntiAlias(true);

            Paint noteMetaPaint = new Paint();
            noteMetaPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.ITALIC));
            noteMetaPaint.setTextSize(11);
            noteMetaPaint.setColor(Color.parseColor("#7F8C8D"));
            noteMetaPaint.setAntiAlias(true);

            Paint contentPaint = new Paint();
            contentPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
            contentPaint.setTextSize(12);
            contentPaint.setColor(Color.parseColor("#34495E"));
            contentPaint.setAntiAlias(true);

            Paint linePaint = new Paint();
            linePaint.setColor(Color.parseColor("#E0E0E0"));
            linePaint.setStrokeWidth(1.5f);

            int pageNumber = 1;
            PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create();
            PdfDocument.Page page = pdfDocument.startPage(pageInfo);
            Canvas canvas = page.getCanvas();

            int y = 60;
            // Draw Main Document Header
            canvas.drawText("My Notes Export", margin, y, titlePaint);
            y += 25;
            SimpleDateFormat headerSdf = new SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault());
            canvas.drawText("Generated on: " + headerSdf.format(new Date()) + " | Total Notes: " + notes.size(), margin, y, subTitlePaint);
            y += 15;
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint);
            y += 30;

            SimpleDateFormat noteSdf = new SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.getDefault());

            for (int i = 0; i < notes.size(); i++) {
                Note note = notes.get(i);
                
                // Check if we need a new page for note header
                if (y > pageHeight - 120) {
                    pdfDocument.finishPage(page);
                    pageNumber++;
                    pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create();
                    page = pdfDocument.startPage(pageInfo);
                    canvas = page.getCanvas();
                    y = 60;
                }

                String nTitle = (i + 1) + ". " + (note.getTitle() != null && !note.getTitle().isEmpty() ? note.getTitle() : "Untitled Note");
                canvas.drawText(nTitle, margin, y, noteTitlePaint);
                y += 20;

                String meta = "Category: " + note.getCategory() + " | Date: " + noteSdf.format(new Date(note.getTimestamp()));
                if (note.isPinned()) {
                    meta += " | ★ Pinned";
                }
                canvas.drawText(meta, margin, y, noteMetaPaint);
                y += 22;

                // Word wrap text content
                String content = note.getContent() != null ? note.getContent() : "";
                List<String> wrappedLines = wrapText(content, contentPaint, maxContentWidth);

                for (String line : wrappedLines) {
                    if (y > pageHeight - 70) {
                        pdfDocument.finishPage(page);
                        pageNumber++;
                        pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create();
                        page = pdfDocument.startPage(pageInfo);
                        canvas = page.getCanvas();
                        y = 60;
                    }
                    canvas.drawText(line, margin + 5, y, contentPaint);
                    y += 18;
                }

                y += 15;
                if (i < notes.size() - 1) {
                    if (y > pageHeight - 50) {
                        pdfDocument.finishPage(page);
                        pageNumber++;
                        pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create();
                        page = pdfDocument.startPage(pageInfo);
                        canvas = page.getCanvas();
                        y = 60;
                    } else {
                        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint);
                        y += 25;
                    }
                }
            }

            pdfDocument.finishPage(page);

            // Save File
            File docsDir = activity.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
            if (docsDir == null) {
                docsDir = activity.getFilesDir();
            }
            if (!docsDir.exists()) {
                docsDir.mkdirs();
            }
            String fileName = "My_Notes_Export.pdf";
            if (notes.size() == 1 && notes.get(0).getTitle() != null && !notes.get(0).getTitle().trim().isEmpty()) {
                String safeTitle = notes.get(0).getTitle().trim().replaceAll("[^a-zA-Z0-9 _.-]", "");
                if (!safeTitle.isEmpty()) {
                    fileName = safeTitle + ".pdf";
                }
            } else if (notes.size() > 1) {
                fileName = "Notes_Collection_" + notes.size() + "_items.pdf";
            }

            File pdfFile = new File(docsDir, fileName);
            
            File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File publicPdfFile = null;
            if (downloadsDir != null && downloadsDir.exists()) {
                publicPdfFile = new File(downloadsDir, fileName);
            }

            boolean success = false;
            try {
                FileOutputStream fos = new FileOutputStream(pdfFile);
                pdfDocument.writeTo(fos);
                fos.close();
                success = true;

                if (publicPdfFile != null) {
                    FileOutputStream publicFos = new FileOutputStream(publicPdfFile);
                    pdfDocument.writeTo(publicFos);
                    publicFos.close();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
            pdfDocument.close();

            // Ensure Generating PDF toast finishes before showing the ready dialog
            long elapsed = System.currentTimeMillis() - startTime;
            if (elapsed < 2000) {
                try {
                    Thread.sleep(2000 - elapsed);
                } catch (InterruptedException ignored) {}
            }

            final boolean isSuccess = success;
            final File finalFile = pdfFile;
            final File finalPublicFile = publicPdfFile;

            activity.runOnUiThread(() -> {
                if (isSuccess) {
                    BottomSheetDialog sheetDialog = new BottomSheetDialog(activity);
                    View view = activity.getLayoutInflater().inflate(R.layout.dialog_pdf_ready, null);
                    sheetDialog.setContentView(view);
                    if (sheetDialog.getWindow() != null) {
                        sheetDialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                    }

                    TextView tvFilename = view.findViewById(R.id.tv_pdf_ready_filename);
                    TextView tvFilesize = view.findViewById(R.id.tv_pdf_ready_filesize);

                    tvFilename.setText(finalFile.getName());
                    long sizeBytes = finalFile.length();
                    String sizeStr = (sizeBytes > 1024 * 1024) 
                            ? String.format(Locale.getDefault(), "%.1f MB", (float) sizeBytes / (1024 * 1024))
                            : String.format(Locale.getDefault(), "%d KB", Math.max(1, sizeBytes / 1024));
                    tvFilesize.setText(sizeStr);

                    view.findViewById(R.id.card_open_pdf).setOnClickListener(v -> openPdf(activity, finalFile, anchorView));
                    view.findViewById(R.id.icon_ready_share).setOnClickListener(v -> sharePdf(activity, finalFile, anchorView));

                    view.findViewById(R.id.btn_ready_cancel).setOnClickListener(v -> sheetDialog.dismiss());

                    view.findViewById(R.id.btn_ready_share).setOnClickListener(v -> sharePdf(activity, finalFile, anchorView));

                    view.findViewById(R.id.btn_ready_save).setOnClickListener(v -> {
                        sheetDialog.dismiss();
                        String savedLoc = (finalPublicFile != null) ? "Downloads & Documents" : "App Documents";
                        Toast.makeText(activity, "Saved successfully to your " + savedLoc + " folder!", Toast.LENGTH_LONG).show();
                        openPdf(activity, finalFile, anchorView);
                    });

                    sheetDialog.show();
                } else {
                    Toast.makeText(anchorView.getContext(), "Failed to save PDF file. Please check storage permissions.", Toast.LENGTH_LONG).show();
                }
            });

        }).start();
    }

    private static List<String> wrapText(String text, Paint paint, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            lines.add("(No written content)");
            return lines;
        }
        String[] paragraphs = text.split("\n");
        for (String paragraph : paragraphs) {
            if (paragraph.isEmpty()) {
                lines.add("");
                continue;
            }
            while (!paragraph.isEmpty()) {
                int count = paint.breakText(paragraph, true, maxWidth, null);
                if (count < paragraph.length()) {
                    int lastSpace = paragraph.lastIndexOf(' ', count);
                    if (lastSpace > 0) {
                        count = lastSpace + 1;
                    }
                }
                lines.add(paragraph.substring(0, count));
                paragraph = paragraph.substring(count).trim();
            }
        }
        return lines;
    }

    private static void openPdf(Context context, File file, View anchorView) {
        try {
            Uri pdfUri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", file);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(pdfUri, "application/pdf");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.startActivity(Intent.createChooser(intent, "Open PDF with..."));
        } catch (Exception e) {
            Toast.makeText(context, "No PDF viewer app found on device", Toast.LENGTH_SHORT).show();
        }
    }

    private static void sharePdf(Context context, File file, View anchorView) {
        try {
            Uri pdfUri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", file);
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("application/pdf");
            shareIntent.putExtra(Intent.EXTRA_STREAM, pdfUri);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.startActivity(Intent.createChooser(shareIntent, "Share Exported Notes PDF..."));
        } catch (Exception e) {
            Toast.makeText(context, "Error sharing PDF file", Toast.LENGTH_SHORT).show();
        }
    }
}
