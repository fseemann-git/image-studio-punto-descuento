package cl.puntodescuento.imagestudio;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.*;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayDeque;

public class MainActivity extends Activity {
    private static final int PICK_IMAGE = 41;
    private ImageView preview;
    private TextView status, modeInfo, brightnessLabel, contrastLabel, toleranceLabel, brushLabel;
    private Bitmap original, working;
    private final ArrayDeque<Bitmap> undo = new ArrayDeque<>();
    private String mode = "A · Restauración", tool = "BACKGROUND";
    private int brightness = 0, contrast = 100, tolerance = 35, brushSize = 36;
    private int background = 0;
    private boolean shadow = false, pickingBackground = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(160, 20, 28));
        getWindow().setNavigationBarColor(Color.BLACK);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(22, 22, 22, 28);
        page.setBackgroundColor(Color.rgb(250,248,245));

        TextView title = new TextView(this);
        title.setText("IMAGE STUDIO");
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(Color.rgb(190,25,32));
        page.addView(title);
        TextView subtitle = bodyText();
        subtitle.setText("PUNTO DESCUENTO · Editor de productos");
        page.addView(subtitle);

        preview = new ImageView(this);
        preview.setBackgroundColor(Color.rgb(225,222,216));
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setLayerType(ImageView.LAYER_TYPE_SOFTWARE, null);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, 290);
        ip.bottomMargin = 8;
        page.addView(preview, ip);
        preview.setOnTouchListener((v,e) -> handleImageTouch(e));

        Button choose = button("ABRIR FOTOGRAFÍA");
        choose.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            startActivityForResult(Intent.createChooser(i,"Seleccionar producto"),PICK_IMAGE);
        });
        page.addView(choose);

        page.addView(section("1. MODO"));
        LinearLayout modes = horizontal();
        Button a = button("A · RESTAURAR");
        Button b = button("B · ESCENA");
        a.setOnClickListener(v -> setMode("A · Restauración"));
        b.setOnClickListener(v -> setMode("B · Recreación"));
        modes.addView(a,new LinearLayout.LayoutParams(0,-2,1));
        modes.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        page.addView(modes);
        modeInfo = bodyText();
        page.addView(modeInfo);
        setMode(mode);

        page.addView(section("2. QUITAR FONDO"));
        LinearLayout tools = horizontal();
        Button bg = button("COLOR");
        Button erase = button("BORRAR");
        Button restore = button("RECUPERAR");
        bg.setOnClickListener(v -> { tool="BACKGROUND"; status.setText("Toca el color del fondo en la imagen."); });
        erase.setOnClickListener(v -> { tool="ERASE"; status.setText("Pinta sobre las zonas que quieras borrar."); });
        restore.setOnClickListener(v -> { tool="RESTORE"; status.setText("Pinta para recuperar partes de la foto original."); });
        tools.addView(bg,new LinearLayout.LayoutParams(0,-2,1));
        tools.addView(erase,new LinearLayout.LayoutParams(0,-2,1));
        tools.addView(restore,new LinearLayout.LayoutParams(0,-2,1));
        page.addView(tools);

        toleranceLabel = section("Tolerancia de color: 35");
        page.addView(toleranceLabel);
        SeekBar tol = new SeekBar(this); tol.setMax(100); tol.setProgress(tolerance);
        tol.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){tolerance=p;toleranceLabel.setText("Tolerancia de color: "+p);}
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        });
        page.addView(tol);
        brushLabel = section("Tamaño del pincel: 36");
        page.addView(brushLabel);
        SeekBar brush = new SeekBar(this); brush.setMax(120); brush.setProgress(36);
        brush.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){brushSize=Math.max(4,p);brushLabel.setText("Tamaño del pincel: "+brushSize);}
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        });
        page.addView(brush);

        LinearLayout history = horizontal();
        Button undoButton = button("DESHACER");
        Button reset = button("REINICIAR");
        undoButton.setOnClickListener(v -> undo());
        reset.setOnClickListener(v -> resetImage());
        history.addView(undoButton,new LinearLayout.LayoutParams(0,-2,1));
        history.addView(reset,new LinearLayout.LayoutParams(0,-2,1));
        page.addView(history);

        page.addView(section("3. LUZ Y CONTRASTE"));
        brightnessLabel = section("Brillo: 0"); page.addView(brightnessLabel);
        SeekBar bright = new SeekBar(this); bright.setMax(100); bright.setProgress(50);
        bright.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){brightness=p-50;brightnessLabel.setText("Brillo: "+brightness);refreshPreview();}
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        }); page.addView(bright);
        contrastLabel = section("Contraste: 100%"); page.addView(contrastLabel);
        SeekBar cont = new SeekBar(this); cont.setMax(150); cont.setProgress(100);
        cont.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){contrast=p;contrastLabel.setText("Contraste: "+p+"%");refreshPreview();}
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        }); page.addView(cont);

        page.addView(section("4. FONDO DE EXPORTACIÓN"));
        LinearLayout backs = horizontal();
        String[] names={"Transparente","Blanco","Gris estudio","Crema"};
        int[] colors={0,Color.WHITE,Color.rgb(238,238,238),Color.rgb(247,240,225)};
        for(int n=0;n<names.length;n++){
            final int idx=n;
            Button btn=button(names[n]);
            btn.setOnClickListener(v->{background=idx;status.setText("Fondo de salida: "+names[idx]);});
            backs.addView(btn,new LinearLayout.LayoutParams(0,-2,1));
        }
        page.addView(backs);
        Button shadowButton=button("ACTIVAR / DESACTIVAR SOMBRA SUAVE");
        shadowButton.setOnClickListener(v->{shadow=!shadow;status.setText("Sombra "+(shadow?"activada":"desactivada"));});
        page.addView(shadowButton);

        Button export=button("EXPORTAR PNG 1024 × 1024");
        export.setOnClickListener(v->exportPng());
        page.addView(export);
        status=bodyText();
        status.setText("Selecciona una fotografía para comenzar.");
        page.addView(status);
        TextView note=bodyText();
        note.setText("El borrado por color y pincel funciona localmente. No es todavía segmentación IA automática: revisa los bordes y el envase antes de usar la imagen en Shopify.");
        note.setTextSize(12);
        page.addView(note);
        ScrollView scroll=new ScrollView(this); scroll.addView(page); setContentView(scroll);
    }

    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);return l;}
    private TextView section(String s){TextView t=bodyText();t.setText(s);t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setTextColor(Color.BLACK);t.setTextSize(14);t.setPadding(0,13,0,4);return t;}
    private TextView bodyText(){TextView t=new TextView(this);t.setTextColor(Color.DKGRAY);t.setTextSize(13);t.setPadding(0,7,0,7);return t;}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(12);return b;}
    private void setMode(String m){mode=m;if(modeInfo!=null)modeInfo.setText(m.startsWith("A")?"Restauración: conservar envase, eliminar fondo y corregir fotografía.":"Escena: coloca el producto sobre un fondo de estudio. El envase original no se regenera.");}
    private void refreshPreview(){if(working!=null)preview.setImageBitmap(adjustedBitmap(working));}
    private void pushUndo(){if(working==null)return;undo.push(working.copy(Bitmap.Config.ARGB_8888,true));while(undo.size()>5)undo.removeLast().recycle();}
    private void undo(){if(undo.isEmpty()){status.setText("No hay cambios para deshacer.");return;}if(working!=null)working.recycle();working=undo.pop();refreshPreview();status.setText("Cambio deshecho.");}
    private void resetImage(){if(original==null)return;pushUndo();working=original.copy(Bitmap.Config.ARGB_8888,true);brightness=0;contrast=100;refreshPreview();status.setText("Imagen restaurada desde el original.");}
    private Bitmap adjustedBitmap(Bitmap src){Bitmap out=Bitmap.createBitmap(src.getWidth(),src.getHeight(),Bitmap.Config.ARGB_8888);Canvas c=new Canvas(out);float k=contrast/100f,t=127f*(1-k)+brightness*2.55f;float[] m={k,0,0,0,t,0,k,0,0,t,0,0,k,0,t,0,0,0,1,0};Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);p.setColorFilter(new android.graphics.ColorMatrixColorFilter(new android.graphics.ColorMatrix(m)));c.drawBitmap(src,0,0,p);return out;}
    private boolean handleImageTouch(MotionEvent e){
        if(working==null)return false;
        if(e.getAction()!=MotionEvent.ACTION_DOWN&&e.getAction()!=MotionEvent.ACTION_MOVE&&e.getAction()!=MotionEvent.ACTION_UP)return true;
        float scale=Math.min((float)preview.getWidth()/working.getWidth(),(float)preview.getHeight()/working.getHeight());
        float left=(preview.getWidth()-working.getWidth()*scale)/2f,top=(preview.getHeight()-working.getHeight()*scale)/2f;
        int x=(int)((e.getX()-left)/scale),y=(int)((e.getY()-top)/scale);
        if(e.getAction()==MotionEvent.ACTION_DOWN){pushUndo();}
        if(x<0||y<0||x>=working.getWidth()||y>=working.getHeight())return true;
        if(tool.equals("BACKGROUND")&&e.getAction()==MotionEvent.ACTION_UP){removeConnectedBackground(x,y);return true;}
        if(tool.equals("ERASE")||tool.equals("RESTORE")){if(e.getAction()!=MotionEvent.ACTION_UP)paintAt(x,y,scale,tool.equals("RESTORE"));}
        if(e.getAction()==MotionEvent.ACTION_UP){refreshPreview();status.setText(tool.equals("ERASE")?"Zona borrada.":"RESTORE".equals(tool)?"Zona recuperada.":"");}
        return true;
    }
    private void paintAt(int x,int y,float scale,boolean restore){
        Canvas c=new Canvas(working);float radius=Math.max(3f,brushSize/scale);
        if(restore){int l=Math.max(0,(int)(x-radius)),t=Math.max(0,(int)(y-radius)),r=Math.min(working.getWidth(),(int)(x+radius)),b=Math.min(working.getHeight(),(int)(y+radius));int w=r-l,h=b-t;if(w<=0||h<=0)return;int[] pix=new int[w*h];original.getPixels(pix,0,w,l,t,w,h);for(int yy=0;yy<h;yy++)for(int xx=0;xx<w;xx++){float dx=l+xx-x,dy=t+yy-y;if(dx*dx+dy*dy<=radius*radius)working.setPixel(l+xx,t+yy,pix[yy*w+xx]);}}
        else{Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));c.drawCircle(x,y,radius,p);}
    }
    private void removeConnectedBackground(int sx,int sy){
        pushUndo();int w=working.getWidth(),h=working.getHeight();int[] pix=new int[w*h];working.getPixels(pix,0,w,0,0,w,h);int seed=pix[sy*w+sx],sr=Color.red(seed),sg=Color.green(seed),sb=Color.blue(seed),limit=tolerance*tolerance*3;byte[] seen=new byte[pix.length];int[] q=new int[pix.length];int head=0,tail=0,start=sy*w+sx;q[tail++]=start;seen[start]=1;
        while(head<tail){int i=q[head++],col=pix[i],dr=Color.red(col)-sr,dg=Color.green(col)-sg,db=Color.blue(col)-sb;if(dr*dr+dg*dg+db*db<=limit){pix[i]=Color.TRANSPARENT;int xx=i%w,yy=i/w;if(xx>0&&seen[i-1]==0){seen[i-1]=1;q[tail++]=i-1;}if(xx+1<w&&seen[i+1]==0){seen[i+1]=1;q[tail++]=i+1;}if(yy>0&&seen[i-w]==0){seen[i-w]=1;q[tail++]=i-w;}if(yy+1<h&&seen[i+w]==0){seen[i+w]=1;q[tail++]=i+w;}}}
        working.setPixels(pix,0,w,0,0,w,h);refreshPreview();status.setText("Fondo conectado eliminado. Usa el pincel para corregir detalles.");
    }
    private void exportPng(){
        if(working==null){status.setText("Primero selecciona una fotografía.");return;}
        Bitmap adjusted=adjustedBitmap(working),out=Bitmap.createBitmap(1024,1024,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(out);
        if(background!=0){int color=background==1?Color.WHITE:background==2?Color.rgb(238,238,238):Color.rgb(247,240,225);c.drawColor(color);}
        float s=Math.min(768f/adjusted.getWidth(),768f/adjusted.getHeight()),w=adjusted.getWidth()*s,h=adjusted.getHeight()*s;RectF dst=new RectF((1024-w)/2,(1024-h)/2,(1024+w)/2,(1024+h)/2);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        if(shadow){Paint sp=new Paint(Paint.ANTI_ALIAS_FLAG);sp.setColor(Color.argb(90,0,0,0));sp.setShadowLayer(18,0,12,Color.argb(65,0,0,0));sp.setStyle(Paint.Style.FILL);c.drawOval(new RectF(dst.left+w*.12f,dst.bottom-8,dst.right-w*.12f,dst.bottom+20),sp);}
        c.drawBitmap(adjusted,null,dst,p);
        try{ContentValues v=new ContentValues();v.put(MediaStore.Images.Media.DISPLAY_NAME,"PD_"+System.currentTimeMillis()+".png");v.put(MediaStore.Images.Media.MIME_TYPE,"image/png");v.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/ImageStudioPD");Uri u=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);if(u==null)throw new Exception("No se pudo crear archivo");OutputStream os=getContentResolver().openOutputStream(u);if(os==null)throw new Exception("No se pudo abrir archivo");out.compress(Bitmap.CompressFormat.PNG,100,os);os.close();status.setText("PNG 1024 × 1024 guardado en Imágenes/ImageStudioPD.");}catch(Exception ex){status.setText("Error al exportar: "+ex.getMessage());}
        adjusted.recycle();out.recycle();
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);if(requestCode==PICK_IMAGE&&resultCode==RESULT_OK&&data!=null)try{
            Uri u=data.getData();InputStream in=getContentResolver().openInputStream(u);BitmapFactory.Options b=new BitmapFactory.Options();b.inJustDecodeBounds=true;BitmapFactory.decodeStream(in,null,b);if(in!=null)in.close();int sample=1;while(Math.max(b.outWidth/sample,b.outHeight/sample)>1400)sample*=2;BitmapFactory.Options o=new BitmapFactory.Options();o.inSampleSize=sample;in=getContentResolver().openInputStream(u);Bitmap loaded=BitmapFactory.decodeStream(in,null,o);if(in!=null)in.close();if(loaded==null)throw new Exception("Imagen no compatible");if(original!=null)original.recycle();if(working!=null)working.recycle();original=loaded.copy(Bitmap.Config.ARGB_8888,true);working=loaded.copy(Bitmap.Config.ARGB_8888,true);loaded.recycle();for(Bitmap bm:undo)bm.recycle();undo.clear();brightness=0;contrast=100;refreshPreview();status.setText("Imagen cargada. Selecciona una herramienta.");}catch(Exception ex){status.setText("No se pudo abrir: "+ex.getMessage());}
    }
}
