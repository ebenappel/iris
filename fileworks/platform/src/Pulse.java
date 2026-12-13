package au.iris.fileworks;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.*;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.util.*;
public class Pulse extends JobService{
 static SharedPreferences pref(Context c){return c.getSharedPreferences("tools",0);}
 static void schedule(Context c){
 JobScheduler s=c.getSystemService(JobScheduler.class);ComponentName comp=new ComponentName(c,Pulse.class);int min=pref(c).getInt("minute",-1);
 if(min>=0){Calendar a=Calendar.getInstance();a.set(Calendar.HOUR_OF_DAY,min/60);a.set(Calendar.MINUTE,min%60);a.set(Calendar.SECOND,0);if(a.getTimeInMillis()<=System.currentTimeMillis())a.add(Calendar.DAY_OF_MONTH,1);long wait=a.getTimeInMillis()-System.currentTimeMillis();
 s.schedule(new JobInfo.Builder(51,comp).setMinimumLatency(wait).setOverrideDeadline(wait+1800000).setPersisted(true).build());}else s.cancel(51);
 if(pref(c).contains("topic")&&!pref(c).getBoolean("live",false))s.schedule(new JobInfo.Builder(52,comp).setPeriodic(900000).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());else s.cancel(52);
 }
 static void notifyMe(Context c,String text,int id){
 NotificationManager m=c.getSystemService(NotificationManager.class);String n=c.getApplicationInfo().loadLabel(c.getPackageManager()).toString();
 m.createNotificationChannel(new NotificationChannel("updates",n+" updates",NotificationManager.IMPORTANCE_DEFAULT));
 if(c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0&&Build.VERSION.SDK_INT>=33)return;
 m.notify(id,new Notification.Builder(c,"updates").setContentTitle(n).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setSmallIcon(R.drawable.bell).setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(PendingIntent.getActivity(c,77,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE)).build());}
 volatile boolean stopped;
 public boolean onStartJob(JobParameters params){
 if(params.getJobId()==51){if(pref(this).contains("minute")){String n=getApplicationInfo().loadLabel(getPackageManager()).toString();notifyMe(this,n.equals("Iris")?"Time for your daily check-in.":n.equals("WattleWrite")?"Time for a short writing session.":n.equals("CineVault")?"Review your watch list and upcoming plans.":"Check recent files and save a backup.",51);new Handler(getMainLooper()).postDelayed(()->schedule(this),1500);}return false;}
 stopped=false;new Thread(()->{HttpURLConnection conn=null;try{String topic=pref(this).getString("topic","");long t=pref(this).getLong("since",System.currentTimeMillis()/1000);if(!topic.matches("[a-zA-Z0-9_-]{6,64}"))return;
 conn=(HttpURLConnection)new URL("https://ntfy.sh/"+topic+"/json?poll=1&since="+(t+1)).openConnection();conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(12000);conn.setReadTimeout(12000);
 try(BufferedReader in=new BufferedReader(new InputStreamReader(conn.getInputStream(),"UTF-8"))){String l;int count=0;String latest="";while(!stopped&&(l=in.readLine())!=null){JSONObject j=new JSONObject(l);if("message".equals(j.optString("event"))){t=Math.max(t,j.optLong("time"));latest=j.optString("message");count++;}}
 if(!stopped&&topic.equals(pref(this).getString("topic",""))&&count>0){notifyMe(this,(count>1?count+" updates · ":"")+latest,52);pref(this).edit().putLong("since",t).apply();}}
 }catch(Exception ignored){}finally{if(conn!=null)conn.disconnect();if(!stopped)jobFinished(params,false);}}).start();return true;}
 public boolean onStopJob(JobParameters p){stopped=true;return false;}
}
