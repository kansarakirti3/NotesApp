package com.example.notesapp;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class LicensesActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_licenses);

        MaterialToolbar toolbar = findViewById(R.id.toolbar_licenses);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        // Setup click listeners for each license view button
        findViewById(R.id.btn_license_kotlin).setOnClickListener(v -> showLicenseDialog("Kotlin Stdlib", getApacheLicenseText()));
        findViewById(R.id.btn_license_jetpack).setOnClickListener(v -> showLicenseDialog("Android Jetpack", getApacheLicenseText()));
        findViewById(R.id.btn_license_material).setOnClickListener(v -> showLicenseDialog("Material Design Components", getApacheLicenseText()));
        findViewById(R.id.btn_license_okhttp).setOnClickListener(v -> showLicenseDialog("OkHttp Client", getApacheLicenseText()));
        findViewById(R.id.btn_license_firebase).setOnClickListener(v -> showLicenseDialog("Firebase SDK", getApacheLicenseText()));
    }

    private void showLicenseDialog(String libraryName, String licenseText) {
        TextView textView = new TextView(this);
        textView.setText(licenseText);
        // Set dynamic white text (which is black in light mode, white in dark mode)
        textView.setTextColor(ContextCompat.getColor(this, R.color.white));
        textView.setTextSize(14.0f);
        
        android.widget.ScrollView scrollView = new android.widget.ScrollView(this);
        scrollView.setPadding(32, 24, 32, 24);
        scrollView.addView(textView);

        new MaterialAlertDialogBuilder(this, R.style.DarkAlertDialogTheme)
                .setTitle(libraryName)
                .setView(scrollView)
                .setPositiveButton("OK", null)
                .show();
    }

    private String getApacheLicenseText() {
        return "Apache License\n"
                + "Version 2.0, January 2004\n"
                + "http://www.apache.org/licenses/\n\n"
                + "TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION\n\n"
                + "1. Definitions.\n\n"
                + "  \"License\" shall mean the terms and conditions for use, reproduction, and distribution as defined by Sections 1 through 9 of this document.\n\n"
                + "  \"Licensor\" shall mean the copyright owner or entity authorized by the copyright owner that is granting the License.\n\n"
                + "  \"Legal Entity\" shall mean the union of the acting entity and all other entities that control, are controlled by, or are under common control with that entity. For the purposes of this definition, \"control\" means (i) the power, direct or indirect, to cause the direction or management of such entity, whether by contract or otherwise, or (ii) ownership of fifty percent (50%) or more of the outstanding shares, or (iii) beneficial ownership of such entity.\n\n"
                + "  \"You\" (or \"Your\") shall mean an individual or Legal Entity exercising permissions granted by this License.\n\n"
                + "  \"Source\" form shall mean the preferred form for making modifications, including but not limited to software source code, documentation source, and configuration files.\n\n"
                + "  \"Object\" form shall mean any form resulting from mechanical transformation or translation of a Source form, including but not limited to compiled object code, generated documentation, and conversions to other media types.\n\n"
                + "  \"Work\" shall mean the work of authorship, whether in Source or Object form, made available under the License, as indicated by a copyright notice that is included in or attached to the work.\n\n"
                + "  \"Derivative Works\" shall mean any work, whether in Source or Object form, that is based on (or derived from) the Work and for which the editorial revisions, annotations, elaborations, or other modifications represent, as a whole, an original work of authorship.\n\n"
                + "2. Grant of Copyright License. Subject to the terms and conditions of this License, each Contributor hereby grants to You a perpetual, worldwide, non-exclusive, no-charge, royalty-free, irrevocable copyright license to reproduce, prepare Derivative Works of, publicly display, publicly perform, sublicense, and distribute the Work and such Derivative Works in Source or Object form.";
    }
}
