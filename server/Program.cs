using Microsoft.Data.Sqlite;
var builder=WebApplication.CreateBuilder(args);
builder.Services.AddCors(o=>o.AddDefaultPolicy(p=>p.AllowAnyOrigin().AllowAnyHeader().AllowAnyMethod()));
var app=builder.Build();app.UseCors();

// Set MMM_DB_PATH to a persistent mounted volume in production.
var dbPath=Environment.GetEnvironmentVariable("MMM_DB_PATH")??"mmm-fingers.db";
Directory.CreateDirectory(Path.GetDirectoryName(Path.GetFullPath(dbPath))!);
var cs=new SqliteConnectionStringBuilder{DataSource=dbPath}.ToString();

await Init();
app.MapGet("/",()=>Results.Ok(new{service="MMM Fingers API",status="running"}));
app.MapPost("/api/games",async(GameSubmission s)=>{
 if(string.IsNullOrWhiteSpace(s.PlayerName)||s.Score<0||s.DurationSeconds<0)return Results.BadRequest();
 await using var db=new SqliteConnection(cs);await db.OpenAsync();
 await using(var c=db.CreateCommand()){c.CommandText="INSERT INTO Players(Name) VALUES($n) ON CONFLICT(Name) DO NOTHING";c.Parameters.AddWithValue("$n",s.PlayerName.Trim());await c.ExecuteNonQueryAsync();}
 await using(var c=db.CreateCommand()){c.CommandText="INSERT INTO GameModes(Name) VALUES($n) ON CONFLICT(Name) DO NOTHING";c.Parameters.AddWithValue("$n",s.ModeName??"Classic");await c.ExecuteNonQueryAsync();}
 await using var cmd=db.CreateCommand();
 cmd.CommandText="INSERT INTO GameSessions(PlayerId,ModeId,Score,DurationSeconds,PlayedAt) SELECT p.Id,m.Id,$score,$duration,$date FROM Players p,GameModes m WHERE p.Name=$player AND m.Name=$mode; SELECT last_insert_rowid();";
 cmd.Parameters.AddWithValue("$score",s.Score);cmd.Parameters.AddWithValue("$duration",s.DurationSeconds);cmd.Parameters.AddWithValue("$date",DateTime.UtcNow.ToString("O"));cmd.Parameters.AddWithValue("$player",s.PlayerName.Trim());cmd.Parameters.AddWithValue("$mode",s.ModeName??"Classic");
 var id=await cmd.ExecuteScalarAsync();return Results.Ok(new{sessionId=id});
});
app.MapGet("/api/leaderboard",async()=>{
 var rows=new List<object>();await using var db=new SqliteConnection(cs);await db.OpenAsync();await using var cmd=db.CreateCommand();
 cmd.CommandText="SELECT p.Name,MAX(g.Score),g.DurationSeconds FROM Players p JOIN GameSessions g ON p.Id=g.PlayerId GROUP BY p.Id ORDER BY MAX(g.Score) DESC LIMIT 20";
 await using var r=await cmd.ExecuteReaderAsync();while(await r.ReadAsync())rows.Add(new{playerName=r.GetString(0),score=r.GetInt32(1),durationSeconds=r.GetInt32(2)});return Results.Ok(rows);
});
app.MapGet("/api/players",async()=>{var rows=new List<object>();await using var db=new SqliteConnection(cs);await db.OpenAsync();await using var c=db.CreateCommand();c.CommandText="SELECT Id,Name,CreatedAt FROM Players";await using var r=await c.ExecuteReaderAsync();while(await r.ReadAsync())rows.Add(new{id=r.GetInt32(0),name=r.GetString(1),createdAt=r.GetString(2)});return Results.Ok(rows);});
app.MapPut("/api/players/name",async(PlayerRename r)=>{if(string.IsNullOrWhiteSpace(r.CurrentName)||string.IsNullOrWhiteSpace(r.NewName)||r.NewName.Trim().Length>20)return Results.BadRequest();await using var db=new SqliteConnection(cs);await db.OpenAsync();await using var c=db.CreateCommand();c.CommandText="UPDATE Players SET Name=$new WHERE Name=$old";c.Parameters.AddWithValue("$new",r.NewName.Trim());c.Parameters.AddWithValue("$old",r.CurrentName.Trim());try{var n=await c.ExecuteNonQueryAsync();return n==0?Results.NotFound():Results.Ok(new{updated=true});}catch(SqliteException){return Results.Conflict(new{message="Player name already exists."});}});
app.MapDelete("/api/games/{id:int}",async(int id)=>{await using var db=new SqliteConnection(cs);await db.OpenAsync();await using var c=db.CreateCommand();c.CommandText="DELETE FROM GameSessions WHERE Id=$id";c.Parameters.AddWithValue("$id",id);var n=await c.ExecuteNonQueryAsync();return n==0?Results.NotFound():Results.Ok(new{deleted=id});});
app.Run();
async Task Init(){await using var db=new SqliteConnection(cs);await db.OpenAsync();await using var c=db.CreateCommand();c.CommandText="PRAGMA foreign_keys=ON; CREATE TABLE IF NOT EXISTS Players(Id INTEGER PRIMARY KEY,Name TEXT NOT NULL UNIQUE,CreatedAt TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP); CREATE TABLE IF NOT EXISTS GameModes(Id INTEGER PRIMARY KEY,Name TEXT NOT NULL UNIQUE); CREATE TABLE IF NOT EXISTS GameSessions(Id INTEGER PRIMARY KEY,PlayerId INTEGER NOT NULL,ModeId INTEGER NOT NULL,Score INTEGER NOT NULL,DurationSeconds INTEGER NOT NULL,PlayedAt TEXT NOT NULL,FOREIGN KEY(PlayerId) REFERENCES Players(Id),FOREIGN KEY(ModeId) REFERENCES GameModes(Id)); CREATE INDEX IF NOT EXISTS IX_Score ON GameSessions(Score DESC);";await c.ExecuteNonQueryAsync();}
record GameSubmission(string PlayerName,string? ModeName,int Score,int DurationSeconds);
record PlayerRename(string CurrentName,string NewName);
