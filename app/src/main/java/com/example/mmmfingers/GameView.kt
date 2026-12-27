package com.example.mmmfingers
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import kotlin.random.Random
class GameView(context:Context,private val done:(Int,Int)->Unit):View(context){
 private data class Monster(var x:Float,var y:Float,var r:Float,var speed:Float)
 private val p=Paint(3);private val monsters=mutableListOf<Monster>()
 private var started=0L;private var last=0L;private var spawn=0L;private var x=0f;private var y=0f
 private var score=0;private var holding=false;private var ended=false
 override fun onDraw(c:Canvas){super.onDraw(c);c.drawColor(0xFF101522.toInt());val now=System.currentTimeMillis()
  if(started==0L){p.color=-1;p.textSize=25f;p.textAlign=Paint.Align.CENTER;c.drawText("Touch and hold to start",width/2f,height/2f,p);postInvalidateDelayed(16);return}
  if(holding&&!ended){val dt=((now-last).coerceAtMost(40L))/1000f;score=((now-started)/1000).toInt()
   if(now-spawn>650){val r=Random.nextInt(22,39).toFloat();monsters.add(Monster(Random.nextFloat()*(width-2*r).coerceAtLeast(1f)+r,-r,r,210f+score*4));spawn=now}
   monsters.forEach{it.y+=it.speed*dt};monsters.removeAll{it.y>height+it.r}
   monsters.forEach{val dx=it.x-x;val dy=it.y-y;if(dx*dx+dy*dy<(it.r+28)*(it.r+28))finish()}
  }
  p.textAlign=Paint.Align.LEFT;p.color=0xFF58D6C8.toInt();monsters.forEach{c.drawCircle(it.x,it.y,it.r,p)}
  if(holding){p.color=0xFFFFD166.toInt();c.drawCircle(x,y,28f,p)}
  p.color=-1;p.textSize=40f;c.drawText("Time: ${score}s",24f,55f,p);p.textSize=17f;c.drawText("Hold and dodge",24f,84f,p)
  last=now;if(!ended)postInvalidateDelayed(16)
 }
 override fun onTouchEvent(e:MotionEvent):Boolean{when(e.actionMasked){
  MotionEvent.ACTION_DOWN->{if(started==0L){started=System.currentTimeMillis();spawn=started};if(!ended){holding=true;x=e.x;y=e.y};invalidate();return true}
  MotionEvent.ACTION_MOVE->{if(holding&&!ended){x=e.x;y=e.y;invalidate()};return true}
  MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{if(!ended&&holding)finish();return true}
 };return true}
 private fun finish(){if(ended)return;ended=true;holding=false;post{done(score,((System.currentTimeMillis()-started)/1000).toInt())}}
}