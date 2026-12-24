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
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private static final int PICK_IMAGE = 41;
    private ImageView preview;
    private TextView status;
    private TextView modeInfo;
    private TextView brightnessLabel;
    private TextView contrastLabel;
    private Bitmap original;
    private String mode = "A · Restauración";
    private int brightness = 0;
    private int contrast = 100;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(160, 20, 28));
        getWindow().setNavigationBarColor(Color.BLACK);

        ScrollView scroll = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(28, 30, 28, 28);
        page.setBackgroundColor(Color.rgb(250, 248, 245));
        scroll.addView(page);

        TextView title = new TextView(this);
        title.setText("IMAGE STUDIO");
        title.setTextSize(27);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(Color.rgb(190, 25, 32));
        page.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("PUNTO DESCUENTO  ·  Estudio de productos");
        subtitle.setTextSize(14);
        subtitle.setTextColor(Color.DKGRAY);
        subtitle.setPadding(0, 4, 0, 22);
        page.addView(subtitle);

        preview = new ImageView(this);
        preview.setBackgroundColor(Color.rgb(235, 232, 226));
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 340);
        imageParams.bottomMargin = 16;
        page.addView(preview, imageParams);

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

        modeInfo = new TextView(this);
        modeInfo.setTextColor(Color.DKGRAY);
        modeInfo.setTextSize(14);
        modeInfo.setPadding(0, 12, 0, 12);
        page.addView(modeInfo);
        setMode(mode);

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

        Button export = button("EXPORTAR PNG 1024 × 1024");
        export.setOnClickListener(v -> exportPng());
        page.addView(export);

        status = new TextView(this);
        status.setText("Selecciona una fotografía para comenzar.");
        status.setTextColor(Color.DKGRAY);
        status.setTextSize(14);
        status.setPadding(0, 12, 0, 4);
        page.addView(status);

        TextView spec = new TextView(this);
        spec.setText("Exportación: PNG RGBA · 1024 × 1024 px\nImagen centrada en un lienzo transparente; área máxima de 75%.\nNota: el fondo que venga en la foto original todavía no se elimina automáticamente.");
        spec.setTextColor(Color.GRAY);
        spec.setTextSize(12);
        spec.setPadding(0, 22, 0, 0);
        page.addView(spec);
        setContentView(scroll);
    }

    private TextView section(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.BLACK);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setTextSize(15);
        t.setPadding(0, 18, 0, 6);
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
                ? "Modo A: conserva el envase original. Ajusta brillo y contraste sin regenerar textos ni gráficos."
                : "Modo B: esta versión permite preparar la imagen base. La composición generativa con fondos se incorporará más adelante.");
        }
    }

    private void refreshPreview() {
        if (original != null) preview.setImageBitmap(adjustedBitmap(original));
    }

    private Bitmap adjustedBitmap(Bitmap source) {
        Bitmap out = Bitmap.createBitmap(source.getWidth(), source.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float c = contrast / 100f;
        float t = 127f * (1f - c) + brightness * 2.55f;
        float[] matrix = {
            c,0,0,0,t,
            0,c,0,0,t,
            0,0,c,0,t,
            0,0,0,1,0
        };
        paint.setColorFilter(new android.graphics.ColorMatrixColorFilter(new android.graphics.ColorMatrix(matrix)));
        canvas.drawBitmap(source, 0, 0, paint);
        return out;
    }

    private void exportPng() {
        if (original == null) {
            status.setText("Primero selecciona una fotografía.");
            return;
        }
        Bitmap adjusted = adjustedBitmap(original);
        Bitmap output = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR);
        float scale = Math.min(768f / adjusted.getWidth(), 768f / adjusted.getHeight());
        float w = adjusted.getWidth() * scale;
        float h = adjusted.getHeight() * scale;
        RectF dest = new RectF((1024f-w)/2f, (1024f-h)/2f, (1024f+w)/2f, (1024f+h)/2f);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(adjusted, null, dest, paint);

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
            status.setText("PNG exportado en Imágenes / ImageStudioPD. Revisa el fondo: la foto original todavía puede tenerlo.");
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
                original = BitmapFactory.decodeStream(input);
                if (input != null) input.close();
                if (original == null) throw new Exception("Formato de imagen no compatible");
                brightness = 0;
                contrast = 100;
                refreshPreview();
                status.setText("Imagen cargada. Ajusta brillo y contraste; luego exporta.");
            } catch (Exception e) {
                status.setText("No se pudo abrir la imagen: " + e.getMessage());
            }
        }
    }
}
