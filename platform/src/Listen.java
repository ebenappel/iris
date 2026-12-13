package au.iris.listen;
import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import android.net.Uri;
import android.speech.tts.TextToSpeech;
import org.vosk.*;
import org.json.JSONObject;
import java.io.*;
import java.util.*;
import java.util.regex.*;
public class Listen extends Service {
 static volatile String state="Listening is off";
 volatile boolean running,ready; NotificationManager nm; TextToSpeech speech; PowerManager.WakeLock lock; long until;
 public IBinder onBind(Intent i){return null;}
 public void onCreate(){super.onCreate();nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("voice","Iris voice",2));nm.createNotificationChannel(new NotificationChannel("requests","Iris requests",3));}
 PendingIntent open(String url){return PendingIntent.getActivity(this,1,new Intent(Intent.ACTION_VIEW,Uri.parse(url)),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
 Notification notice(String s){state=s;return new Notification.Builder(this,"voice").setContentTitle("Iris").setContentText(s).setSmallIcon(getApplicationInfo().icon).setOngoing(true).setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Voice.class),PendingIntent.FLAG_IMMUTABLE)).addAction(0,"Stop",PendingIntent.getService(this,2,new Intent(this,Listen.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)).build();}
 public int onStartCommand(Intent i,int f,int id){if(i!=null&&"stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}if(!running){running=true;startForeground(1,notice("Preparing offline speech…"));lock=getSystemService(PowerManager.class).newWakeLock(1,"iris:voice");lock.acquire();speech=new TextToSpeech(this,n->ready=n==0);new Thread(this::listen).start();}return START_NOT_STICKY;}
 void copy(String path)throws Exception{File f=new File(getFilesDir(),path);String[] kids=getAssets().list(path);if(kids.length>0){f.mkdirs();for(String k:kids)copy(path+"/"+k);}else if(!f.exists()){File tmp=new File(f+".part");try(InputStream a=getAssets().open(path);OutputStream b=new FileOutputStream(tmp)){byte[] buf=new byte[65536];int n;while((n=a.read(buf))>0)b.write(buf,0,n);}if(!tmp.renameTo(f))throw new IOException();}}
 void say(String s){if(ready)speech.speak(s,0,null,"iris");}
 void listen(){AudioRecord mic=null;try{copy("model");if(!running)return;try(Model model=new Model(new File(getFilesDir(),"model").toString());Recognizer rec=new Recognizer(model,16000f);Recognizer wake=new Recognizer(model,16000f,"[\"hi iris\",\"hey iris\",\"hello iris\",\"high iris\",\"[unk]\"]")){
 mic=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,16,2,Math.max(32000,AudioRecord.getMinBufferSize(16000,16,2)));if(!running)return;mic.startRecording();short[] buf=new short[3200];nm.notify(1,notice("Listening for Hi Iris"));
 while(running){int n=mic.read(buf,0,buf.length);if(n<=0)throw new IOException();if(!running)break;if(ready&&speech.isSpeaking()){rec.reset();continue;}if(until!=0&&SystemClock.elapsedRealtime()>until){until=0;nm.notify(1,notice("Listening for Hi Iris"));}
 if(until==0){if(wake.acceptWaveForm(buf,n)){String w=new JSONObject(wake.getResult()).optString("text").trim();if(running&&w.matches("(hi|hey|hello|high) iris( \\[unk\\])?")){rec.reset();hear("hi iris");}}continue;}
 if(rec.acceptWaveForm(buf,n)){String t=new JSONObject(rec.getResult()).optString("text").trim();if(!t.isEmpty()&&running)hear(t);}}
 }}catch(Throwable ex){if(running){state="Voice stopped: "+ex.getClass().getSimpleName()+". Check microphone access and storage.";stopSelf();}}finally{if(mic!=null)mic.release();}}
 void hear(String t){Matcher m=Pattern.compile("^(?:hi|hey|high|hello|okay) (?:iris|irish|i risk|i ris|i rest|eyeris)\\b *(.*)").matcher(t);if(m.matches()){t=m.group(1);getSystemService(Vibrator.class).vibrate(VibrationEffect.createOneShot(100,-1));}else if(until==0)return;
 if(t.matches("(stop listening|goodbye.*|go to sleep)")){stopSelf();return;}until=SystemClock.elapsedRealtime()+30000;nm.notify(1,notice("Ready for a command · 30 seconds"));if(t.isEmpty())return;
 if(t.contains("time is it")||t.equals("time"))say(android.text.format.DateFormat.getTimeFormat(this).format(new Date()));
 else if(t.matches("(take a note|note|remember) .+")){SharedPreferences p=getSharedPreferences("local",0);String note=t.replaceFirst("^(take a note|note|remember) ","");String all=note+"\n\n"+p.getString("notes","");p.edit().putString("notes",all).apply();say("Note saved on this phone.");}
 else if(t.equals("read my last note"))say(getSharedPreferences("local",0).getString("notes","No notes yet").split("\n")[0]);
 else if(t.equals("date")||t.contains("today's date")||t.contains("what day"))say(java.text.DateFormat.getDateInstance(0).format(new Date()));
 else if(t.contains("battery"))say(getSystemService(BatteryManager.class).getIntProperty(4)+" percent");
 else {String url=Voice.URL+"#voice="+Uri.encode(t);if(t.equals("open iris"))url=Voice.URL;if(t.matches("open file ?works"))url=Voice.URL+"fileworks/";if(t.matches("open (cine|cinema|sinner) ?vault"))url="https://ebenappel.github.io/cinevault/";
 nm.notify(3,new Notification.Builder(this,"requests").setSmallIcon(getApplicationInfo().icon).setContentTitle("Iris · tap to review").setContentText(t).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open(url)).setAutoCancel(true).build());say("Tap your Iris notification.");}}
 public void onDestroy(){running=false;if(lock!=null&&lock.isHeld())lock.release();if(speech!=null)speech.shutdown();if(!state.startsWith("Voice stopped"))state="Listening is off";stopForeground(true);super.onDestroy();}
}
