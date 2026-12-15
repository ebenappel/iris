package au.iris.iris;
import android.app.*;
import android.os.*;
import android.widget.*;
import android.content.*;
import android.net.Uri;
import android.webkit.*;
import android.view.*;
import android.provider.*;
import android.database.Cursor;
import android.print.*;
import android.appwidget.*;
import java.util.*;
import java.io.*;
import org.json.*;
public class Main extends Activity{
 static final String ORIGIN="https://appassets.androidplatform.net/",IRIS="https://ebenappel.github.io/iris/";
 WebView web; LinearLayout root; String name,online; boolean ww,iris,fw,loaded,finished; ValueCallback<Uri[]> callback;
 SharedPreferences prefs; String waiting="",queued="",saveName;byte[] saving;Uri shared;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 void note(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 boolean tryGo(Intent i){try{startActivity(i);return true;}catch(Exception ex){return false;}}
 void go(Intent i){if(!tryGo(i))note("No matching app. Check that it is installed and enabled.");}
 void browse(String s){go(new Intent(Intent.ACTION_VIEW,Uri.parse(s)));}
 void js(String s){if(loaded&&web.getUrl()!=null&&web.getUrl().startsWith(ORIGIN))web.evaluateJavascript(s,null);else queued=s;}
 void openApp(String pkg,String url){if(Arrays.asList("au.iris.iris","au.iris.listen","au.iris.wattlewrite","au.iris.cinevault","au.iris.fileworks").contains(pkg)){Intent l=getPackageManager().getLaunchIntentForPackage(pkg);if(l!=null){go(l);return;}}if(url!=null&&url.startsWith("https://"))browse(url);}
 void menu(String title,String[] list,java.util.function.IntConsumer run){new AlertDialog.Builder(this).setTitle(title).setItems(list,(d,i)->run.accept(i)).setNegativeButton("Close",null).show();}
 @SuppressWarnings("deprecation")
 public void onCreate(Bundle state){super.onCreate(state);name=getApplicationInfo().loadLabel(getPackageManager()).toString();iris=name.equals("Iris");fw=name.equals("FileWorks");ww=name.equals("WattleWrite");online=ww?"https://ebenappel.github.io/wattlewrite/":iris?IRIS:fw?IRIS+"fileworks/":"https://ebenappel.github.io/cinevault/";prefs=getSharedPreferences("tools",0);
 getWindow().setStatusBarColor(0xff090c14);getWindow().setNavigationBarColor(0xff090c14);
 root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(0xff090c14);root.setFitsSystemWindows(true);setContentView(root);
 /* Top blue bar removed in v4.0.0: full-screen modern assistant WebView with corner Wattle Switcher */
 web=new WebView(this);root.addView(web,new LinearLayout.LayoutParams(-1,-1));web.setBackgroundColor(0xff090c14);
 WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setSupportMultipleWindows(true);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
 web.setWebViewClient(new WebViewClient(){
 public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest req){Uri u=req.getUrl();if(!"appassets.androidplatform.net".equals(u.getHost()))return null;
 String path=u.getPath();if(path==null||!path.matches("/(index.html|icon.png|icon-[0-9]+.png|help/help-[0-9]+.webp|manifest.json)"))return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
 try{return new WebResourceResponse(path.endsWith("html")?"text/html":path.endsWith("png")?"image/png":path.endsWith("webp")?"image/webp":"application/json","UTF-8",getAssets().open(path.substring(1)));}catch(Exception e){return null;}}
 public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){Uri u=req.getUrl();if(!req.isForMainFrame())return false;if(u.toString().startsWith(ORIGIN+"index.html"))return false;if(Arrays.asList("https","mailto","tel","sms","ntfy","geo","wattle").contains(u.getScheme()))go(new Intent(Intent.ACTION_VIEW,u));return true;}
 public void onPageFinished(WebView w,String url){if(!url.startsWith(ORIGIN))return;loaded=true;if(!queued.isEmpty()){String s=queued;queued="";js(s);} }
 });
 web.setWebChromeClient(new WebChromeClient(){
 public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> out,FileChooserParams p){if(callback!=null)callback.onReceiveValue(null);callback=out;pick(12,p.getMode()==1);return true;}
 public boolean onCreateWindow(WebView v,boolean dialog,boolean user,Message result){if(!user)return false;WebView temp=new WebView(Main.this);temp.setWebViewClient(new WebViewClient(){public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){String sc=r.getUrl().getScheme();if("https".equals(sc)||"mailto".equals(sc)||"geo".equals(sc)||"wattle".equals(sc))go(new Intent(Intent.ACTION_VIEW,r.getUrl()));return true;}});((WebView.WebViewTransport)result.obj).setWebView(temp);result.sendToTarget();return true;}
 public void onPermissionRequest(final PermissionRequest req){runOnUiThread(()->{boolean audio=false;for(String r:req.getResources())if(PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r))audio=true;if(!audio){req.deny();return;}if(checkSelfPermission("android.permission.RECORD_AUDIO")!=0){pendingPerm=req;requestPermissions(new String[]{"android.permission.RECORD_AUDIO"},18);}else req.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});});}
 });
 web.setDownloadListener((url,agent,disposition,mime,size)->{if(url.startsWith("blob:")||url.startsWith("data:"))js("window.mobileSave("+JSONObject.quote(url)+",'Export')");else if(url.startsWith("https://"))browse(url);});
 web.addJavascriptInterface(new Object(){
  @JavascriptInterface
  public void saveFile(String filename,String mime,String text){
   if(filename==null||text==null)return;
   String safeName=filename.replaceAll("[/\\\\:*?\"<>|]","_");
   String safeMime=(mime==null||mime.isEmpty())?"application/octet-stream":mime;
   byte[] data=text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
   runOnUiThread(()->{if(web.getUrl()!=null&&web.getUrl().startsWith(ORIGIN))save(safeName,safeMime,data);});
  }
 },"IrisNative");
 web.loadUrl(ORIGIN+"index.html");handle(getIntent());root.postDelayed(pump,650);
 }
 void openApp(JSONObject o){
 String pkg=o.optString("pkg",""),scheme=o.optString("scheme",""),url=o.optString("url","");
 if(scheme.startsWith("mailto:")){
  Intent m=new Intent(Intent.ACTION_SENDTO,Uri.parse(scheme));
  if(!pkg.isEmpty()){m.setPackage(pkg);if(tryGo(m))return;m.setPackage(null);}
  if(tryGo(m))return;
 }
 if(scheme.startsWith("geo:")){
  Intent g=new Intent(Intent.ACTION_VIEW,Uri.parse(scheme));
  if(!pkg.isEmpty()){g.setPackage(pkg);if(tryGo(g))return;g.setPackage(null);}
  if(tryGo(g))return;
 }
 if(scheme.startsWith("wattle:")){
  if(tryGo(new Intent(Intent.ACTION_VIEW,Uri.parse(scheme))))return;
 }
 if(!pkg.isEmpty()){
  Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
  if(launch!=null&&tryGo(launch))return;
 }
 if(!url.isEmpty()&&url.startsWith("https://"))browse(url);
 else note("App not installed. Opening web version unavailable.");
 }
 void nativeAction(String act){
 if("tools".equals(act))tools();
 else if("voice".equals(act))primary();
 else if("alerts".equals(act))alerts();
 else if("notes".equals(act))notes();
 else if("pick".equals(act))pick(11,true);
 else if("google".equals(act))google();
 }
 void primary(){if(iris){try{startActivity(new Intent().setClassName(this,getPackageName()+".Voice"));}catch(Exception e){note("Voice unavailable");}}else if(fw||ww)pick(11,!ww);else js("document.querySelector('[data-nav=catalog]').click();document.querySelector('#search-input').focus()");}
 void handle(Intent i){if(i==null)return;String action=i.getAction();
 String cmdExtra=i.getStringExtra("iris.cmd");
 if(cmdExtra!=null&&!cmdExtra.trim().isEmpty()){js("send("+JSONObject.quote(cmdExtra.trim())+")");return;}
 if(Intent.ACTION_VIEW.equals(action)&&i.getData()!=null&&"wattle".equals(i.getData().getScheme())){
  String cmd=i.getData().getQueryParameter("cmd");
  if(cmd!=null&&!cmd.trim().isEmpty())js("send("+JSONObject.quote(cmd.trim())+")");
  return;
 }
 if(Intent.ACTION_VIEW.equals(action)||Intent.ACTION_EDIT.equals(action)){if(i.getData()!=null)receive(Collections.singletonList(i.getData()));return;}
 if(Intent.ACTION_SEND_MULTIPLE.equals(action)){ArrayList<Uri> a=i.getParcelableArrayListExtra(Intent.EXTRA_STREAM);if(a!=null)receive(a);return;}
 if(Intent.ACTION_SEND.equals(action)||Intent.ACTION_PROCESS_TEXT.equals(action)){Uri u=i.getParcelableExtra(Intent.EXTRA_STREAM);if(u!=null)receive(Collections.singletonList(u));else{CharSequence t=i.getCharSequenceExtra(Intent.ACTION_PROCESS_TEXT.equals(action)?Intent.EXTRA_PROCESS_TEXT:Intent.EXTRA_TEXT);if(t!=null)js("IrisWrite.open("+JSONObject.quote(t.toString())+")");}return;}
 if("quick".equals(action))primary();if("write".equals(action))js("IrisWrite.open('')");if("notes".equals(action))notes();}
 protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handle(i);}
 void tools(){menu(name+"  ·  Device Tools",new String[]{"Voice assistant","Open files or Drive","Choose a folder","Browse saved folder","Forget folder","Quick notes","Notifications & ntfy","Share current file","Print screen / save PDF","Home screen widget","App settings / defaults","Open hosted version","Share text with another app","Writing pad"},i->{switch(i){
 case 0:primary();break;case 1:pick(11,true);break;case 2:startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(67),13);break;case 3:folder();break;case 4:forget();break;case 5:notes();break;case 6:alerts();break;case 7:share();break;
 case 8:((PrintManager)getSystemService(PRINT_SERVICE)).print(name,web.createPrintDocumentAdapter(name),null);break;
 case 9:AppWidgetManager am=getSystemService(AppWidgetManager.class);if(!am.isRequestPinAppWidgetSupported()||!am.requestPinAppWidget(new ComponentName(this,Tile.class),null,null))note("Long press the home screen and choose Widgets.");break;
 case 10:go(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));break;case 11:browse(online);break;
 case 12:input("Share text","",s->go(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,s),"Share via")));break;case 13:js("IrisWrite.open('')");}});}
 void input(String title,String val,java.util.function.Consumer<String> done){EditText ed=new EditText(this);ed.setText(val);ed.setMinLines(2);ed.setMaxLines(8);ed.setPadding(dp(18),dp(10),dp(18),dp(10));new AlertDialog.Builder(this).setTitle(title).setView(ed).setPositiveButton("Continue",(d,i)->done.accept(ed.getText().toString().trim())).setNegativeButton("Cancel",null).show();}
 void notes(){String key="pad";input("Quick notes",prefs.getString(key,""),s->{prefs.edit().putString(key,s).apply();Tile.refresh(this);note("Saved on this device");});}
 void google(){menu("Google  ·  choose an action",new String[]{"Gmail · compose draft","Gmail · open inbox","Calendar · add event","Calendar · view agenda","Drive · open file","Drive · save text copy","Share last document"},i->{switch(i){
 case 0:input("Email subject","",s->{Intent j=new Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:")).putExtra(Intent.EXTRA_SUBJECT,s).setPackage("com.google.android.gm");if(!tryGo(j))go(j.setPackage(null));});break;
 case 1:browse("https://mail.google.com/mail/u/0/#inbox");break;
 case 2:input("Event title","",s->go(new Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE,s)));break;
 case 3:go(new Intent(Intent.ACTION_VIEW,Uri.parse("content://com.android.calendar/time/"+System.currentTimeMillis())));break;
 case 4:pick(11,true);break;case 5:input("Text to save · choose Drive next",prefs.getString("pad",""),s->save(name+".txt","text/plain",s.getBytes(java.nio.charset.StandardCharsets.UTF_8)));break;
 case 6:share();}});}
 void share(){if(shared==null){note("Open a document first.");return;}String t=getContentResolver().getType(shared);Intent i=new Intent(Intent.ACTION_SEND).setType(t==null?"application/octet-stream":t).putExtra(Intent.EXTRA_STREAM,shared).addFlags(1);go(Intent.createChooser(i,"Share original"));}
 void pick(int code,boolean multi){try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,multi).addFlags(1),code);}catch(Exception e){note("Document picker unavailable.");if(callback!=null){callback.onReceiveValue(null);callback=null;}}}
 void save(String filename,String mime,byte[] data){if(saving!=null){note("Finish the current save first.");return;}saving=data;saveName=filename;try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,filename),14);}catch(Exception e){saving=null;note("No document provider.");}}
 protected void onActivityResult(int code,int status,Intent result){super.onActivityResult(code,status,result);
 if(code==71){if(status==RESULT_OK&&result!=null){ArrayList<String> text=result.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);if(text!=null&&!text.isEmpty()){String q=JSONObject.quote(text.get(0));js("if(window.mobileDictated)window.mobileDictated("+q+");else if(window.IrisWrite)IrisWrite.dictated("+q+");");}}return;}
 ArrayList<Uri> list=new ArrayList<>();if(status==RESULT_OK&&result!=null){ClipData cd=result.getClipData();if(cd!=null){for(int n=0;n<cd.getItemCount();n++)list.add(cd.getItemAt(n).getUri());}else if(result.getData()!=null)list.add(result.getData());}
 if(code==12&&callback!=null){callback.onReceiveValue(list.isEmpty()?null:list.toArray(new Uri[0]));callback=null;return;}
 if(code==14){byte[] data=saving;saving=null;if(list.size()>0&&data!=null)new Thread(()->{try(OutputStream os=getContentResolver().openOutputStream(list.get(0),"wt")){os.write(data);runOnUiThread(()->note("Saved "+saveName));}catch(Exception e){runOnUiThread(()->note("Save failed. Check storage."));}}).start();return;}
 if(list.isEmpty())return;Uri u=list.get(0);
 if(code==13){try{int flags=result.getFlags()&3;String old=prefs.getString("folder","");if(!old.equals(u.toString()))forget();getContentResolver().takePersistableUriPermission(u,flags);prefs.edit().putString("folder",u.toString()).putInt("flags",flags).apply();folder();}catch(Exception e){note("Choose another folder.");}}
 if(code==11)receive(list);}
 void forget(){try{getContentResolver().releasePersistableUriPermission(Uri.parse(prefs.getString("folder","")),prefs.getInt("flags",1));}catch(Exception ignored){}prefs.edit().remove("folder").apply();}
 void folder(){String f=prefs.getString("folder","");if(f.isEmpty()){note("Use Choose a folder first.");return;}Uri u=Uri.parse(f);children(u,DocumentsContract.getTreeDocumentId(u));}
 void children(Uri tree,String id){new Thread(()->{ArrayList<String> labels=new ArrayList<>(),ids=new ArrayList<>();ArrayList<Boolean> dirs=new ArrayList<>();
 try(Cursor c=getContentResolver().query(DocumentsContract.buildChildDocumentsUriUsingTree(tree,id),new String[]{"document_id","_display_name","mime_type"},null,null,null)){while(c.moveToNext()&&ids.size()<500){boolean dir="vnd.android.document/directory".equals(c.getString(2));labels.add((dir?"Folder · ":"")+c.getString(1));ids.add(c.getString(0));dirs.add(dir);}
 runOnUiThread(()->{if(ids.isEmpty())note("Empty folder");else menu("Saved folder",labels.toArray(new String[0]),i->{if(dirs.get(i))children(tree,ids.get(i));else receive(Collections.singletonList(DocumentsContract.buildDocumentUriUsingTree(tree,ids.get(i))));});});}catch(Exception e){runOnUiThread(()->note("Access expired. Choose the folder again."));}}).start();}
 void receive(List<Uri> files){if(files.isEmpty())return;if(files.size()>16){note("Open up to 16 documents at a time.");return;}
 for(Uri u:files)if(u==null||!"content".equals(u.getScheme())){note("Choose a file through the system picker.");return;}
 shared=files.get(0);read(files);}
 void read(List<Uri> list){new Thread(()->{try{JSONArray all=new JSONArray();int total=0;for(Uri u:list){String n="document.txt";try(Cursor c=getContentResolver().query(u,new String[]{"_display_name"},null,null,null)){if(c!=null&&c.moveToFirst())n=c.getString(0);}
 ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream is=getContentResolver().openInputStream(u)){byte[] buf=new byte[32768];int len;while((len=is.read(buf))>0){total+=len;if(total>16000000)throw new IOException("Over 16 MB.");out.write(buf,0,len);}}
 all.put(new JSONObject().put("name",n).put("mime",getContentResolver().getType(u)).put("data",android.util.Base64.encodeToString(out.toByteArray(),2)));}
 String op=getIntent().getStringExtra("iris.action");String script="window.mobileReceive("+all.toString()+","+JSONObject.quote(op==null?"":op)+")";runOnUiThread(()->{getIntent().removeExtra("iris.action");js(script);});}catch(Exception e){runOnUiThread(()->note("Cannot read file. Try the internal picker. 16 MB shared limit."));}}).start();}
 void transfer(JSONObject o){
 new AlertDialog.Builder(this).setTitle("Open selected files in FileWorks?").setMessage("A temporary copy will be made for FileWorks.").setNegativeButton("Cancel",null).setPositiveButton("Open",(d,index)->new Thread(()->{try{
 String pkg="au.iris.fileworks";if(getPackageManager().checkSignatures(getPackageName(),pkg)!=0)throw new IOException();
 Intent i=new Intent(Intent.ACTION_SEND_MULTIPLE).setPackage(pkg).setType("application/octet-stream").addFlags(1).putExtra("iris.action",o.optString("action"));i.setClassName(pkg,pkg+".Main");
 ArrayList<Uri> uris=new ArrayList<>();ClipData cd=null;
 JSONArray list=o.getJSONArray("files");for(int j=0;j<list.length();j++){JSONObject a=list.getJSONObject(j);String id=UUID.randomUUID().toString();File f=new File(getCacheDir(),id);try(FileOutputStream str=new FileOutputStream(f)){str.write(android.util.Base64.decode(a.getString("data"),0));}
 Uri u=new Uri.Builder().scheme("content").authority("au.iris.iris.transfer").appendPath(id).appendPath(a.getString("name")).build();uris.add(u);if(cd==null)cd=ClipData.newRawUri("Files",u);else cd.addItem(new ClipData.Item(u));root.postDelayed(()->{revokeUriPermission(u,1);f.delete();},600000);}
 i.setClipData(cd);i.putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris);runOnUiThread(()->go(i));
 }catch(Exception err){runOnUiThread(()->note("Install the matching FileWorks APK and try again."));}}).start()).show();}
 WebView printPage;
 void printHtml(String h){printPage=new WebView(this);printPage.getSettings().setBlockNetworkLoads(true);printPage.getSettings().setAllowFileAccess(false);printPage.getSettings().setAllowContentAccess(false);printPage.setWebViewClient(new WebViewClient(){public void onPageFinished(WebView w,String url){((PrintManager)getSystemService(PRINT_SERVICE)).print(name,w.createPrintDocumentAdapter(name),null);}});printPage.loadDataWithBaseURL(null,h,"text/html","UTF-8",null);}
 Runnable pump=new Runnable(){public void run(){if(finished)return;if(loaded&&saving==null&&web.getUrl()!=null&&web.getUrl().startsWith(ORIGIN))web.evaluateJavascript("window.mobileQueue?.shift()||null",s->{if(s==null||s.equals("null"))return;try{JSONObject o=new JSONObject(s);if(o.has("error"))note(o.getString("error"));else if(o.has("openApp"))openApp(o.getJSONObject("openApp"));else if(o.has("nativeAction"))nativeAction(o.getString("nativeAction"));else if(o.has("native")){String cmd=o.getString("native");if("dictate".equals(cmd))primary();else if("alerts".equals(cmd))alerts();else if("tools".equals(cmd))tools();else if("google".equals(cmd))google();else if("share".equals(cmd))share();else if("openApp".equals(cmd))openApp(o.optString("pkg"),o.optString("url"));}else if(o.has("html"))printHtml(o.getString("html"));else if(iris&&o.has("files"))transfer(o);else if(o.has("print"))((PrintManager)getSystemService(PRINT_SERVICE)).print(name,web.createPrintDocumentAdapter(name),null);else save(o.getString("name"),o.getString("type"),android.util.Base64.decode(o.getString("data"),0));}catch(Exception e){note("Use the web version for this export.");}});root.postDelayed(this,650);}};
 void alerts(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},17);return;}
 menu("Notifications",new String[]{"Send local test","Daily reminder · choose time","Turn off daily reminder","Connect ntfy topic","Open topic in ntfy","Disconnect topic","Start live alerts · uses more battery","Periodic checks instead"},i->{if(i==0)Pulse.notifyMe(this,"Test received",1);if(i==1)new TimePickerDialog(this,(p,h,m)->{prefs.edit().putInt("minute",h*60+m).apply();Pulse.schedule(this);note("Daily reminder saved. Timing may vary.");},18,0,false).show();if(i==2){prefs.edit().remove("minute").apply();Pulse.schedule(this);}
 if(i==3)input("ntfy.sh topic · avoid personal data",prefs.getString("topic",""),t->{if(!t.matches("[a-zA-Z0-9_-]{6,64}")){note("Enter a valid topic.");return;}prefs.edit().putString("topic",t).putLong("since",System.currentTimeMillis()/1000).apply();Pulse.schedule(this);note("Background checks enabled. For live push, subscribe in ntfy.");});
 if(i==4){String t=prefs.getString("topic","");if(t.isEmpty())note("Connect a topic first.");else if(!tryGo(new Intent(Intent.ACTION_VIEW,Uri.parse("ntfy://ntfy.sh/"+t))))browse("https://ntfy.sh/"+t);}
 if(i==5){prefs.edit().remove("topic").apply();stopService(new Intent(this,Live.class));Pulse.schedule(this);note("App checks stopped. Unsubscribe separately in ntfy.");}
 if(i==6){if(!prefs.contains("topic"))note("Connect a topic first.");else startForegroundService(new Intent(this,Live.class));}
 if(i==7){stopService(new Intent(this,Live.class));prefs.edit().putBoolean("live",false).apply();Pulse.schedule(this);note("Live off. Periodic checks require a topic.");}});}
 PermissionRequest pendingPerm=null;
 public void onRequestPermissionsResult(int code,String[] p,int[] g){super.onRequestPermissionsResult(code,p,g);if(code==17&&g.length>0&&g[0]==0)alerts();if(code==18&&pendingPerm!=null){if(g.length>0&&g[0]==0)pendingPerm.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});else pendingPerm.deny();pendingPerm=null;}}
 public void onBackPressed(){if(web.canGoBack())web.goBack();else moveTaskToBack(true);}
 protected void onPause(){root.removeCallbacks(pump);super.onPause();}
 protected void onResume(){super.onResume();root.removeCallbacks(pump);root.postDelayed(pump,500);}
 protected void onDestroy(){finished=true;root.removeCallbacks(pump);web.destroy();super.onDestroy();}
}
