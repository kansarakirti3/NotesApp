package com.example.notesapp;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.notesapp.utils.Card3DEffectHelper;

import java.util.ArrayList;
import java.util.List;

public class PermissionActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 101;
    private boolean isFromSettings = false;
    private TextView tvStatusNotification, tvStatusStorage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_permission);

        isFromSettings = getIntent() != null && getIntent().getBooleanExtra("EXTRA_FROM_SETTINGS", false);

        tvStatusNotification = findViewById(R.id.tv_status_notification);
        tvStatusStorage = findViewById(R.id.tv_status_storage);

        View cardNotification = findViewById(R.id.card_perm_notification);
        View cardStorage = findViewById(R.id.card_perm_storage);
        View btnAllow = findViewById(R.id.btn_allow_permissions);
        View btnSkip = findViewById(R.id.btn_skip_permissions);

        updatePermissionStatusUI();

        Card3DEffectHelper.apply3DToButtons(btnAllow, btnSkip, cardNotification, cardStorage);

        btnAllow.setOnClickListener(v -> requestAppPermissions());

        btnSkip.setOnClickListener(v -> proceedToApp());
    }

    private void updatePermissionStatusUI() {
        boolean notifGranted = true;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }

        boolean storageGranted;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            storageGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED;
        } else {
            storageGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }

        if (tvStatusNotification != null) {
            tvStatusNotification.setText(notifGranted ? "Granted ✓" : "Optional");
            tvStatusNotification.setTextColor(notifGranted ? 0xFF4ADE80 : 0xFFD8B4FE);
        }

        if (tvStatusStorage != null) {
            tvStatusStorage.setText(storageGranted ? "Granted ✓" : "Optional");
            tvStatusStorage.setTextColor(storageGranted ? 0xFF4ADE80 : 0xFF38BDF8);
        }
    }

    private void requestAppPermissions() {
        List<String> neededPermissions = new ArrayList<>();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                neededPermissions.add(Manifest.permission.POST_NOTIFICATIONS);
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED) {
                neededPermissions.add(Manifest.permission.READ_MEDIA_IMAGES);
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                neededPermissions.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            }
        }

        if (!neededPermissions.isEmpty()) {
            ActivityCompat.requestPermissions(this, neededPermissions.toArray(new String[0]), PERMISSION_REQUEST_CODE);
        } else {
            proceedToApp();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            updatePermissionStatusUI();
            proceedToApp();
        }
    }

    private void proceedToApp() {
        SharedPreferences settingsPrefs = getSharedPreferences("settings", MODE_PRIVATE);
        settingsPrefs.edit().putBoolean("first_launch_permission_shown", true).apply();

        if (isFromSettings) {
            finish();
        } else {
            Intent intent = new Intent(PermissionActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
        }
    }
}
