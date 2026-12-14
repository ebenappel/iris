package au.iris.iris;
import android.app.*;
import android.content.*;
import android.os.*;
import android.net.Uri;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import java.util.*;
import java.util.regex.*;
public class Listen extends Service {
 static volatile String state="Listening is off";
 volatile boolean running,ready; NotificationManager nm; TextToSpeech speech; SpeechRecognizer sr; Handler main; long until;
 public IBinder onBind(Intent i){return null;}
 public void onCreate(){super.onCreate();main=new Handler(Looper.getMainLooper());nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("voice","Iris voice",2));nm.createNotificationChannel(new NotificationChannel("requests","Iris requests",3));}
 PendingIntent openMain(String cmd){Intent in=new Intent(this,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);if(cmd!=null&&!cmd.isEmpty())in.putExtra("iris.cmd",cmd);return PendingIntent.getActivity(this,1,in,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
 Notification notice(String s){state=s;return new Notification.Builder(this,"voice").setContentTitle("Iris").setContentText(s).setSmallIcon(getApplicationInfo().icon).setOngoing(true).setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Voice.class),PendingIntent.FLAG_IMMUTABLE)).addAction(0,"Stop",PendingIntent.getService(this,2,new Intent(this,Listen.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)).build();}
 public int onStartCommand(Intent i,int f,int id){if(i!=null&&"stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}if(!running){running=true;startForeground(1,notice("Preparing voice recognition…"));speech=new TextToSpeech(this,n->ready=n==0);main.post(this::startRec);}return START_NOT_STICKY;}
 void say(String s){if(ready)speech.speak(s,0,null,"iris");}
 void startRec(){
  if(!running)return;
  if(!SpeechRecognizer.isRecognitionAvailable(this)){state="Voice stopped: Speech service unavailable on this device.";stopSelf();return;}
  if(sr!=null){try{sr.destroy();}catch(Exception ignored){}sr=null;}
  sr=SpeechRecognizer.createSpeechRecognizer(this);
  sr.setRecognitionListener(new RecognitionListener(){
   public void onReadyForSpeech(Bundle b){nm.notify(1,notice(until>SystemClock.elapsedRealtime()?"Listening for command…":"Listening for Hi Iris"));}
   public void onBeginningOfSpeech(){}
   public void onRmsChanged(float v){}
   public void onBufferReceived(byte[] b){}
   public void onEndOfSpeech(){}
   public void onError(int err){if(!running)return;if(err==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS){state="Voice stopped: Allow microphone permission.";stopSelf();return;}main.postDelayed(Listen.this::restart,700);}
   public void onResults(Bundle res){ArrayList<String> m=res.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(m!=null&&!m.isEmpty())hear(m.get(0).toLowerCase(Locale.ROOT).trim());if(running)main.postDelayed(Listen.this::restart,500);}
   public void onPartialResults(Bundle b){}
   public void onEvent(int t,Bundle b){}
  });
  restart();
 }
 void restart(){
  if(!running||sr==null)return;
  if(ready&&speech.isSpeaking()){main.postDelayed(this::restart,600);return;}
  if(until!=0&&SystemClock.elapsedRealtime()>until){until=0;nm.notify(1,notice("Listening for Hi Iris"));}
  Intent in=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
  in.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
  in.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"en-AU");
  in.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
  try{sr.startListening(in);}catch(Exception ex){main.postDelayed(this::startRec,1200);}
 }
 void hear(String t){
  Matcher m=Pattern.compile("^(?:hi|hey|high|hello|okay) (?:iris|irish|i risk|i ris|i rest|eyeris)\\b *(.*)").matcher(t);
  if(m.matches()){t=m.group(1);getSystemService(Vibrator.class).vibrate(VibrationEffect.createOneShot(100,-1));}
  else if(until==0)return;
  if(t.matches("(stop listening|goodbye.*|go to sleep)")){stopSelf();return;}
  until=SystemClock.elapsedRealtime()+30000;nm.notify(1,notice("Ready for a command · 30 seconds"));
  if(t.isEmpty())return;
  if(t.contains("time is it")||t.equals("time"))say(android.text.format.DateFormat.getTimeFormat(this).format(new Date()));
  else if(t.matches("(take a note|note|remember) .+")){SharedPreferences p=getSharedPreferences("local",0);String note=t.replaceFirst("^(take a note|note|remember) ","");String all=note+"\n\n"+p.getString("notes","");p.edit().putString("notes",all).apply();say("Note saved on this phone.");}
  else if(t.equals("read my last note"))say(getSharedPreferences("local",0).getString("notes","No notes yet").split("\n")[0]);
  else if(t.equals("date")||t.contains("today's date")||t.contains("what day"))say(java.text.DateFormat.getDateInstance(0).format(new Date()));
  else if(t.contains("battery"))say(getSystemService(BatteryManager.class).getIntProperty(4)+" percent");
  else {
   nm.notify(3,new Notification.Builder(this,"requests").setSmallIcon(getApplicationInfo().icon).setContentTitle("Iris · tap to run").setContentText(t).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(openMain(t)).setAutoCancel(true).build());
   say("Tap your Iris notification.");
  }
 }
 public void onDestroy(){running=false;if(sr!=null){try{sr.destroy();}catch(Exception ignored){}sr=null;}if(speech!=null)speech.shutdown();if(!state.startsWith("Voice stopped"))state="Listening is off";stopForeground(true);super.onDestroy();}
}
