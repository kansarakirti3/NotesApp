package com.example.notesapp;

import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class ImagePreviewActivity extends AppCompatActivity {

    private LinearLayout layoutCanvas;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_image_preview);

        layoutCanvas = findViewById(R.id.layout_canvas);
        TextView tvTitle = findViewById(R.id.tv_preview_title);
        TextView tvContent = findViewById(R.id.tv_preview_content);
        TextView tvBrand = findViewById(R.id.tv_preview_brand);

        String title = getIntent().getStringExtra("title");
        String content = getIntent().getStringExtra("content");
        if (title != null) tvTitle.setText(title);
        if (content != null) tvContent.setText(content);

        // Get Phone Brand
        String brand = Build.MANUFACTURER;
        if (brand != null && !brand.isEmpty()) {
            brand = brand.substring(0, 1).toUpperCase() + brand.substring(1);
            tvBrand.setText(brand + " Notes");
        } else {
            tvBrand.setText("My Notes");
        }

        findViewById(R.id.btn_back_preview).setOnClickListener(v -> finish());
        
        findViewById(R.id.btn_save).setOnClickListener(v -> saveToGallery());
        
        findViewById(R.id.btn_share_action).setOnClickListener(v -> shareImage());
    }

    private Bitmap getCanvasBitmap() {
        Bitmap bitmap = Bitmap.createBitmap(layoutCanvas.getWidth(), layoutCanvas.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        layoutCanvas.draw(canvas);
        return bitmap;
    }

    private void saveToGallery() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && 
            androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            androidx.core.app.ActivityCompat.requestPermissions(this, new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 100);
            return;
        }

        Bitmap bitmap = getCanvasBitmap();
        String fileName = "Note_" + System.currentTimeMillis() + ".png";
        
        OutputStream fos;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
                values.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES);
                values.put(MediaStore.MediaColumns.IS_PENDING, 1);
                
                Uri imageUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                fos = getContentResolver().openOutputStream(imageUri);
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
                if (fos != null) fos.close();
                
                values.clear();
                values.put(MediaStore.MediaColumns.IS_PENDING, 0);
                getContentResolver().update(imageUri, values, null, null);
                
                Toast.makeText(this, "Saved to Gallery!", Toast.LENGTH_SHORT).show();
            } else {
                File imagesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
                if (!imagesDir.exists()) imagesDir.mkdirs();
                File image = new File(imagesDir, fileName);
                fos = new FileOutputStream(image);
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
                if (fos != null) fos.close();
                
                // Trigger media scanner to show image in gallery
                android.media.MediaScannerConnection.scanFile(this, new String[]{image.getAbsolutePath()}, new String[]{"image/png"}, null);
                Toast.makeText(this, "Saved to Gallery!", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Failed to save image", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @androidx.annotation.NonNull String[] permissions, @androidx.annotation.NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 100 && grantResults.length > 0 && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            saveToGallery();
        } else {
            Toast.makeText(this, "Permission denied to save image", Toast.LENGTH_SHORT).show();
        }
    }

    private void shareImage() {
        Bitmap bitmap = getCanvasBitmap();
        try {
            File cachePath = new File(getCacheDir(), "images");
            cachePath.mkdirs();
            File imageFile = new File(cachePath, "shared_note.png");
            FileOutputStream stream = new FileOutputStream(imageFile);
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
            stream.close();

            Uri imageUri = FileProvider.getUriForFile(this, "com.example.notesapp.fileprovider", imageFile);

            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("image/png");
            shareIntent.putExtra(Intent.EXTRA_STREAM, imageUri);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(shareIntent, "Share note image via"));
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Failed to share image", Toast.LENGTH_SHORT).show();
        }
    }
}
