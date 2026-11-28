package com.ecora.downloader;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.hardware.Camera;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Offline QR capture; camera frames never leave this activity or enter the WebView. */
@SuppressWarnings("deprecation")
public final class VrQrActivity extends Activity implements SurfaceHolder.Callback {
    private static final int CAMERA=71, IMAGE=72;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicBoolean processing=new AtomicBoolean();
    private Camera camera;
    private SurfaceView preview;
    private TextView status;
    private boolean resumed,surfaceReady,done;
    private long lastFrame;
    private int generation;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);getWindow().getDecorView().setSystemUiVisibility(0);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.BLACK);
        TextView header=new TextView(this);header.setText("Brillen-QR-Code");header.setTextSize(23);header.setTextColor(Color.WHITE);header.setPadding(18,18,18,12);root.addView(header);
        FrameLayout frame=new FrameLayout(this);preview=new SurfaceView(this);frame.addView(preview,new FrameLayout.LayoutParams(-1,-1));preview.getHolder().addCallback(this);root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
        status=new TextView(this);status.setTextColor(Color.WHITE);status.setTextSize(16);status.setGravity(Gravity.CENTER);status.setPadding(20,14,20,14);status.setText("Cardboard-QR-Code vor die Kamera halten");root.addView(status);
        LinearLayout controls=new LinearLayout(this);Button image=new Button(this);image.setText("Bild auswählen");image.setOnClickListener(v->selectImage());controls.addView(image,new LinearLayout.LayoutParams(0,-2,1));Button cancel=new Button(this);cancel.setText("Abbrechen");cancel.setOnClickListener(v->finish());controls.addView(cancel,new LinearLayout.LayoutParams(0,-2,1));root.addView(controls);setContentView(root);
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.CAMERA},CAMERA);
    }
    @Override protected void onResume(){super.onResume();resumed=true;open();}
    @Override protected void onPause(){resumed=false;generation++;close();super.onPause();}
    @Override protected void onDestroy(){done=true;close();worker.shutdownNow();super.onDestroy();}
    @Override public void surfaceCreated(SurfaceHolder holder){surfaceReady=true;open();}
    @Override public void surfaceChanged(SurfaceHolder holder,int type,int width,int height){}
    @Override public void surfaceDestroyed(SurfaceHolder holder){surfaceReady=false;generation++;close();}
    @Override public void onRequestPermissionsResult(int request,String[] p,int[] result){
        super.onRequestPermissionsResult(request,p,result);if(request==CAMERA){if(result.length>0&&result[0]==PackageManager.PERMISSION_GRANTED)open();else status.setText("Keine Kamerafreigabe. QR-Bild auswählen oder Profil-Link einfügen.");}
    }
    private void open(){
        if(!surfaceReady||!resumed||done||camera!=null||checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)return;
        try{
            int id=-1;Camera.CameraInfo info=new Camera.CameraInfo();for(int i=0;i<Camera.getNumberOfCameras();i++){Camera.getCameraInfo(i,info);if(info.facing==Camera.CameraInfo.CAMERA_FACING_BACK){id=i;break;}}
            if(id<0)throw new IllegalStateException();Camera.getCameraInfo(id,info);camera=Camera.open(id);Camera.Parameters p=camera.getParameters();
            Camera.Size best=null;for(Camera.Size sz:p.getSupportedPreviewSizes()){if(best==null||Math.abs(sz.width-1280)+Math.abs(sz.height-720)<Math.abs(best.width-1280)+Math.abs(best.height-720))best=sz;}
            if(best!=null)p.setPreviewSize(best.width,best.height);if(p.getSupportedFocusModes()!=null&&p.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            p.setPreviewFormat(android.graphics.ImageFormat.NV21);camera.setParameters(p);Camera.Size size=camera.getParameters().getPreviewSize();final int w=size.width,h=size.height;
            int degrees=getWindowManager().getDefaultDisplay().getRotation()*90;camera.setDisplayOrientation((info.orientation-degrees+360)%360);
            camera.setPreviewDisplay(preview.getHolder());camera.setPreviewCallback((data,c)->{
                long now=SystemClock.uptimeMillis();if(data==null||data.length<w*h||now-lastFrame<300||done||!processing.compareAndSet(false,true))return;
                lastFrame=now;int seq=generation;byte[] luminance=java.util.Arrays.copyOf(data,w*h);
                try{worker.execute(()->{try{String value=decode(new PlanarYUVLuminanceSource(luminance,w,h,0,0,w,h,false));if(value!=null)runOnUiThread(()->{if(seq==generation&&resumed)finishScan(value);});}finally{processing.set(false);}});}catch(RuntimeException e){processing.set(false);}
            });camera.startPreview();status.setText("QR-Code ruhig vor die Kamera halten");
        }catch(Exception e){close();status.setText("Kamera nicht verfügbar. QR-Bild auswählen oder Link einfügen.");}
    }
    private void close(){if(camera!=null){try{camera.setPreviewCallback(null);camera.stopPreview();}catch(RuntimeException ignored){}try{camera.release();}catch(RuntimeException ignored){}camera=null;}}
    private static String decode(LuminanceSource source){
        QRCodeReader reader=new QRCodeReader();
        try{java.util.Map<DecodeHintType,Object> hints=new java.util.EnumMap<>(DecodeHintType.class);hints.put(DecodeHintType.TRY_HARDER,Boolean.TRUE);
            return reader.decode(new BinaryBitmap(new HybridBinarizer(source)),hints).getText();
        }catch(ReaderException|RuntimeException e){return null;}
    }
    private void finishScan(String result){if(done||result==null)return;done=true;close();setResult(RESULT_OK,new Intent().putExtra("qr",result.length()>8192?"":result));finish();}
    private void selectImage(){
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),IMAGE);}
        catch(RuntimeException e){status.setText("Bildwähler nicht verfügbar.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request!=IMAGE||result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();if(!"content".equals(uri.getScheme()))return;status.setText("QR-Code im Bild wird gelesen …");
        try{worker.execute(()->{String value=null;Bitmap b=null;try{
            BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
            if(o.outWidth<=0||o.outHeight<=0)throw new IllegalArgumentException();o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1800)o.inSampleSize*=2;o.inJustDecodeBounds=false;
            try(InputStream in=getContentResolver().openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,o);}
            if(b!=null){int w=b.getWidth(),h=b.getHeight();int[] px=new int[w*h];b.getPixels(px,0,w,0,0,w,h);value=decode(new RGBLuminanceSource(w,h,px));}
        }catch(Exception ignored){}finally{if(b!=null)b.recycle();}final String text=value;runOnUiThread(()->{if(done||isFinishing())return;if(text!=null)finishScan(text);else status.setText("Kein QR-Code im Bild erkannt.");});});}catch(RuntimeException ignored){}
    }
}
