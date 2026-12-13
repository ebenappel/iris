package au.iris.listen;
import android.app.*;
import android.os.*;
import android.widget.*;
import android.content.*;
import android.net.Uri;
import android.graphics.Color;
import android.view.*;
public class Voice extends Activity {
 static final String URL="https://ebenappel.github.io/iris/";
 LinearLayout box; TextView status; Handler h=new Handler();
 TextView label(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.WHITE);t.setPadding(0,18,0,18);box.addView(t);return t;}
 void button(String s,View.OnClickListener l){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(18);b.setMinHeight((int)(58*getResources().getDisplayMetrics().density));b.setTextColor(0xff11142b);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffb7b2ff));b.setOnClickListener(l);box.addView(b,-1,-2);}
 public void onCreate(Bundle b){super.onCreate(b);ScrollView sc=new ScrollView(this);sc.setBackgroundColor(0xff10142a);box=new LinearLayout(this);box.setOrientation(1);box.setPadding(48,100,48,95);sc.addView(box);setContentView(sc);
 label("Iris  /  Voice",30);status=label("",19);status.setTextColor(0xff73ebd3);
 label("Say “Hi Iris”, pause for the vibration, then speak. Try “what time is it”, “battery level” or “open FileWorks”. Tap the notification to open other requests.",16);
 button("Start listening",v->start());button("Stop listening",v->stopService(new Intent(this,Listen.class)));
 button("Open Iris",v->go(URL));button("Files and converters",v->go(URL+"#files"));button("FileWorks",v->go(URL+"fileworks/"));button("CineVault",v->go("https://ebenappel.github.io/cinevault/"));
 button("Local voice notes",v->{String notes=getSharedPreferences("local",0).getString("notes","");new AlertDialog.Builder(this).setTitle("Voice notes on this device").setMessage(notes.isEmpty()?"Say Hi Iris, pause, then say take a note followed by the text.":notes).setPositiveButton("Close",null).setNegativeButton("Clear…",(d,i)->new AlertDialog.Builder(this).setMessage("Delete all local notes?").setPositiveButton("Delete",(x,y)->getSharedPreferences("local",0).edit().clear().apply()).setNegativeButton("Cancel",null).show()).show();});
 label("Say “take a note” followed by your text, or “read my last note”. Notes stay on this phone. Voice recognition runs locally. Android shows an ongoing notification. Listening uses battery. Stop before private conversations. After restarting your phone, start listening again.",16);}
 void go(String u){startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u)));}
 void start(){if(checkSelfPermission("android.permission.RECORD_AUDIO")!=0||(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)){requestPermissions(Build.VERSION.SDK_INT>=33?new String[]{"android.permission.RECORD_AUDIO","android.permission.POST_NOTIFICATIONS"}:new String[]{"android.permission.RECORD_AUDIO"},1);return;}startForegroundService(new Intent(this,Listen.class));}
 public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(g.length==p.length&&g.length>0){for(int i:g)if(i!=0){Listen.state="Allow microphone and notifications in Android Settings.";return;}getWindow().getDecorView().postDelayed(this::start,400);}}
 Runnable tick=new Runnable(){public void run(){status.setText(Listen.state);h.postDelayed(this,700);}};
 protected void onResume(){super.onResume();tick.run();}
 protected void onPause(){h.removeCallbacks(tick);super.onPause();}
}
