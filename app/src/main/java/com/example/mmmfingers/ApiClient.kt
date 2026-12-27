package com.example.mmmfingers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
data class ScoreRow(val playerName:String,val score:Int,val durationSeconds:Int)
object ApiClient {
 // Emulator: 10.0.2.2. For a real phone, use your computer's LAN IP.
 private const val BASE_URL="http://10.0.2.2:5000"
 private suspend fun request(path:String,method:String="GET",body:String?=null):String=withContext(Dispatchers.IO){
  val c=URL(BASE_URL+path).openConnection() as HttpURLConnection
  try { c.requestMethod=method;c.connectTimeout=5000;c.readTimeout=5000;c.setRequestProperty("Content-Type","application/json")
   if(body!=null){c.doOutput=true;c.outputStream.use{it.write(body.toByteArray())}}
   val s=if(c.responseCode in 200..299)c.inputStream else c.errorStream
   s.bufferedReader().use{it.readText()}
  } finally { c.disconnect() }
 }
 suspend fun save(name:String,score:Int,duration:Int){
  val j=JSONObject().put("playerName",name).put("modeName","Classic").put("score",score).put("durationSeconds",duration)
  request("/api/games","POST",j.toString())
 }
 suspend fun leaderboard():List<ScoreRow>{
  val a=JSONArray(request("/api/leaderboard"))
  return (0 until a.length()).map{val o=a.getJSONObject(it);ScoreRow(o.getString("playerName"),o.getInt("score"),o.getInt("durationSeconds"))}
 }
}