package com.ecora.downloader;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;

/** Lightweight, standalone glass material. No page capture, network operation, or render loop.
 * API 33+ optionally uses a small analytic AGSL shader; the same shape has a gradient fallback.
 * Optional tiny, settled in-memory backdrop sample provides soft color diffusion, not physical refraction.
 */
final class GlassDrawable extends Drawable {
    private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG), rim=new Paint(Paint.ANTI_ALIAS_FLAG), frosted=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private Bitmap backdrop;
    private final Path bubble=new Path(),bubbleEdge=new Path();
    private float pointerX, pointerHeight;
    private boolean pointerTop;
    private final RectF area=new RectF(), edge=new RectF();
    private final float radius, density;
    private final boolean dark, advanced, selected;
    private int tint, alpha=255;
    private Shader analytic;
    private boolean shaderFailed;
    GlassDrawable(int tint,float radius,float density,boolean dark,boolean advanced,boolean selected){
        this.tint=tint;this.radius=radius;this.density=density;this.dark=dark;this.advanced=advanced;this.selected=selected;
        rim.setStyle(Paint.Style.STROKE);
    }
    void updateTint(int color){
        if(tint==color)return;tint=color;updateShaders();invalidateSelf();
    }
    void setBackdrop(Bitmap value){
        if(backdrop==value)return;
        backdrop=value;updateBackdrop();invalidateSelf();
    }
    /** Extend the same material and rim into one continuous speech-bubble shape. */
    void setPointer(float x,float height){
        setPointer(x,height,false);
    }
    void setTopPointer(float x,float height){setPointer(x,height,true);}
    private void setPointer(float x,float height,boolean top){
        if(pointerX==x&&pointerHeight==height&&pointerTop==top)return;
        pointerTop=top;pointerX=x;pointerHeight=Math.max(0,height);updateShaders();invalidateSelf();
    }
    private void shape(Path path,RectF rect,float corner,float inset){
        path.reset();
        float l=rect.left,t=rect.top,r=rect.right,b=rect.bottom;
        float h=Math.max(0,pointerHeight-inset);
        float body=b-h;
        float cr=Math.min(corner,Math.min((r-l)/2,(body-t)/2));
        cr=Math.max(0,cr);
        float tip=Math.max(l+inset,Math.min(r-inset,pointerX+area.left));
        float half=Math.min(density*7f,Math.max(0,(r-l-2*cr)/2));
        float base=Math.max(l+cr+half,Math.min(r-cr-half,tip));
        path.moveTo(l+cr,t);path.lineTo(r-cr,t);path.arcTo(r-2*cr,t,r,t+2*cr,-90,90,false);
        path.lineTo(r,body-cr);path.arcTo(r-2*cr,body-2*cr,r,body,0,90,false);
        if(h>0&&half>0){
            path.lineTo(base+half,body);path.lineTo(tip+inset*.3f,b-inset*.2f);
            path.lineTo(base-half,body);
        }
        path.lineTo(l+cr,body);path.arcTo(l,body-2*cr,l+2*cr,body,90,90,false);
        path.lineTo(l,t+cr);path.arcTo(l,t,l+2*cr,t+2*cr,180,90,false);path.close();
        if(pointerTop){Matrix mirror=new Matrix();mirror.setScale(1,-1,rect.centerX(),rect.centerY());path.transform(mirror);}
    }
    private void updateBackdrop(){
        if(backdrop==null||area.isEmpty()){frosted.setShader(null);return;}
        BitmapShader shader=new BitmapShader(backdrop,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        Matrix m=new Matrix();m.setScale(area.width()/backdrop.getWidth(),area.height()/backdrop.getHeight());m.postTranslate(area.left,area.top);shader.setLocalMatrix(m);frosted.setShader(shader);
    }
    @Override protected void onBoundsChange(Rect b){
        super.onBoundsChange(b);area.set(b);edge.set(b);float inset=Math.max(.5f,density*.55f);
        edge.inset(inset,inset);updateShaders();updateBackdrop();
    }
    private float corner(){return Math.max(0,Math.min(radius,Math.min(area.width(),area.height()-pointerHeight)/2f));}
    private void updateShaders(){
        if(area.width()<=0||area.height()<=0)return;
        // Clear, lightly tinted material: no broad white fill, no luminous outline.
        int top=LiquidPalette.mix(tint,Color.WHITE,dark?.045f:.08f);
        int bottom=LiquidPalette.mix(tint,Color.BLACK,dark?.08f:.035f);
        int a=Color.alpha(tint);
        fill.setShader(new LinearGradient(area.left,area.top,area.right,area.bottom,
                new int[]{LiquidPalette.withAlpha(top,a),tint,LiquidPalette.withAlpha(bottom,a)},
                new float[]{0,.52f,1},Shader.TileMode.CLAMP));
        int[] edges=dark?
                new int[]{0x42ffffff,0x16ffffff,0x10ffffff,selected?0x45ffffff:0x29ffffff}:
                new int[]{0x79ffffff,0x21000000,0x10000000,selected?0x49000000:0x2c000000};
        rim.setShader(new LinearGradient(area.left,area.top,area.right,area.bottom,edges,
                new float[]{0,.28f,.73f,1},Shader.TileMode.CLAMP));
        rim.setStrokeWidth(Math.max(.75f,density*(selected?.8f:.65f)));
        if(pointerHeight>0){
            shape(bubble,area,corner(),0);
            shape(bubbleEdge,edge,Math.max(0,corner()-density*.55f),density*.55f);
        }
        if(advanced&&Build.VERSION.SDK_INT>=33&&!shaderFailed){
            try{
                if(analytic==null)analytic=Api33.create();
                Api33.configure(analytic,area,corner(),tint,dark);
            }catch(RuntimeException|LinkageError failure){analytic=null;shaderFailed=true;}
        }
    }
    @Override public void draw(Canvas canvas){
        if(area.width()<=0||area.height()<=0)return;
        Shader fallback=fill.getShader();
        if(analytic!=null&&canvas.isHardwareAccelerated())fill.setShader(analytic);
        if(backdrop!=null&&frosted.getShader()!=null){frosted.setAlpha(Math.round(alpha*.56f));if(pointerHeight>0)canvas.drawPath(bubble,frosted);else canvas.drawRoundRect(area,corner(),corner(),frosted);}
        fill.setAlpha(alpha);rim.setAlpha(alpha);
        if(pointerHeight>0)canvas.drawPath(bubble,fill);else canvas.drawRoundRect(area,corner(),corner(),fill);
        fill.setShader(fallback);
        if(edge.width()>0&&edge.height()>0){
            if(pointerHeight>0)canvas.drawPath(bubbleEdge,rim);
            else canvas.drawRoundRect(edge,Math.max(0,corner()-density*.55f),Math.max(0,corner()-density*.55f),rim);
        }
    }
    @Override public void getOutline(Outline outline){if(!getBounds().isEmpty()){
        Rect b=new Rect(getBounds());if(pointerTop)b.top+=Math.round(pointerHeight);else b.bottom-=Math.round(pointerHeight);
        if(!b.isEmpty()){outline.setRoundRect(b,corner());outline.setAlpha(.28f);}
    }}
    @Override public void setAlpha(int a){alpha=a;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){fill.setColorFilter(filter);rim.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    private static final class Api33 {
        private static final String PROGRAM=
            "uniform float2 origin; uniform float2 extent; uniform float radius; uniform float dark;"+
            "layout(color) uniform half4 base;"+
            "half4 main(float2 xy){"+
            "float2 p=(xy-origin); float2 uv=p/extent;"+
            "float2 q=abs(p-extent*.5)-(extent*.5-radius);"+
            "float sd=length(max(q,float2(0)))+min(max(q.x,q.y),0.0)-radius;"+
            "float edgeGlow=exp(-abs(sd)/max(1.0,radius*.07));"+
            "float band=(uv.x+uv.y*.68-.43)*3.8; float diagonal=exp(-band*band);"+
            "float upper=pow(max(0.0,1.0-uv.y),3.0);"+
            "float sheen=min(.095,(upper*.045+edgeGlow*.04+diagonal*.012)*(1.0-dark*.3));"+
            "half3 rgb=mix(base.rgb,half3(1.0),half(sheen));"+
            "return half4(rgb*base.a,base.a);}";
        static Shader create(){return new RuntimeShader(PROGRAM);}
        static void configure(Shader shader,RectF bounds,float radius,int tint,boolean dark){
            RuntimeShader s=(RuntimeShader)shader;
            s.setFloatUniform("origin",bounds.left,bounds.top);
            s.setFloatUniform("extent",bounds.width(),bounds.height());
            s.setFloatUniform("radius",radius);
            s.setFloatUniform("dark",dark?1f:0f);
            s.setColorUniform("base",tint);
        }
    }
}
