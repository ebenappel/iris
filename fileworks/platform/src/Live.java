package au.iris.fileworks;
import android.app.*;
import android.content.*;
import android.os.*;
import java.net.*;
import java.io.*;
import org.json.JSONObject;
public class Live extends Service{
 volatile boolean active;volatile HttpURLConnection connection;Thread worker;
 public IBinder onBind(Intent i){return null;}
 Notification banner(String status){return new Notification.Builder(this,"stream").setContentTitle(getApplicationInfo().loadLabel(getPackageManager())).setContentText(status).setSmallIcon(R.drawable.bell).setOngoing(true).setContentIntent(PendingIntent.getActivity(this,18,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE)).addAction(0,"Stop",PendingIntent.getService(this,19,new Intent(this,Live.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)).build();}
 public int onStartCommand(Intent i,int f,int id){
 if(i!=null&&"stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
 if(active)return START_STICKY;
 NotificationManager m=getSystemService(NotificationManager.class);m.createNotificationChannel(new NotificationChannel("stream","Live connection",NotificationManager.IMPORTANCE_LOW));
 startForeground(81,banner("Connecting to ntfy…"));active=true;
 getSystemService(android.app.job.JobScheduler.class).cancel(52);Pulse.pref(this).edit().putBoolean("live",true).apply();
 worker=new Thread(()->{int delay=3;while(active){SharedPreferences sp=Pulse.pref(this);String topic=sp.getString("topic","");if(!topic.matches("[a-zA-Z0-9_-]{6,64}")){stopSelf();return;}
 try{
 long since=sp.getLong("since",System.currentTimeMillis()/1000);
 connection=(HttpURLConnection)new URL("https://ntfy.sh/"+topic+"/json?since="+since).openConnection();
 connection.setConnectTimeout(12000);connection.setReadTimeout(120000);connection.setInstanceFollowRedirects(false);connection.setRequestProperty("Accept-Encoding","identity");
 try(BufferedReader r=new BufferedReader(new InputStreamReader(connection.getInputStream(),"UTF-8"))){
 String line;if(active)m.notify(81,banner("Live alerts on · ntfy"));delay=3;
 while(active&&(line=r.readLine())!=null){JSONObject j=new JSONObject(line);if(!active||!topic.equals(sp.getString("topic","")))break;
 if(!"message".equals(j.optString("event")))continue;long t=j.optLong("time");String key=j.optString("id");
 if(t<since||key.equals(sp.getString("lastMessage","")))continue;
 Pulse.notifyMe(this,j.optString("message","New message"),52);sp.edit().putLong("since",t).putString("lastMessage",key).apply();}
 }}catch(Exception ignored){}finally{if(connection!=null)connection.disconnect();}
 if(active){m.notify(81,banner("Offline · retrying live alerts"));try{Thread.sleep(1000L*delay);}catch(InterruptedException e){break;}delay=Math.min(delay*2,240);}
 }});worker.start();return START_STICKY;}
 public void onDestroy(){active=false;if(worker!=null)worker.interrupt();HttpURLConnection c=connection;if(c!=null)new Thread(c::disconnect).start();Pulse.pref(this).edit().putBoolean("live",false).apply();Pulse.schedule(this);stopForeground(true);super.onDestroy();}
}
