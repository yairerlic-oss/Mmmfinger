package com.example.mmmfingers;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private String player="Player";
    private LinearLayout layout;
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density);}
    @Override protected void onCreate(Bundle state){super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(9,14,25));getWindow().setNavigationBarColor(Color.rgb(9,14,25));
        home();chooseName();
    }
    private void chooseName(){
        EditText edit=new EditText(this);edit.setHint("Nickname");edit.setText(player);edit.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("Choose player name").setView(edit)
            .setPositiveButton("Continue",(d,w)->{player=edit.getText().toString().trim();if(player.isEmpty())player="Player";if(player.length()>20)player=player.substring(0,20);home();})
            .setCancelable(false).show();
    }
    private LinearLayout base(){
        LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);v.setGravity(Gravity.CENTER);
        v.setPadding(dp(28),dp(28),dp(28),dp(28));v.setBackgroundColor(Color.rgb(9,14,25));return v;
    }
    private TextView label(String value,float size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setGravity(Gravity.CENTER);t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));t.setPadding(dp(8),dp(10),dp(8),dp(10));
        t.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));return t;
    }
    private TextView button(String value,Runnable action){
        TextView t=label(value,15,Color.rgb(92,255,240),true);GradientDrawable bg=new GradientDrawable();
        bg.setColor(Color.rgb(23,63,75));bg.setCornerRadius(dp(13));bg.setStroke(dp(1),Color.rgb(43,91,105));t.setBackground(bg);
        t.setOnClickListener(v->action.run());t.setFocusable(true);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(54));lp.topMargin=dp(7);lp.bottomMargin=dp(7);t.setLayoutParams(lp);return t;
    }
    private void home(){
        layout=base();layout.addView(label("MM CHICKEN",34,Color.rgb(255,231,122),true));
        layout.addView(label("A wild little arena. Endless danger.\nHow long can you survive?",16,Color.rgb(190,210,174),false));
        layout.addView(button("PLAY",this::play));layout.addView(button("LEADERBOARD",this::scores));
        TextView playerLabel=label("PLAYER  •  "+player+"  ·  EDIT",13,Color.rgb(120,146,175),false);
        playerLabel.setOnClickListener(v->changeName());layout.addView(playerLabel);setContentView(layout);
    }
    private void changeName(){
        EditText edit=new EditText(this);edit.setHint("Nickname");edit.setText(player);edit.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("Change player name").setView(edit)
            .setPositiveButton("Save",(d,w)->{String oldName=player;String newName=edit.getText().toString().trim();
                if(newName.isEmpty()||newName.equals(oldName))return;if(newName.length()>20)newName=newName.substring(0,20);
                player=newName;home();final String savedName=newName;
                ApiClient.renamePlayer(oldName,savedName,(message,error)->{if(error!=null)Toast.makeText(this,message,Toast.LENGTH_LONG).show();});
            }).setNegativeButton("Cancel",null).show();
    }
    private void play(){
        setContentView(new GameView(this,(score,duration)->ApiClient.save(player,score,duration,(message,error)->over(score,message))));
    }
    private void over(int score,String message){
        int best=getSharedPreferences("mmm_fingers",MODE_PRIVATE).getInt("best_score",score);
        layout=base();layout.addView(label("GAME OVER",31,Color.rgb(255,74,105),true));
        layout.addView(label("SCORE",12,Color.rgb(120,146,175),true));layout.addView(label(String.valueOf(score),48,Color.rgb(53,233,215),true));
        layout.addView(label("BEST  "+best,15,Color.rgb(157,177,202),false));layout.addView(label(message,13,Color.rgb(157,177,202),false));
        layout.addView(button("PLAY AGAIN",this::play));layout.addView(button("HOME",this::home));setContentView(layout);
    }
    private void scores(){
        layout=base();layout.addView(label("LEADERBOARD",28,Color.rgb(53,233,215),true));
        TextView result=label("Loading...",15,Color.rgb(220,232,246),false);layout.addView(result);
        layout.addView(button("BACK",this::home));setContentView(layout);
        ApiClient.leaderboard((rows,error)->{
            if(error!=null){result.setText("Server unavailable");return;}
            if(rows.isEmpty()){result.setText("No scores yet");return;}
            StringBuilder s=new StringBuilder();for(int i=0;i<rows.size();i++){ApiClient.ScoreRow r=rows.get(i);if(i>0)s.append("\n\n");s.append(i+1).append(".  ").append(r.playerName).append(" — ").append(r.score).append(" pts");}
            result.setText(s.toString());
        });
    }
}