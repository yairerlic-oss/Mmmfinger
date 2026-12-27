package com.example.mmmfingers

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private var player = "Player"
    private lateinit var layout: LinearLayout

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 14, 25)
        window.navigationBarColor = Color.rgb(9, 14, 25)
        window.decorView.systemUiVisibility = 0
        home()
        chooseName()
    }

    private fun chooseName() {
        val edit = EditText(this).apply {
            hint = "Nickname"
            setText(player)
            setSingleLine(true)
        }
        AlertDialog.Builder(this)
            .setTitle("Choose player name")
            .setView(edit)
            .setPositiveButton("Continue") { _, _ ->
                player = edit.text.toString().trim().ifBlank { "Player" }.take(20)
                home()
            }
            .setCancelable(false)
            .show()
    }

    private fun base(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(28), dp(28), dp(28), dp(28))
        setBackgroundColor(Color.rgb(9, 14, 25))
    }

    private fun label(
        value: String,
        size: Float,
        color: Int = Color.WHITE,
        bold: Boolean = false
    ) = TextView(this).apply {
        text = value
        textSize = size
        gravity = Gravity.CENTER
        setTextColor(color)
        typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD)
            else Typeface.create("sans-serif", Typeface.NORMAL)
        setPadding(dp(8), dp(10), dp(8), dp(10))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun button(value: String, run: () -> Unit) = TextView(this).apply {
        text = value
        textSize = 15f
        gravity = Gravity.CENTER
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        setTextColor(Color.rgb(92, 255, 240))
        background = GradientDrawable().apply {
            setColor(Color.rgb(23, 63, 75))
            cornerRadius = dp(13).toFloat()
            setStroke(dp(1), Color.rgb(43, 91, 105))
        }
        setPadding(dp(16), dp(15), dp(16), dp(15))
        isClickable = true
        isFocusable = true
        setOnClickListener { run() }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(54)
        ).apply {
            topMargin = dp(7)
            bottomMargin = dp(7)
        }
    }

    private fun home() {
        layout = base()
        layout.addView(label("MMM FINGERS", 34f, Color.rgb(53, 233, 215), true))
        layout.addView(label(
            "A tiny arena. Endless danger.\nHow long can you survive?",
            16f, Color.rgb(157, 177, 202)
        ))
        layout.addView(button("PLAY") { play() })
        layout.addView(button("LEADERBOARD") { scores() })
        layout.addView(label("PLAYER  •  $player", 13f, Color.rgb(120, 146, 175)))
        setContentView(layout)
    }

    private fun play() {
        setContentView(GameView(this) { score, duration ->
            lifecycleScope.launch {
                val message = try {
                    ApiClient.save(player, score, duration)
                    "Score saved online."
                } catch (_: Exception) {
                    "Server unavailable. Score was not uploaded."
                }
                over(score, message)
            }
        })
    }

    private fun over(score: Int, message: String) {
        val best = getSharedPreferences("mmm_fingers", MODE_PRIVATE)
            .getInt("best_score", score)
        layout = base()
        layout.addView(label("GAME OVER", 31f, Color.rgb(255, 74, 105), true))
        layout.addView(label("SCORE", 12f, Color.rgb(120, 146, 175), true))
        layout.addView(label(score.toString(), 48f, Color.rgb(53, 233, 215), true))
        layout.addView(label("BEST  $best", 15f, Color.rgb(157, 177, 202)))
        layout.addView(label(message, 13f, Color.rgb(157, 177, 202)))
        layout.addView(button("PLAY AGAIN") { play() })
        layout.addView(button("HOME") { home() })
        setContentView(layout)
    }

    private fun scores() {
        layout = base()
        layout.addView(label("LEADERBOARD", 28f, Color.rgb(53, 233, 215), true))
        val result = label("Loading...", 15f, Color.rgb(220, 232, 246))
        layout.addView(result)
        layout.addView(button("BACK") { home() })
        setContentView(layout)

        lifecycleScope.launch {
            try {
                val rows = ApiClient.leaderboard()
                result.text = if (rows.isEmpty()) {
                    "No scores yet"
                } else {
                    rows.mapIndexed { index, row ->
                        "${index + 1}.  ${row.playerName}  —  ${row.score} pts"
                    }.joinToString("\n\n")
                }
            } catch (_: Exception) {
                result.text = "Server unavailable"
            }
        }
    }
}
