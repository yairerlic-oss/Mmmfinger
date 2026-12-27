package com.example.mmmfingers;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Java-only Canvas game. Gameplay input is handled only by this view. */
public class GameView extends View {
    public interface Listener { void onGameFinished(int score, int durationSeconds); }
    private enum State { READY, PLAYING, FINISHED }
    private static final class Alien {
        float x, y, angle, speed;
        final float radius, spin;
        Alien(float x,float y,float radius,float angle,float spin,float speed) {
            this.x=x; this.y=y; this.radius=radius; this.angle=angle; this.spin=spin; this.speed=speed;
        }
    }
    private final Listener listener;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Alien> aliens = new ArrayList<>();
    private final Random random = new Random();
    private final float density;
    private State state = State.READY;
    private Shader background;
    private float playerX, playerY;
    private long startedAt, lastFrameAt, lastSpawnAt;
    private int score, bestScore;
    private boolean callbackSent;

    private float dp(float v) { return v*density; }
    public GameView(Context context, Listener listener) {
        super(context);
        this.listener=listener;
        density=getResources().getDisplayMetrics().density;
        setFocusable(true);
        bestScore=context.getSharedPreferences("mmm_fingers",Context.MODE_PRIVATE).getInt("best_score",0);
        grid.setColor(0x183D6A91); grid.setStrokeWidth(dp(.7f));
        setLayerType(View.LAYER_TYPE_SOFTWARE,null);
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh) {
        playerX=w/2f; playerY=h*.58f;
        background=new RadialGradient(w*.5f,h*.46f,Math.max(w,h)*.78f,
            new int[]{0xFF202E49,0xFF111B30,0xFF090E19},new float[]{0f,.55f,1f},Shader.TileMode.CLAMP);
    }
    @Override protected void onDraw(Canvas c) {
        drawArena(c);
        long now=System.currentTimeMillis();
        if(state==State.PLAYING) {
            float dt=lastFrameAt==0?0:Math.min(50,now-lastFrameAt)/1000f;
            lastFrameAt=now; score=(int)((now-startedAt)/100L);
            updateAliens(dt,now);
        }
        drawAliens(c); drawPlayer(c,now/1000f); drawHud(c);
        if(state==State.READY) overlay(c,"MMM FINGERS","Hold your finger down","Move to dodge the hungry aliens","TOUCH TO START");
        else if(state==State.FINISHED) overlay(c,"GAME OVER","Score  "+score,"Best  "+bestScore,"TOUCH TO PLAY AGAIN");
        if(state==State.PLAYING) postInvalidateDelayed(16);
    }
    private void drawArena(Canvas c) {
        c.drawColor(0xFF090E19); p.setShader(background); c.drawRect(0,0,getWidth(),getHeight(),p); p.setShader(null);
        float step=dp(34);
        for(float x=0;x<=getWidth();x+=step)c.drawLine(x,0,x,getHeight(),grid);
        for(float y=0;y<=getHeight();y+=step)c.drawLine(0,y,getWidth(),y,grid);
        p.setShader(new RadialGradient(getWidth()/2f,getHeight()/2f,Math.max(getWidth(),getHeight())*.76f,
            new int[]{0x00000000,0x55000000},new float[]{.58f,1f},Shader.TileMode.CLAMP));
        c.drawRect(0,0,getWidth(),getHeight(),p); p.setShader(null);
    }
    private void updateAliens(float dt,long now) {
        long interval=(long)Math.max(380,1150-score*.333f);
        if(now-lastSpawnAt>=interval){spawnAlien();lastSpawnAt=now;}
        Iterator<Alien> it=aliens.iterator();
        while(it.hasNext()) {
            Alien a=it.next(); float dx=playerX-a.x,dy=playerY-a.y;
            float target=(float)Math.atan2(dy,dx);
            float delta=normalize(target-a.angle);
            a.angle+=delta*(1-(float)Math.exp(-2.8f*dt));
            a.x+=(float)Math.cos(a.angle)*a.speed*dt;
            a.y+=(float)Math.sin(a.angle)*a.speed*dt;
            a.angle+=a.spin*dt; a.speed=Math.min(dp(230),dp(65+score*.035f));
            float hx=a.x-playerX,hy=a.y-playerY,hit=a.radius+dp(9);
            if(hx*hx+hy*hy<hit*hit){finish();return;}
            if(a.x<-a.radius*2||a.x>getWidth()+a.radius*2||a.y<-a.radius*2||a.y>getHeight()+a.radius*2)it.remove();
        }
    }
    private void spawnAlien() {
        int edge=random.nextInt(4); float r=dp(13+random.nextInt(7)),m=r*1.8f,x,y;
        if(edge==0){x=random.nextFloat()*getWidth();y=-m;}
        else if(edge==1){x=getWidth()+m;y=random.nextFloat()*getHeight();}
        else if(edge==2){x=random.nextFloat()*getWidth();y=getHeight()+m;}
        else{x=-m;y=random.nextFloat()*getHeight();}
        aliens.add(new Alien(x,y,r,(float)Math.atan2(playerY-y,playerX-x),(random.nextFloat()-.5f)*1.1f,dp(65+score*.025f)));
    }
    private float normalize(float a){while(a>Math.PI)a-=2*(float)Math.PI;while(a< -Math.PI)a+=2*(float)Math.PI;return a;}
    private void drawAliens(Canvas c) {
        for(Alien a:aliens) {
            c.save(); c.rotate((float)Math.toDegrees(a.angle),a.x,a.y); float r=a.radius;
            p.setColor(0x44FF3158);p.setShadowLayer(dp(12),0,0,0xFFFF3158);c.drawCircle(a.x,a.y,r*1.28f,p);p.clearShadowLayer();
            Path path=new Path();
            for(int i=0;i<16;i++){float ang=(float)(i*Math.PI/8-Math.PI/2),rr=r*(i%2==0?1.18f:.82f);
                float x=a.x+(float)Math.cos(ang)*rr,y=a.y+(float)Math.sin(ang)*rr;
                if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}
            path.close();p.setColor(0xFFFF3858);p.setStyle(Paint.Style.FILL);c.drawPath(path,p);
            p.setColor(0xFFFF7180);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1.2f));c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF8D1838);c.drawCircle(a.x,a.y,r*.68f,p);
            p.setColor(0xFFFFE8E8);c.drawCircle(a.x-r*.25f,a.y-r*.12f,r*.13f,p);c.drawCircle(a.x+r*.25f,a.y-r*.12f,r*.13f,p);
            p.setColor(0xFF210D1A);c.drawCircle(a.x-r*.22f,a.y-r*.1f,r*.055f,p);c.drawCircle(a.x+r*.28f,a.y-r*.1f,r*.055f,p);
            c.restore();
        }
    }
    private void drawPlayer(Canvas c,float t) {
        float pulse=1+.08f*(float)Math.sin(t*4.2),r=dp(9)*pulse;
        p.setColor(0x2237F5E5);c.drawCircle(playerX,playerY,r*3.3f,p);
        p.setColor(0x5537F5E5);c.drawCircle(playerX,playerY,r*2.2f,p);
        p.setColor(0xFF20E6D2);p.setShadowLayer(dp(16),0,0,0xFF20E6D2);c.drawCircle(playerX,playerY,r,p);p.clearShadowLayer();
        p.setColor(0xFFE6FFFC);c.drawCircle(playerX-r*.22f,playerY-r*.25f,r*.27f,p);
        p.setColor(0x7737F5E5);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));c.drawCircle(playerX,playerY,r*1.75f,p);p.setStyle(Paint.Style.FILL);
    }
    private void drawHud(Canvas c) {
        p.setColor(0xFFEAF4FF);p.setTextAlign(Paint.Align.LEFT);p.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));p.setTextSize(dp(22));c.drawText("MMM FINGERS",dp(20),dp(38),p);
        p.setTextAlign(Paint.Align.RIGHT);p.setTextSize(dp(26));p.setColor(0xFF35E9D7);c.drawText(String.valueOf(score),getWidth()-dp(20),dp(39),p);
        p.setTextSize(dp(10));p.setColor(0xFF91A8C5);c.drawText("SCORE",getWidth()-dp(21),dp(54),p);p.setTextAlign(Paint.Align.LEFT);
    }
    private void overlay(Canvas c,String title,String l1,String l2,String action) {
        p.setColor(0x99070D18);c.drawRect(0,0,getWidth(),getHeight(),p);
        float cx=getWidth()/2f,cy=getHeight()*.48f;RectF box=new RectF(dp(24),cy-dp(112),getWidth()-dp(24),cy+dp(112));
        p.setColor(0xEE101D32);c.drawRoundRect(box,dp(22),dp(22),p);
        p.setColor(0xFF2B4964);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));c.drawRoundRect(box,dp(22),dp(22),p);p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);p.setTypeface(android.graphics.Typeface.create("sans-serif-black",0));p.setTextSize(dp(27));p.setColor(0xFF35E9D7);c.drawText(title,cx,cy-dp(48),p);
        p.setTypeface(android.graphics.Typeface.DEFAULT);p.setTextSize(dp(15));p.setColor(0xFFEAF4FF);c.drawText(l1,cx,cy-dp(9),p);
        p.setTextSize(dp(13));p.setColor(0xFF9DB1CA);c.drawText(l2,cx,cy+dp(19),p);
        p.setColor(0xFF173F4B);c.drawRoundRect(new RectF(dp(48),cy+dp(45),getWidth()-dp(48),cy+dp(87)),dp(12),dp(12),p);
        p.setTextSize(dp(13));p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);p.setColor(0xFF5CFFF0);c.drawText(action,cx,cy+dp(71),p);p.setTextAlign(Paint.Align.LEFT);
    }
    private void start(float x,float y) {
        playerX=clamp(x,dp(14),getWidth()-dp(14));playerY=clamp(y,dp(70),getHeight()-dp(14));
        aliens.clear();score=0;startedAt=System.currentTimeMillis();lastFrameAt=startedAt;lastSpawnAt=startedAt;state=State.PLAYING;invalidate();
    }
    private float clamp(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
    private void finish() {
        if(state!=State.PLAYING)return;state=State.FINISHED;
        int duration=(int)((System.currentTimeMillis()-startedAt)/1000L);score=duration*10;
        if(score>bestScore){bestScore=score;getContext().getSharedPreferences("mmm_fingers",0).edit().putInt("best_score",bestScore).apply();}
        invalidate();if(!callbackSent){callbackSent=true;post(()->listener.onGameFinished(score,duration));}
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        switch(e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if(state==State.PLAYING){playerX=e.getX();playerY=e.getY();}
                else if(state==State.READY){callbackSent=false;start(e.getX(),e.getY());}
                invalidate();return true;
            case MotionEvent.ACTION_MOVE:
                if(state==State.PLAYING){playerX=clamp(e.getX(),dp(10),getWidth()-dp(10));playerY=clamp(e.getY(),dp(64),getHeight()-dp(10));invalidate();}
                return true;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: if(state==State.PLAYING)finish();return true;
            default:return true;
        }
    }
}