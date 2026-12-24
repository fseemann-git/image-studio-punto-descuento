package cl.puntodescuento.imagestudio;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final int PICK_IMAGE = 41;
    private ImageView preview;
    private TextView status;
    private TextView modeInfo;
    private String mode = "A · Restauración";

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
            LinearLayout.LayoutParams.MATCH_PARENT, 340);
        imageParams.bottomMargin = 16;
        page.addView(preview, imageParams);

        Button choose = button("SELECCIONAR PRODUCTO");
        choose.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            startActivityForResult(Intent.createChooser(intent, "Elegir imagen"), PICK_IMAGE);
        });
        page.addView(choose);

        TextView modeTitle = section("MODO DE TRABAJO");
        page.addView(modeTitle);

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

        status = new TextView(this);
        status.setText("Selecciona una fotografía para comenzar.");
        status.setTextColor(Color.DKGRAY);
        status.setTextSize(14);
        status.setPadding(0, 12, 0, 4);
        page.addView(status);

        TextView spec = new TextView(this);
        spec.setText("Formato objetivo: PNG transparente · 1024 × 1024 px\nProducto centrado · máximo 75% del lado mayor\nLa exportación se habilitará al incorporar el procesamiento.");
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
        t.setPadding(0, 24, 0, 8);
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
                ? "Conservar el envase original. Eliminar fondo y mejorar luz, nitidez y presentación sin alterar textos, marca ni colores."
                : "Preparar una fotografía comercial con ambiente y fondo. El envase real debe conservarse sin reescribir sus textos.");
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            preview.setImageURI(uri);
            status.setText("Imagen cargada. Modo seleccionado: " + mode + ".\nEl procesamiento todavía no está activado en esta versión inicial.");
        }
    }
}
