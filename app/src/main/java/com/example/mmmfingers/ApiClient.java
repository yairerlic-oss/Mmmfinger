package com.example.mmmfingers;

import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ApiClient {
    private static final String BASE_URL="http://10.0.2.2:5000";
    private static final ExecutorService IO=Executors.newSingleThreadExecutor();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    public static final class ScoreRow {
        public final String playerName; public final int score,durationSeconds;
        ScoreRow(String n,int s,int d){playerName=n;score=s;durationSeconds=d;}
    }
    public interface Result<T>{void complete(T value,Exception error);}
    private ApiClient(){}
    private static String request(String path,String method,String body)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(BASE_URL+path).openConnection();
        try{
            c.setRequestMethod(method);c.setConnectTimeout(5000);c.setReadTimeout(5000);
            c.setRequestProperty("Content-Type","application/json; charset=utf-8");
            if(body!=null){c.setDoOutput(true);try(OutputStream os=c.getOutputStream()){os.write(body.getBytes("UTF-8"));}}
            int status=c.getResponseCode();java.io.InputStream in=status>=200&&status<300?c.getInputStream():c.getErrorStream();
            if(in==null)throw new java.io.IOException("HTTP "+status);
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] b=new byte[4096];int n;
            while((n=in.read(b))!=-1)out.write(b,0,n);
            String response=out.toString("UTF-8");if(status<200||status>=300)throw new java.io.IOException("HTTP "+status+": "+response);
            return response;
        }finally{c.disconnect();}
    }
    public static void save(String name,int score,int duration,Result<String> callback){
        IO.execute(()->{String value=null;Exception error=null;try{
            JSONObject j=new JSONObject();j.put("playerName",name);j.put("modeName","Classic");j.put("score",score);j.put("durationSeconds",duration);
            request("/api/games","POST",j.toString());value="Score saved online.";
        }catch(Exception e){error=e;value="Server unavailable. Score was not uploaded.";}
        final String v=value;final Exception ex=error;MAIN.post(()->callback.complete(v,ex));});
    }
    public static void renamePlayer(String currentName,String newName,Result<String> callback){
        IO.execute(()->{String value=null;Exception error=null;try{
            JSONObject j=new JSONObject();j.put("currentName",currentName);j.put("newName",newName);
            request("/api/players/name","PUT",j.toString());value="Player name updated.";
        }catch(Exception e){error=e;value="Online profile will use the new name after the next saved game.";} 
        final String v=value;final Exception ex=error;MAIN.post(()->callback.complete(v,ex));});
    }
    public static void leaderboard(Result<List<ScoreRow>> callback){
        IO.execute(()->{List<ScoreRow> rows=new ArrayList<>();Exception error=null;try{
            JSONArray a=new JSONArray(request("/api/leaderboard","GET",null));
            for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);rows.add(new ScoreRow(o.getString("playerName"),o.getInt("score"),o.getInt("durationSeconds")));}
        }catch(Exception e){error=e;}
        final Exception ex=error;MAIN.post(()->callback.complete(rows,ex));});
    }
}