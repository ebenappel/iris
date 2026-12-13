package au.iris.fileworks;
import android.appwidget.*;
import android.app.*;
import android.content.*;
import android.widget.RemoteViews;
public class Tile extends AppWidgetProvider{
 public void onUpdate(Context c,AppWidgetManager m,int[] ids){refresh(c);}
 static void refresh(Context c){
 String app=c.getApplicationInfo().loadLabel(c.getPackageManager()).toString();
 RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.tile);
 v.setTextViewText(R.id.title,app);v.setTextViewText(R.id.quick,app.equals("Iris")?"Voice":!app.equals("CineVault")?"Open":"Find");
 int[] fields={R.id.title,R.id.quick,R.id.write,R.id.notes};String[] a={"main","quick","write","notes"};
 for(int i=0;i<4;i++)v.setOnClickPendingIntent(fields[i],PendingIntent.getActivity(c,200+i,new Intent(c,Main.class).setAction(a[i]).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
 int n=0;for(String line:c.getSharedPreferences("tools",0).getString("pad","").split("\n"))if(!line.trim().isEmpty())n++;
 v.setTextViewText(R.id.notes,(app.equals("CineVault")?"Later":"Notes")+(n==0?"":" · "+n));AppWidgetManager.getInstance(c).updateAppWidget(new ComponentName(c,Tile.class),v);
 }}
