package cl.puntodescuento.imagestudio;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private static final int PICK_IMAGE = 41;
    private ImageView preview;
    private TextView status, modeInfo, brightnessLabel, contrastLabel, toleranceLabel;
    private Bitmap original, working, undoSnapshot;
    private String mode = "A · Restauración";
    private int brightness = 0, contrast = 100, tolerance = 35;
    private boolean pickingBackground = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(160, 20, 28));
        getWindow().setNavigationBarColor(Color.BLACK);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(24, 24, 24, 24);
        page.setBackgroundColor(Color.rgb(250, 248, 245));

        TextView title = new TextView(this);
        title.setText("IMAGE STUDIO");
        title.setTextSize(27);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(Color.rgb(190, 25, 32));
        page.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("PUNTO DESCUENTO · Estudio de productos");
        subtitle.setTextSize(14);
        subtitle.setTextColor(Color.DKGRAY);
        subtitle.setPadding(0, 4, 0, 14);
        page.addView(subtitle);

        preview = new ImageView(this);
        preview.setBackgroundColor(Color.rgb(225, 222, 216));
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 300);
        imageParams.bottomMargin = 10;
        page.addView(preview, imageParams);
        preview.setOnTouchListener((v, event) -> {
            if (!pickingBackground || event.getAction() != MotionEvent.ACTION_UP || working == null) return pickingBackground;
            float vw = preview.getWidth(), vh = preview.getHeight();
            float scale = Math.min(vw / working.getWidth(), vh / working.getHeight());
            float left = (vw - working.getWidth() * scale) / 2f;
            float top = (vh - working.getHeight() * scale) / 2f;
            int x = (int)((event.getX() - left) / scale);
            int y = (int)((event.getY() - top) / scale);
            if (x >= 0 && y >= 0 && x < working.getWidth() && y < working.getHeight()) {
                removeConnectedBackground(x, y);
            }
            pickingBackground = false;
            return true;
        });

        Button choose = button("SELECCIONAR PRODUCTO");
        choose.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            startActivityForResult(Intent.createChooser(intent, "Elegir imagen"), PICK_IMAGE);
        });
        page.addView(choose);

        page.addView(section("MODO DE TRABAJO"));
        Button restore = button("A · RESTAURACIÓN");
        restore.setOnClickListener(v -> setMode("A · Restauración"));
        page.addView(restore);
        Button recreate = button("B · RECREACIÓN");
        recreate.setOnClickListener(v -> setMode("B · Recreación"));
        page.addView(recreate);
        modeInfo = bodyText();
        page.addView(modeInfo);
        setMode(mode);

        page.addView(section("ELIMINAR FONDO · LOCAL"));
        Button pickBg = button("TOCAR EL FONDO EN LA IMAGEN");
        pickBg.setOnClickListener(v -> {
            if (working == null) status.setText("Primero selecciona una fotografía.");
            else {
                pickingBackground = true;
                status.setText("Toca una zona del fondo que quieras hacer transparente.");
            }
        });
        page.addView(pickBg);
        Button undo = button("DESHACER ÚLTIMO BORRADO");
        undo.setOnClickListener(v -> {
            if (undoSnapshot != null) {
                working = undoSnapshot.copy(Bitmap.Config.ARGB_8888, true);
                refreshPreview();
                status.setText("Último borrado deshecho.");
            } else status.setText("Todavía no hay un borrado para deshacer.");
        });
        page.addView(undo);

        toleranceLabel = section("Tolerancia del color: 35");
        page.addView(toleranceLabel);
        SeekBar toleranceBar = new SeekBar(this);
        toleranceBar.setMax(100);
        toleranceBar.setProgress(tolerance);
        toleranceBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                tolerance = p;
                toleranceLabel.setText("Tolerancia del color: " + tolerance);
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        page.addView(toleranceBar);

        page.addView(section("AJUSTES FOTOGRÁFICOS"));
        brightnessLabel = section("Brillo: 0");
        page.addView(brightnessLabel);
        SeekBar brightnessBar = new SeekBar(this);
        brightnessBar.setMax(100);
        brightnessBar.setProgress(50);
        brightnessBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                brightness = p - 50;
                brightnessLabel.setText("Brillo: " + brightness);
                refreshPreview();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        page.addView(brightnessBar);

        contrastLabel = section("Contraste: 100%");
        page.addView(contrastLabel);
        SeekBar contrastBar = new SeekBar(this);
        contrastBar.setMax(150);
        contrastBar.setProgress(100);
        contrastBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                contrast = p;
                contrastLabel.setText("Contraste: " + contrast + "%");
                refreshPreview();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        page.addView(contrastBar);

        Button reset = button("RESTAURAR IMAGEN ORIGINAL");
        reset.setOnClickListener(v -> {
            if (original != null) {
                working = original.copy(Bitmap.Config.ARGB_8888, true);
                undoSnapshot = null;
                brightness = 0; contrast = 100;
                brightnessBar.setProgress(50); contrastBar.setProgress(100);
                refreshPreview();
                status.setText("Cambios restaurados.");
            }
        });
        page.addView(reset);

        Button export = button("EXPORTAR PNG 1024 × 1024");
        export.setOnClickListener(v -> exportPng());
        page.addView(export);

        status = bodyText();
        status.setText("Selecciona una fotografía para comenzar.");
        page.addView(status);

        TextView spec = bodyText();
        spec.setText("Salida: PNG RGBA · 1024 × 1024 px.\nEl borrado por color funciona mejor con fondos lisos y contrastados. Puede dejar restos o borrar partes del producto si sus colores se parecen al fondo.");
        spec.setTextSize(12);
        page.addView(spec);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);
    }

    private TextView section(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.BLACK);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setTextSize(15);
        t.setPadding(0, 14, 0, 5);
        return t;
    }

    private TextView bodyText() {
        TextView t = new TextView(this);
        t.setTextColor(Color.DKGRAY);
        t.setTextSize(14);
        t.setPadding(0, 8, 0, 8);
        return t;
    }

    private Button button(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        return b;
    }

    private void setMode(String value) {
        mode = value;
        if (modeInfo != null) {
            modeInfo.setText(mode.equals("A · Restauración")
                ? "Conserva el envase original. Elimina fondos de color uniforme y ajusta luz sin regenerar textos."
                : "Prepara la imagen base. La composición generativa con fondos se incorporará en otra etapa.");
        }
    }

    private void refreshPreview() {
        if (working != null) preview.setImageBitmap(adjustedBitmap(working));
    }

    private Bitmap adjustedBitmap(Bitmap source) {
        Bitmap out = Bitmap.createBitmap(source.getWidth(), source.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float c = contrast / 100f;
        float t = 127f * (1f - c) + brightness * 2.55f;
        float[] matrix = {c,0,0,0,t, 0,c,0,0,t, 0,0,c,0,t, 0,0,0,1,0};
        paint.setColorFilter(new android.graphics.ColorMatrixColorFilter(new android.graphics.ColorMatrix(matrix)));
        canvas.drawBitmap(source, 0, 0, paint);
        return out;
    }

    private void removeConnectedBackground(int sx, int sy) {
        int w = working.getWidth(), h = working.getHeight();
        undoSnapshot = working.copy(Bitmap.Config.ARGB_8888, true);
        int[] pixels = new int[w * h];
        working.getPixels(pixels, 0, w, 0, 0, w, h);
        int seed = pixels[sy * w + sx];
        int sr = Color.red(seed), sg = Color.green(seed), sb = Color.blue(seed);
        int limit = tolerance * tolerance * 3;
        byte[] seen = new byte[pixels.length];
        int[] queue = new int[pixels.length];
        int head = 0, tail = 0;
        int start = sy * w + sx;
        queue[tail++] = start;
        seen[start] = 1;
        while (head < tail) {
            int idx = queue[head++];
            int color = pixels[idx];
            int dr = Color.red(color) - sr;
            int dg = Color.green(color) - sg;
            int db = Color.blue(color) - sb;
            int dist = dr * dr + dg * dg + db * db;
            if (dist <= limit) {
                pixels[idx] = Color.TRANSPARENT;
                int x = idx % w, y = idx / w;
                if (x > 0 && seen[idx - 1] == 0) { seen[idx - 1] = 1; queue[tail++] = idx - 1; }
                if (x + 1 < w && seen[idx + 1] == 0) { seen[idx + 1] = 1; queue[tail++] = idx + 1; }
                if (y > 0 && seen[idx - w] == 0) { seen[idx - w] = 1; queue[tail++] = idx - w; }
                if (y + 1 < h && seen[idx + w] == 0) { seen[idx + w] = 1; queue[tail++] = idx + w; }
            }
        }
        working.setPixels(pixels, 0, w, 0, 0, w, h);
        refreshPreview();
        status.setText("Fondo conectado eliminado. Si borró parte del producto, restaura la imagen y baja la tolerancia.");
    }

    private void exportPng() {
        if (working == null) {
            status.setText("Primero selecciona una fotografía.");
            return;
        }
        Bitmap adjusted = adjustedBitmap(working);
        Bitmap output = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR);
        float scale = Math.min(768f / adjusted.getWidth(), 768f / adjusted.getHeight());
        float w = adjusted.getWidth() * scale, h = adjusted.getHeight() * scale;
        RectF dest = new RectF((1024f-w)/2f, (1024f-h)/2f, (1024f+w)/2f, (1024f+h)/2f);
        canvas.drawBitmap(adjusted, null, dest, new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, "PD_" + System.currentTimeMillis() + ".png");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ImageStudioPD");
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new Exception("No se pudo crear el archivo");
            OutputStream stream = getContentResolver().openOutputStream(uri);
            if (stream == null) throw new Exception("No se pudo abrir el archivo");
            output.compress(Bitmap.CompressFormat.PNG, 100, stream);
            stream.close();
            status.setText("PNG guardado en Imágenes / ImageStudioPD.");
        } catch (Exception e) {
            status.setText("No se pudo exportar: " + e.getMessage());
        }
        adjusted.recycle();
        output.recycle();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE && resultCode == RESULT_OK && data != null) {
            try {
                Uri uri = data.getData();
                InputStream input = getContentResolver().openInputStream(uri);
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeStream(input, null, bounds);
                if (input != null) input.close();
                int sample = 1;
                while (Math.max(bounds.outWidth / sample, bounds.outHeight / sample) > 1600) sample *= 2;
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = sample;
                input = getContentResolver().openInputStream(uri);
                original = BitmapFactory.decodeStream(input, null, opts);
                if (input != null) input.close();
                if (original == null) throw new Exception("Formato no compatible");
                working = original.copy(Bitmap.Config.ARGB_8888, true);
                undoSnapshot = null;
                brightness = 0; contrast = 100; pickingBackground = false;
                refreshPreview();
                status.setText("Imagen cargada. Para quitar el fondo, toca su color en la vista previa.");
            } catch (Exception e) {
                status.setText("No se pudo abrir la imagen: " + e.getMessage());
            }
        }
    }
}
