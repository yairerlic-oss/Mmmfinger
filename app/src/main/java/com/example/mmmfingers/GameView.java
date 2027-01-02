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

/** MM CHICKEN: top-down chicken, bulls and tigers. */
public class GameView extends View {
    public interface Listener { void onGameFinished(int score, int durationSeconds); }
    private enum State { READY, PLAYING, FINISHED }
    private enum EnemyType { BULL, TIGER }

    private static final class Enemy {
        float x, y, vx, vy, angle, speed;
        final float radius;
        final EnemyType type;
        final long bornAt;
        Enemy(float x, float y, float angle, float speed, EnemyType type, long bornAt) {
            this.x=x; this.y=y; this.angle=angle; this.speed=speed;
            this.vx=(float)Math.cos(angle)*speed; this.vy=(float)Math.sin(angle)*speed;
            this.type=type; this.bornAt=bornAt; this.radius=type==EnemyType.BULL?22f:22f;
        }
    }
    private static final class Decoration {
        float x,y,size,rotation;
        int kind;
        Decoration(float x,float y,float size,float rotation,int kind) {
            this.x=x;this.y=y;this.size=size;this.rotation=rotation;this.kind=kind;
        }
    }

    private final Listener listener;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detail = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Decoration> decorations = new ArrayList<>();
    private final Random random = new Random();
    private final float density;
    private State state = State.READY;
    private float playerX, playerY, playerAngle = -(float)Math.PI/2;
    private float lastTouchX, lastTouchY;
    private boolean fingerDown;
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
        setLayerType(View.LAYER_TYPE_SOFTWARE,null);
    }

    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh) {
        playerX=w/2f; playerY=h*.72f;
        decorations.clear();
        int count=Math.max(35,(int)(w*h/6500f));
        for(int i=0;i<count;i++) decorations.add(new Decoration(
            random.nextFloat()*w,random.nextFloat()*h,dp(5+random.nextFloat()*17),
            random.nextFloat()*(float)Math.PI*2,random.nextInt(4)));
    }

    @Override protected void onDraw(Canvas c) {
        drawBackground(c);
        long now=System.currentTimeMillis();
        if(state==State.PLAYING) {
            float dt=lastFrameAt==0?0:Math.min(50,now-lastFrameAt)/1000f;
            lastFrameAt=now;
            score=(int)((now-startedAt)/100L);
            updateEnemies(dt,now);
        }
        drawEnemies(c,now);
        drawChicken(c,now/1000f);
        drawHud(c);
        if(state==State.READY) overlay(c,"MM CHICKEN","Dodge the bulls and tigers","Drag to move. Survive as long as you can","TOUCH TO START");
        else if(state==State.FINISHED) overlay(c,"GAME OVER","Score  "+score,"Best  "+bestScore,"TOUCH TO PLAY AGAIN");
        if(state==State.PLAYING) postInvalidateDelayed(16);
    }

    private void drawBackground(Canvas c) {
        c.drawColor(0xFF315D39);
        p.setShader(new RadialGradient(getWidth()*.32f,getHeight()*.22f,Math.max(getWidth(),getHeight())*1.05f,
            new int[]{0xFF71995A,0xFF477B46,0xFF254E35},new float[]{0f,.52f,1f},Shader.TileMode.CLAMP));
        c.drawRect(0,0,getWidth(),getHeight(),p);p.setShader(null);
        p.setColor(0x1AD4E8A9);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1.2f));
        for(int i=0;i<6;i++) {
            RectF oval=new RectF(getWidth()*(.5f-.17f-i*.06f),getHeight()*(.52f-.13f-i*.055f),
                getWidth()*(.5f+.17f+i*.06f),getHeight()*(.52f+.13f+i*.055f));
            c.drawOval(oval,p);
        }
        p.setStyle(Paint.Style.FILL);
        for(Decoration d:decorations) {
            c.save();c.translate(d.x,d.y);c.rotate((float)Math.toDegrees(d.rotation));
            float s=d.size;
            if(d.kind==0) {
                p.setColor(0xFF2C633B);c.drawOval(-s,-s*.35f,s,s*.35f,p);
                p.setColor(0xFF397846);c.drawOval(-s*.25f,-s*.75f,s*.8f,-s*.1f,p);
                c.drawOval(-s*.8f,s*.05f,s*.15f,s*.6f,p);
            } else if(d.kind==1) {
                p.setColor(0xFF8AA95E);c.drawOval(-s*.65f,-s*.3f,s*.65f,s*.3f,p);
                p.setColor(0xFFA6B66C);c.drawOval(s*.1f,-s*.6f,s*.8f,s*.05f,p);
            } else if(d.kind==2) {
                p.setColor(0x66D2D18C);c.drawCircle(0,0,s*.22f,p);
                c.drawCircle(s*.55f,s*.3f,s*.16f,p);
            } else {
                p.setColor(0xFF8CAB64);p.setStrokeWidth(dp(1.7f));
                Path leaf=new Path();leaf.moveTo(0,s*.5f);leaf.quadTo(-s*.5f,-s*.2f,-s*.25f,-s*.65f);
                leaf.moveTo(0,s*.5f);leaf.quadTo(s*.5f,-s*.15f,s*.55f,-s*.55f);c.drawPath(leaf,p);
            }
            c.restore();
        }
        p.setShader(new RadialGradient(getWidth()/2f,getHeight()/2f,Math.max(getWidth(),getHeight())*.8f,
            new int[]{0x00000000,0x330D2716},new float[]{.55f,1f},Shader.TileMode.CLAMP));
        c.drawRect(0,0,getWidth(),getHeight(),p);p.setShader(null);
    }

    private void updateEnemies(float dt,long now) {
        long elapsed=now-startedAt;
        long interval=(long)Math.max(420,720-score*.12f);
        if(now-lastSpawnAt>=interval){spawnEnemy(now);lastSpawnAt=now;}
        Iterator<Enemy> it=enemies.iterator();
        while(it.hasNext()) {
            Enemy e=it.next();
            if(e.type==EnemyType.TIGER && now-e.bornAt<6500) {
                float target=(float)Math.atan2(playerY-e.y,playerX-e.x);
                float delta=normalize(target-e.angle);
                e.angle+=delta*(1-(float)Math.exp(-2.0f*dt));
                e.vx=(float)Math.cos(e.angle)*e.speed;
                e.vy=(float)Math.sin(e.angle)*e.speed;
            }
            // Bulls travel straight. Tigers stop homing after 6.5 seconds and keep their heading.
            e.x+=e.vx*dt;e.y+=e.vy*dt;
            if(e.type==EnemyType.TIGER && now-e.bornAt<6500) e.angle=(float)Math.atan2(e.vy,e.vx);
            float dx=e.x-playerX,dy=e.y-playerY,hit=dp(27);
            if(dx*dx+dy*dy<hit*hit){finish();return;}
            float margin=dp(65);
            if(e.x<-margin||e.x>getWidth()+margin||e.y<-margin||e.y>getHeight()+margin)it.remove();
        }
    }

    private void spawnEnemy(long now) {
        int edge=random.nextInt(4);float margin=dp(30),x,y;
        if(edge==0){x=random.nextFloat()*getWidth();y=-margin;}
        else if(edge==1){x=getWidth()+margin;y=random.nextFloat()*getHeight();}
        else if(edge==2){x=random.nextFloat()*getWidth();y=getHeight()+margin;}
        else{x=-margin;y=random.nextFloat()*getHeight();}
        EnemyType type=random.nextFloat()<.28f?EnemyType.TIGER:EnemyType.BULL;
        float angle=(float)Math.atan2(playerY-y,playerX-x);
        float speed=dp(105+random.nextFloat()*40);
        enemies.add(new Enemy(x,y,angle,speed,type,now));
    }
    private float normalize(float a) {
        while(a>Math.PI)a-=2*(float)Math.PI;
        while(a< -Math.PI)a+=2*(float)Math.PI;
        return a;
    }

    private void drawEnemies(Canvas c,long now) {
        for(Enemy e:enemies) {
            c.save();c.rotate((float)Math.toDegrees(e.angle),e.x,e.y);
            if(e.type==EnemyType.BULL)drawBull(c,e.x,e.y);
            else drawTiger(c,e.x,e.y);
            c.restore();
        }
    }

    private void drawBull(Canvas c,float x,float y) {
        float r=dp(22);
        p.setColor(0x55152B1B);c.drawOval(x-r,y+r*.55f,x+r,y+r*1.05f,p);
        p.setColor(0xFFFF594B);p.setShadowLayer(dp(11),0,dp(4),0x994C1714);c.drawCircle(x,y,r,p);p.clearShadowLayer();
        p.setShader(new RadialGradient(x-dp(8),y-dp(10),dp(34),
            new int[]{0xFFFF897A,0xFFE4483E,0xFF8D211E},null,Shader.TileMode.CLAMP));
        c.drawCircle(x,y,r,p);p.setShader(null);
        // Paired ivory horns, mirrored around the bull's face.
        p.setColor(0xFFF4E8CC);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(6));p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        Path horns=new Path();
        horns.moveTo(x-dp(3),y-dp(16));horns.cubicTo(x-dp(2),y-dp(29),x+dp(12),y-dp(33),x+dp(16),y-dp(24));
        horns.quadTo(x+dp(19),y-dp(19),x+dp(13),y-dp(17));
        horns.moveTo(x-dp(3),y+dp(16));horns.cubicTo(x-dp(2),y+dp(29),x+dp(12),y+dp(33),x+dp(16),y+dp(24));
        horns.quadTo(x+dp(19),y+dp(19),x+dp(13),y+dp(17));c.drawPath(horns,p);p.setStyle(Paint.Style.FILL);
        // Eyes with angled brows.
        p.setColor(0xFFFFF0DF);c.drawCircle(x+dp(8),y-dp(8),dp(6),p);c.drawCircle(x+dp(8),y+dp(8),dp(6),p);
        p.setColor(0xFF241916);c.drawCircle(x+dp(10),y-dp(8),dp(2.5f),p);c.drawCircle(x+dp(10),y+dp(8),dp(2.5f),p);
        p.setColor(0xFF54201D);p.setStrokeWidth(dp(3.5f));p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(x+dp(2),y-dp(15),x+dp(13),y-dp(12),p);c.drawLine(x+dp(2),y+dp(15),x+dp(13),y+dp(12),p);
        // Muzzle.
        p.setShader(new RadialGradient(x+dp(17),y-dp(4),dp(14),
            new int[]{0xFFFFC7B1,0xFFA9433B},null,Shader.TileMode.CLAMP));
        c.drawOval(x+dp(10),y-dp(11),x+dp(28),y+dp(13),p);p.setShader(null);
        p.setColor(0xFF702D2B);c.drawCircle(x+dp(20),y-dp(4),dp(1.7f),p);c.drawCircle(x+dp(20),y+dp(6),dp(1.7f),p);
        // Nose ring centered at the bottom of the muzzle.
        p.setColor(0xFFF5D77E);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2.4f));
        c.drawArc(x+dp(14),y+dp(3),x+dp(25),y+dp(14),8,164,false,p);p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFF0B4);c.drawCircle(x+dp(14),y+dp(8),dp(1.5f),p);c.drawCircle(x+dp(25),y+dp(8),dp(1.5f),p);
    }

    private void drawTiger(Canvas c,float x,float y) {
        float r=dp(22);
        p.setColor(0x5519321E);c.drawOval(x-r,y+r*.55f,x+r,y+r*1.05f,p);
        p.setColor(0xFFEF962F);p.setShadowLayer(dp(10),0,dp(4),0x99573016);c.drawCircle(x,y,r,p);p.clearShadowLayer();
        p.setShader(new RadialGradient(x-dp(8),y-dp(11),dp(32),
            new int[]{0xFFFFD078,0xFFEF962F,0xFFA95320},null,Shader.TileMode.CLAMP));
        c.drawCircle(x,y,r,p);p.setShader(null);
        // Rounded ears and inner ear.
        p.setColor(0xFFC66B27);c.drawCircle(x-dp(15),y-dp(15),dp(9),p);c.drawCircle(x-dp(15),y+dp(15),dp(9),p);
        p.setColor(0xFFF4BD82);c.drawCircle(x-dp(15),y-dp(15),dp(5),p);c.drawCircle(x-dp(15),y+dp(15),dp(5),p);
        // Stripes.
        p.setColor(0xFF65351F);p.setStrokeWidth(dp(3.5f));p.setStrokeCap(Paint.Cap.ROUND);
        for(int i=-1;i<=1;i++) {
            float sx=x+dp(i*7);
            c.drawLine(sx-dp(2),y-dp(20),sx+dp(3),y-dp(9),p);
            c.drawLine(sx-dp(2),y+dp(20),sx+dp(3),y+dp(9),p);
        }
        p.setColor(0xFFFFF1DC);c.drawCircle(x+dp(8),y-dp(8),dp(6),p);c.drawCircle(x+dp(8),y+dp(8),dp(6),p);
        p.setColor(0xFF282019);c.drawCircle(x+dp(10),y-dp(8),dp(2.5f),p);c.drawCircle(x+dp(10),y+dp(8),dp(2.5f),p);
        p.setColor(0xFFE7BD94);c.drawOval(x+dp(12),y-dp(9),x+dp(25),y+dp(9),p);
        p.setColor(0xFF583325);c.drawCircle(x+dp(20),y,dp(3),p);
    }

    private void drawChicken(Canvas c,float t) {
        float pulse=1+.025f*(float)Math.sin(t*4.2f),r=dp(17)*pulse;
        c.save();c.rotate((float)Math.toDegrees(playerAngle)+(float)90,playerX,playerY);
        p.setColor(0x55183A2B);c.drawOval(playerX-r,playerY+r*.65f,playerX+r,playerY+r*1.25f,p);
        p.setShader(new RadialGradient(playerX-dp(7),playerY-dp(9),dp(28),
            new int[]{0xFFFFFEF0,0xFFF0DFB7,0xFFBDA77E},null,Shader.TileMode.CLAMP));
        c.drawOval(playerX-r,playerY-r*1.22f,playerX+r,playerY+r*1.22f,p);p.setShader(null);
        // Blue collision ring.
        p.setColor(0xFF42BFFF);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(3.5f));p.setShadowLayer(dp(7),0,0,0xFF1C9FFF);
        c.drawCircle(playerX,playerY,dp(24),p);p.clearShadowLayer();p.setStyle(Paint.Style.FILL);
        // Tail feathers.
        p.setColor(0xFFE6C58C);c.drawOval(playerX-dp(11),playerY+dp(12),playerX-dp(3),playerY+dp(27),p);
        c.drawOval(playerX-dp(4),playerY+dp(14),playerX+dp(4),playerY+dp(29),p);
        c.drawOval(playerX+dp(3),playerY+dp(12),playerX+dp(11),playerY+dp(27),p);
        // Wings.
        p.setColor(0xFFD6C39E);c.drawOval(playerX-dp(19),playerY-dp(7),playerX-dp(9),playerY+dp(12),p);
        c.drawOval(playerX+dp(9),playerY-dp(7),playerX+dp(19),playerY+dp(12),p);
        // Eyes, comb and beak.
        p.setColor(0xFF25251D);c.drawCircle(playerX-dp(6),playerY-dp(7),dp(2.4f),p);c.drawCircle(playerX+dp(6),playerY-dp(7),dp(2.4f),p);
        p.setColor(0xFFE6A22E);Path comb=new Path();comb.moveTo(playerX-dp(5),playerY-dp(16));
        comb.quadTo(playerX-dp(12),playerY-dp(27),playerX-dp(3),playerY-dp(23));
        comb.quadTo(playerX+dp(1),playerY-dp(30),playerX+dp(5),playerY-dp(16));comb.close();c.drawPath(comb,p);
        p.setColor(0xFFE8A52C);Path beak=new Path();beak.moveTo(playerX-dp(5),playerY-dp(15));
        beak.lineTo(playerX+dp(5),playerY-dp(15));beak.lineTo(playerX,playerY-dp(25));beak.close();c.drawPath(beak,p);
        p.setColor(0xFFD96E4C);c.drawOval(playerX-dp(4),playerY-dp(17),playerX+dp(4),playerY-dp(13),p);
        c.restore();
    }

    private void drawHud(Canvas c) {
        p.setColor(0xFFF5F6E8);p.setTextAlign(Paint.Align.LEFT);
        p.setTypeface(android.graphics.Typeface.create("sans-serif-black",0));p.setTextSize(dp(20));
        c.drawText("MM CHICKEN",dp(18),dp(34),p);
        p.setTextAlign(Paint.Align.RIGHT);p.setTextSize(dp(24));p.setColor(0xFFFFE77A);
        c.drawText(String.valueOf(score),getWidth()-dp(18),dp(35),p);
        p.setTextSize(dp(9));p.setColor(0xFFDDE9D2);c.drawText("SCORE",getWidth()-dp(19),dp(49),p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void overlay(Canvas c,String title,String l1,String l2,String action) {
        p.setColor(0x990D2114);c.drawRect(0,0,getWidth(),getHeight(),p);
        float cx=getWidth()/2f,cy=getHeight()*.48f;
        RectF box=new RectF(dp(24),cy-dp(112),getWidth()-dp(24),cy+dp(112));
        p.setShader(new android.graphics.LinearGradient(box.left,box.top,box.right,box.bottom,
            new int[]{0xEE315D3B,0xEE173B29},null,Shader.TileMode.CLAMP));
        c.drawRoundRect(box,dp(22),dp(22),p);p.setShader(null);
        p.setColor(0x88A2C58B);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));c.drawRoundRect(box,dp(22),dp(22),p);p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);p.setTypeface(android.graphics.Typeface.create("sans-serif-black",0));
        p.setTextSize(dp(27));p.setColor(0xFFFFE77A);c.drawText(title,cx,cy-dp(48),p);
        p.setTypeface(android.graphics.Typeface.DEFAULT);p.setTextSize(dp(15));p.setColor(0xFFF0F4E9);c.drawText(l1,cx,cy-dp(9),p);
        p.setTextSize(dp(13));p.setColor(0xFFD5E8CE);c.drawText(l2,cx,cy+dp(19),p);
        p.setColor(0xFFFFD94F);c.drawRoundRect(new RectF(dp(48),cy+dp(45),getWidth()-dp(48),cy+dp(87)),dp(21),dp(21),p);
        p.setTextSize(dp(13));p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);p.setColor(0xFF283B1D);c.drawText(action,cx,cy+dp(71),p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void start() {
        playerX=getWidth()/2f;playerY=getHeight()*.72f;playerAngle=-(float)Math.PI/2;
        enemies.clear();score=0;long now=System.currentTimeMillis();
        startedAt=now;lastFrameAt=now;lastSpawnAt=now;state=State.PLAYING;fingerDown=false;invalidate();
    }
    private float clamp(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
    private void finish() {
        if(state!=State.PLAYING)return;state=State.FINISHED;
        int duration=(int)((System.currentTimeMillis()-startedAt)/1000L);score=duration*10;
        if(score>bestScore){bestScore=score;getContext().getSharedPreferences("mmm_fingers",0).edit().putInt("best_score",bestScore).apply();}
        invalidate();
        if(!callbackSent){callbackSent=true;post(()->listener.onGameFinished(score,duration));}
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch(e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if(state==State.READY||state==State.FINISHED) {
                    callbackSent=false;start();lastTouchX=e.getX();lastTouchY=e.getY();fingerDown=true;
                } else {
                    lastTouchX=e.getX();lastTouchY=e.getY();fingerDown=true;
                }
                invalidate();return true;
            case MotionEvent.ACTION_MOVE:
                if(state==State.PLAYING&&fingerDown) {
                    float dx=e.getX()-lastTouchX,dy=e.getY()-lastTouchY;
                    lastTouchX=e.getX();lastTouchY=e.getY();
                    if(Math.abs(dx)+Math.abs(dy)>dp(1.2f))playerAngle=(float)Math.atan2(dy,dx);
                    playerX=clamp(playerX+dx,dp(28),getWidth()-dp(28));
                    playerY=clamp(playerY+dy,dp(35),getHeight()-dp(28));
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                fingerDown=false;
                return true;
            default:return true;
        }
    }
}