package com.example.mmmfingers
import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
class MainActivity:AppCompatActivity(){
 private var player="Player"
 private lateinit var layout:LinearLayout
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);home();chooseName()}
 private fun chooseName(){val e=EditText(this).apply{hint="Nickname";setText(player)}
  AlertDialog.Builder(this).setTitle("Choose player name").setView(e).setPositiveButton("Continue"){_,_->player=e.text.toString().trim().ifBlank{"Player"}.take(20);home()}.setCancelable(false).show()}
 private fun base()=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER;setPadding(28,24,28,24);setBackgroundColor(0xFF101522.toInt())}
 private fun label(s:String,n:Float)=TextView(this).apply{text=s;textSize=n;gravity=Gravity.CENTER;setTextColor(-1);setPadding(8,12,8,12)}
 private fun btn(s:String,run:()->Unit)=Button(this).apply{text=s;setOnClickListener{run()}}
 private fun home(){layout=base();layout.addView(label("MMM FINGERS",34f));layout.addView(label("Hold your finger down. Move to dodge every monster.\nHow long can you survive?",18f));layout.addView(btn("PLAY"){play()});layout.addView(btn("LEADERBOARD"){scores()});layout.addView(label("Player: $player",14f));setContentView(layout)}
 private fun play(){setContentView(GameView(this){score,duration->lifecycleScope.launch{try{ApiClient.save(player,score,duration);over(score,"Score saved online.")}catch(e:Exception){over(score,"Server unavailable. Score was not uploaded.")}}})}
 private fun over(score:Int,msg:String){layout=base();layout.addView(label("GAME OVER",32f));layout.addView(label("Score: $score",26f));layout.addView(label(msg,15f));layout.addView(btn("PLAY AGAIN"){play()});layout.addView(btn("HOME"){home()});setContentView(layout)}
 private fun scores(){layout=base();layout.addView(label("LEADERBOARD",28f));val t=label("Loading...",16f);layout.addView(t);layout.addView(btn("BACK"){home()});setContentView(layout)
  lifecycleScope.launch{try{val rows=ApiClient.leaderboard();t.text=if(rows.isEmpty())"No scores yet" else rows.mapIndexed{i,r->"${i+1}. ${r.playerName} — ${r.score} pts (${r.durationSeconds}s)"}.joinToString("\n")}catch(e:Exception){t.text="Server unavailable"}}}
}