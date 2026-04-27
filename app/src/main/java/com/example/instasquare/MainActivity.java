package com.example.instasquare;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int REQUEST_PICK_IMAGES = 1001;
    private static final int MAX_DECODE_SIDE = 4096;
    private static final int BLUR_PREVIEW_SIDE = 640;

    private final ArrayList<Uri> selectedUris = new ArrayList<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private LinearLayout previewStrip;
    private TextView statusText;
    private Button saveButton;
    private RadioGroup modeGroup;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(createContentView());
        updateSelectionUi();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode != REQUEST_PICK_IMAGES || resultCode != RESULT_OK || data == null) {
            return;
        }

        selectedUris.clear();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                Uri uri = data.getClipData().getItemAt(i).getUri();
                selectedUris.add(uri);
                persistReadPermission(uri);
            }
        } else if (data.getData() != null) {
            Uri uri = data.getData();
            selectedUris.add(uri);
            persistReadPermission(uri);
        }

        updateSelectionUi();
    }

    private View createContentView() {
        int padding = dp(20);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(Color.rgb(246, 245, 242));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(padding, dp(28), padding, padding);
        scrollView.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        TextView title = new TextView(this);
        title.setText("InstaSquare");
        title.setTextColor(Color.rgb(32, 33, 36));
        title.setTextSize(30);
        title.setGravity(Gravity.START);
        root.addView(title, matchWrap());

        TextView subtitle = new TextView(this);
        subtitle.setText("Make square Instagram-ready copies without cropping the original photo.");
        subtitle.setTextColor(Color.rgb(95, 99, 104));
        subtitle.setTextSize(15);
        subtitle.setPadding(0, dp(6), 0, dp(20));
        root.addView(subtitle, matchWrap());

        Button pickButton = new Button(this);
        pickButton.setText("Select photos");
        pickButton.setAllCaps(false);
        pickButton.setOnClickListener(v -> openImagePicker());
        root.addView(pickButton, matchWrap());

        modeGroup = new RadioGroup(this);
        modeGroup.setOrientation(RadioGroup.HORIZONTAL);
        modeGroup.setPadding(0, dp(16), 0, dp(8));
        root.addView(modeGroup, matchWrap());

        addModeButton("Black", 1, true);
        addModeButton("White", 2, false);
        addModeButton("Blur", 3, false);

        HorizontalScrollView horizontalScrollView = new HorizontalScrollView(this);
        horizontalScrollView.setHorizontalScrollBarEnabled(false);
        horizontalScrollView.setPadding(0, dp(8), 0, dp(8));
        root.addView(horizontalScrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(112)
        ));

        previewStrip = new LinearLayout(this);
        previewStrip.setOrientation(LinearLayout.HORIZONTAL);
        horizontalScrollView.addView(previewStrip, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        statusText = new TextView(this);
        statusText.setTextColor(Color.rgb(95, 99, 104));
        statusText.setTextSize(14);
        statusText.setPadding(0, dp(8), 0, dp(8));
        root.addView(statusText, matchWrap());

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setVisibility(View.GONE);
        progressBar.setMax(100);
        root.addView(progressBar, matchWrap());

        saveButton = new Button(this);
        saveButton.setText("Save square copies");
        saveButton.setAllCaps(false);
        saveButton.setOnClickListener(v -> saveSelectedImages());
        LinearLayout.LayoutParams saveParams = matchWrap();
        saveParams.topMargin = dp(12);
        root.addView(saveButton, saveParams);

        return scrollView;
    }

    private void addModeButton(String label, int id, boolean checked) {
        RadioButton radioButton = new RadioButton(this);
        radioButton.setId(id);
        radioButton.setText(label);
        radioButton.setTextSize(15);
        radioButton.setTextColor(Color.rgb(32, 33, 36));
        radioButton.setChecked(checked);
        modeGroup.addView(radioButton, new RadioGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
    }

    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_PICK_IMAGES);
    }

    private void persistReadPermission(Uri uri) {
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // Some document providers grant session access only; processing still works immediately.
        }
    }

    private void updateSelectionUi() {
        previewStrip.removeAllViews();
        saveButton.setEnabled(!selectedUris.isEmpty());

        if (selectedUris.isEmpty()) {
            statusText.setText("No photos selected.");
            TextView empty = new TextView(this);
            empty.setText("Selected photos will appear here.");
            empty.setTextColor(Color.rgb(95, 99, 104));
            empty.setGravity(Gravity.CENTER_VERTICAL);
            previewStrip.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            ));
            return;
        }

        statusText.setText(selectedUris.size() == 1 ? "1 photo selected." : selectedUris.size() + " photos selected.");
        for (Uri uri : selectedUris) {
            ImageView imageView = new ImageView(this);
            imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            imageView.setImageURI(uri);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(92), dp(92));
            params.setMargins(0, 0, dp(10), 0);
            previewStrip.addView(imageView, params);
        }
    }

    private void saveSelectedImages() {
        if (selectedUris.isEmpty()) {
            return;
        }

        Mode mode = currentMode();
        setBusy(true);
        progressBar.setProgress(0);
        statusText.setText("Preparing photos...");

        executor.execute(() -> {
            int savedCount = 0;
            String lastError = null;

            for (int i = 0; i < selectedUris.size(); i++) {
                Uri sourceUri = selectedUris.get(i);
                Bitmap source = null;
                Bitmap square = null;
                try {
                    source = decodeBitmap(sourceUri);
                    square = createSquareImage(source, mode);
                    Uri savedUri = saveBitmap(square, mode);

                    savedCount++;
                    int progress = Math.round((i + 1) * 100f / selectedUris.size());
                    runOnUiThread(() -> {
                        progressBar.setProgress(progress);
                        statusText.setText("Saved " + progress + "%");
                    });
                    if (savedUri == null) {
                        lastError = "Could not save one of the processed images.";
                    }
                } catch (Exception exception) {
                    lastError = exception.getMessage();
                } finally {
                    if (source != null && !source.isRecycled()) {
                        source.recycle();
                    }
                    if (square != null && !square.isRecycled()) {
                        square.recycle();
                    }
                }
            }

            int finalSavedCount = savedCount;
            String finalLastError = lastError;
            runOnUiThread(() -> {
                setBusy(false);
                String message = finalSavedCount == 1
                        ? "Saved 1 square copy to Pictures/InstaSquare."
                        : "Saved " + finalSavedCount + " square copies to Pictures/InstaSquare.";
                if (finalSavedCount == 0 && finalLastError != null) {
                    message = "Could not save photos: " + finalLastError;
                } else if (finalLastError != null) {
                    message += " Some photos failed: " + finalLastError;
                }
                statusText.setText(message);
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            });
        });
    }

    private void setBusy(boolean busy) {
        progressBar.setVisibility(busy ? View.VISIBLE : View.GONE);
        saveButton.setEnabled(!busy && !selectedUris.isEmpty());
        modeGroup.setEnabled(!busy);
    }

    private Mode currentMode() {
        int id = modeGroup.getCheckedRadioButtonId();
        if (id == 2) {
            return Mode.WHITE;
        }
        if (id == 3) {
            return Mode.BLUR;
        }
        return Mode.BLACK;
    }

    private Bitmap createSquareImage(Bitmap source, Mode mode) {
        int outputSize = Math.max(source.getWidth(), source.getHeight());
        Bitmap output = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);

        if (mode == Mode.BLUR) {
            drawBlurredCoverBackground(canvas, source, outputSize, paint);
        } else {
            canvas.drawColor(mode == Mode.BLACK ? Color.BLACK : Color.WHITE);
        }

        float left = (outputSize - source.getWidth()) / 2f;
        float top = (outputSize - source.getHeight()) / 2f;
        canvas.drawBitmap(source, left, top, paint);
        return output;
    }

    private void drawBlurredCoverBackground(Canvas canvas, Bitmap source, int outputSize, Paint paint) {
        int smallSize = Math.min(BLUR_PREVIEW_SIDE, outputSize);
        Bitmap smallBackground = Bitmap.createBitmap(smallSize, smallSize, Bitmap.Config.ARGB_8888);
        Canvas smallCanvas = new Canvas(smallBackground);
        drawCover(smallCanvas, source, smallSize, paint);
        stackBlur(smallBackground, Math.max(12, smallSize / 22));
        canvas.drawBitmap(smallBackground, null, new RectF(0, 0, outputSize, outputSize), paint);
        smallBackground.recycle();
    }

    private void drawCover(Canvas canvas, Bitmap source, int outputSize, Paint paint) {
        float scale = Math.max(outputSize / (float) source.getWidth(), outputSize / (float) source.getHeight());
        float scaledWidth = source.getWidth() * scale;
        float scaledHeight = source.getHeight() * scale;
        float left = (outputSize - scaledWidth) / 2f;
        float top = (outputSize - scaledHeight) / 2f;
        canvas.drawBitmap(source, null, new RectF(left, top, left + scaledWidth, top + scaledHeight), paint);
    }

    private Bitmap decodeBitmap(Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream inputStream = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(inputStream, null, bounds);
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, MAX_DECODE_SIDE);
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;

        Bitmap bitmap;
        try (InputStream inputStream = getContentResolver().openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(inputStream, null, options);
        }

        if (bitmap == null) {
            throw new IOException("The selected file could not be decoded.");
        }

        return rotateFromExif(uri, bitmap);
    }

    private int sampleSizeFor(int width, int height, int maxSide) {
        int sampleSize = 1;
        int largestSide = Math.max(width, height);
        while (largestSide / sampleSize > maxSide) {
            sampleSize *= 2;
        }
        return sampleSize;
    }

    private Bitmap rotateFromExif(Uri uri, Bitmap bitmap) {
        try (InputStream inputStream = getContentResolver().openInputStream(uri)) {
            if (inputStream == null) {
                return bitmap;
            }

            ExifInterface exif = new ExifInterface(inputStream);
            int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            Matrix matrix = new Matrix();
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    matrix.postRotate(90);
                    break;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    matrix.postRotate(180);
                    break;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    matrix.postRotate(270);
                    break;
                default:
                    return bitmap;
            }

            Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            bitmap.recycle();
            return rotated;
        } catch (IOException ignored) {
            return bitmap;
        }
    }

    private Uri saveBitmap(Bitmap bitmap, Mode mode) throws IOException {
        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date());
        String filename = "instasquare_" + mode.name().toLowerCase(Locale.US) + "_" + timestamp + ".jpg";

        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, filename);
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/InstaSquare");
        values.put(MediaStore.Images.Media.IS_PENDING, 1);

        ContentResolver resolver = getContentResolver();
        Uri collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
        Uri itemUri = resolver.insert(collection, values);
        if (itemUri == null) {
            return null;
        }

        try (OutputStream outputStream = resolver.openOutputStream(itemUri)) {
            if (outputStream == null || !bitmap.compress(Bitmap.CompressFormat.JPEG, 95, outputStream)) {
                resolver.delete(itemUri, null, null);
                throw new IOException("Could not write the image file.");
            }
        }

        ContentValues completedValues = new ContentValues();
        completedValues.put(MediaStore.Images.Media.IS_PENDING, 0);
        resolver.update(itemUri, completedValues, null, null);
        return itemUri;
    }

    private void stackBlur(Bitmap bitmap, int radius) {
        if (radius < 1) {
            return;
        }

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] pixels = new int[width * height];
        int[] blurredPixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);

        int[] prefixR = new int[width + 1];
        int[] prefixG = new int[width + 1];
        int[] prefixB = new int[width + 1];

        for (int y = 0; y < height; y++) {
            int rowOffset = y * width;
            prefixR[0] = 0;
            prefixG[0] = 0;
            prefixB[0] = 0;
            for (int x = 0; x < width; x++) {
                int color = pixels[rowOffset + x];
                prefixR[x + 1] = prefixR[x] + Color.red(color);
                prefixG[x + 1] = prefixG[x] + Color.green(color);
                prefixB[x + 1] = prefixB[x] + Color.blue(color);
            }

            for (int x = 0; x < width; x++) {
                int left = Math.max(0, x - radius);
                int right = Math.min(width - 1, x + radius);
                int count = right - left + 1;
                blurredPixels[rowOffset + x] = Color.rgb(
                        (prefixR[right + 1] - prefixR[left]) / count,
                        (prefixG[right + 1] - prefixG[left]) / count,
                        (prefixB[right + 1] - prefixB[left]) / count
                );
            }
        }

        int[] prefixA = new int[height + 1];
        prefixR = new int[height + 1];
        prefixG = new int[height + 1];
        prefixB = new int[height + 1];

        for (int x = 0; x < width; x++) {
            prefixA[0] = 0;
            prefixR[0] = 0;
            prefixG[0] = 0;
            prefixB[0] = 0;

            for (int y = 0; y < height; y++) {
                int color = blurredPixels[y * width + x];
                prefixA[y + 1] = prefixA[y] + Color.alpha(color);
                prefixR[y + 1] = prefixR[y] + Color.red(color);
                prefixG[y + 1] = prefixG[y] + Color.green(color);
                prefixB[y + 1] = prefixB[y] + Color.blue(color);
            }

            for (int y = 0; y < height; y++) {
                int top = Math.max(0, y - radius);
                int bottom = Math.min(height - 1, y + radius);
                int count = bottom - top + 1;
                pixels[y * width + x] = Color.argb(
                        (prefixA[bottom + 1] - prefixA[top]) / count,
                        (prefixR[bottom + 1] - prefixR[top]) / count,
                        (prefixG[bottom + 1] - prefixG[top]) / count,
                        (prefixB[bottom + 1] - prefixB[top]) / count
                );
            }
        }

        bitmap.setPixels(pixels, 0, width, 0, 0, width, height);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private enum Mode {
        BLACK,
        WHITE,
        BLUR
    }
}
