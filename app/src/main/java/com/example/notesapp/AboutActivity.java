package com.example.notesapp;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class AboutActivity extends AppCompatActivity {

    private static final int STORAGE_PERMISSION_REQUEST_CODE = 301;
    private TextView tvPermissionBadge;
    private TextView tvPermissionSubtitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);

        MaterialToolbar toolbar = findViewById(R.id.toolbar_about);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        tvPermissionBadge = findViewById(R.id.tv_permission_badge);
        tvPermissionSubtitle = findViewById(R.id.tv_permission_subtitle);

        // 1. App Version Row
        View rowAppVersion = findViewById(R.id.row_app_version);
        if (rowAppVersion != null) {
            rowAppVersion.setOnClickListener(v -> showAppVersionDialog());
        }

        // 2. Notes Data Source / Storage Row
        View rowDataSource = findViewById(R.id.row_data_source);
        if (rowDataSource != null) {
            rowDataSource.setOnClickListener(v -> showDataSourceDialog());
        }

        // 3. Privacy Policy Row
        View rowPrivacyPolicy = findViewById(R.id.row_privacy_policy);
        if (rowPrivacyPolicy != null) {
            rowPrivacyPolicy.setOnClickListener(v -> showPrivacyPolicyDialog());
        }

        // 4. Permissions Row
        View rowPermissions = findViewById(R.id.row_permissions);
        if (rowPermissions != null) {
            rowPermissions.setOnClickListener(v -> handlePermissionsClick());
        }

        // 5. About Notes App Row
        View rowAboutApp = findViewById(R.id.row_about_app);
        if (rowAboutApp != null) {
            rowAboutApp.setOnClickListener(v -> showAboutNotesAppDialog());
        }

        updatePermissionsUI();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePermissionsUI();
    }

    private boolean isStoragePermissionGranted() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED;
        } else {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }
    }

    private String getTargetStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return Manifest.permission.READ_MEDIA_IMAGES;
        } else {
            return Manifest.permission.READ_EXTERNAL_STORAGE;
        }
    }

    private void updatePermissionsUI() {
        boolean isGranted = isStoragePermissionGranted();

        if (tvPermissionBadge != null) {
            tvPermissionBadge.setText(isGranted ? "Allowed ✓" : "Denied");
            tvPermissionBadge.setTextColor(isGranted ? 0xFF4ADE80 : 0xFFF43F5E);
        }

        if (tvPermissionSubtitle != null) {
            tvPermissionSubtitle.setText(isGranted ? "Storage & media access allowed" : "Tap to manage in Android App Info");
        }
    }

    private void handlePermissionsClick() {
        boolean isGranted = isStoragePermissionGranted();

        if (isGranted) {
            new MaterialAlertDialogBuilder(this, R.style.DarkAlertDialogTheme)
                    .setTitle("🛡️ Storage & Media Access")
                    .setMessage("Storage permission is currently granted. Your app can attach images to notes, save drawing sketches, and export JSON backups.")
                    .setPositiveButton("MANAGE IN APP INFO", (dialog, which) -> openSystemAppSettings())
                    .setNegativeButton("OK", null)
                    .show();
        } else {
            String targetPerm = getTargetStoragePermission();
            if (ActivityCompat.shouldShowRequestPermissionRationale(this, targetPerm)) {
                showPermissionRationaleDialog();
            } else {
                requestStoragePermission();
            }
        }
    }

    private void showPermissionRationaleDialog() {
        new MaterialAlertDialogBuilder(this, R.style.DarkAlertDialogTheme)
                .setTitle("📷 Storage Access Required")
                .setMessage("Notes requires storage/media permission to let you attach images to notes and save JSON database backups.\n\nPlease grant access to continue.")
                .setPositiveButton("GRANT PERMISSION", (dialog, which) -> requestStoragePermission())
                .setNegativeButton("OPEN APP SETTINGS", (dialog, which) -> openSystemAppSettings())
                .setNeutralButton("CANCEL", null)
                .show();
    }

    private void requestStoragePermission() {
        String targetPerm = getTargetStoragePermission();
        ActivityCompat.requestPermissions(this, new String[]{targetPerm}, STORAGE_PERMISSION_REQUEST_CODE);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == STORAGE_PERMISSION_REQUEST_CODE) {
            boolean isGranted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            updatePermissionsUI();
            if (isGranted) {
                Toast.makeText(this, "Storage permission allowed!", Toast.LENGTH_SHORT).show();
            } else {
                showPermissionDeniedDialog();
            }
        }
    }

    private void showPermissionDeniedDialog() {
        new MaterialAlertDialogBuilder(this, R.style.DarkAlertDialogTheme)
                .setTitle("⚠️ Permission Denied")
                .setMessage("Storage permission is required for image attachments and database backups. Please enable storage permission manually in Android Settings.")
                .setPositiveButton("OPEN APP SETTINGS", (dialog, which) -> openSystemAppSettings())
                .setNegativeButton("CANCEL", null)
                .show();
    }

    private void openSystemAppSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Unable to open system settings.", Toast.LENGTH_SHORT).show();
        }
    }

    // Ultra-Premium Dialogs
    private void showAppVersionDialog() {
        new MaterialAlertDialogBuilder(this, R.style.DarkAlertDialogTheme)
                .setTitle("✨ Notes Pro Version Info")
                .setMessage("🚀 Version: 1.0.0 (Build 2026.08 Latest)\n\n" +
                        "⚡ Local Engine: Android Room SQLite Persistence Engine\n\n" +
                        "🎨 UI Palette: Material 3 Dark Surface & Smooth Transitions\n\n" +
                        "🔐 Security: Encrypted Master PIN with SHA-256 Hash Hashing\n\n" +
                        "⚡ Latency: Zero Cloud Latency, 100% Offline Response")
                .setPositiveButton("OK", null)
                .show();
    }

    private void showDataSourceDialog() {
        new MaterialAlertDialogBuilder(this, R.style.DarkAlertDialogTheme)
                .setTitle("💾 Data Source & Storage Architecture")
                .setMessage("🗄️ Database Engine: Android Room Persistence Library over SQLite\n\n" +
                        "📁 Database File: notes_db.db\n\n" +
                        "🔒 Sandboxed Directory: Internal App Storage (/data/user/0/com.example.notesapp/databases/)\n\n" +
                        "🛡️ Data Sovereignty: All notes, voice recordings, sketches & checklists remain 100% isolated on your device.")
                .setPositiveButton("OK", null)
                .show();
    }

    private void showPrivacyPolicyDialog() {
        new MaterialAlertDialogBuilder(this, R.style.DarkAlertDialogTheme)
                .setTitle("🔐 Privacy & Security Commitment")
                .setMessage("🛡️ 100% Local Storage: Your data never leaves your device. No cloud sync, no tracking servers.\n\n" +
                        "🚫 Zero Telemetry: We collect zero analytics, usage statistics, or user behavior metrics.\n\n" +
                        "🔑 Encrypted Master PIN: Secured notes use irreversible local password hashing.\n\n" +
                        "💾 Full Ownership: Export or restore your entire database anytime from Settings.")
                .setPositiveButton("Close", null)
                .show();
    }

    private void showAboutNotesAppDialog() {
        new MaterialAlertDialogBuilder(this, R.style.DarkAlertDialogTheme)
                .setTitle("ℹ️ About Notes Pro")
                .setMessage("✨ Notes Pro is a modern, ultra-fast, and secure personal productivity app.\n\n" +
                        "• Rich Text Notes & Interactive Checklist Support\n" +
                        "• On-Device Voice Memos & Canvas Drawing Sketches\n" +
                        "• Smart Folder Organization & Categorization\n" +
                        "• Privacy-First Security with Master PIN Lock")
                .setPositiveButton("OK", null)
                .show();
    }
}
