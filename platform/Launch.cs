using System;
using System.Diagnostics;
using System.IO;
class Launch {
 static string TargetFor(string arg){
  if(string.IsNullOrWhiteSpace(arg))return null;
  string a=arg.Trim();
  if(a.StartsWith("wattle://",StringComparison.OrdinalIgnoreCase)){
   string host=a.Substring(9).Trim('/').ToLowerInvariant();
   if(host.StartsWith("wattlewrite"))return "https://ebenappel.github.io/wattlewrite/";
   if(host.StartsWith("fileworks"))return "https://ebenappel.github.io/iris/fileworks/";
   if(host.StartsWith("cinevault"))return "https://ebenappel.github.io/cinevault/";
   if(host.StartsWith("iris"))return null;
  }
  switch(a.ToLowerInvariant()){
   case "wattlewrite":return "https://ebenappel.github.io/wattlewrite/";
   case "fileworks":return "https://ebenappel.github.io/iris/fileworks/";
   case "cinevault":return "https://ebenappel.github.io/cinevault/";
   case "gmail":return "https://mail.google.com/mail/u/0/#inbox";
   case "calendar":return "https://calendar.google.com/";
   case "drive":return "https://drive.google.com/";
   case "maps":return "https://www.google.com/maps/";
   case "wattlesuite":return "https://ebenappel.github.io/wattlesuite/install/";
  }
  return null;
 }
 [STAThread] static void Main(string[] args){
  string basePage=new Uri(Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"index.html")).AbsoluteUri;
  string target=basePage;
  if(args!=null&&args.Length>0){
   string mapped=TargetFor(args[0]);
   if(mapped!=null)target=mapped;
   else if(args[0].StartsWith("--cmd=",StringComparison.OrdinalIgnoreCase))target=basePage+"#cmd="+Uri.EscapeDataString(args[0].Substring(6));
   else if(args[0].StartsWith("mailto:",StringComparison.OrdinalIgnoreCase)||args[0].StartsWith("https://",StringComparison.OrdinalIgnoreCase)){Process.Start(new ProcessStartInfo(args[0]){UseShellExecute=true});return;}
  }
  foreach(string folder in new[]{"ProgramFiles(x86)","ProgramFiles","LOCALAPPDATA"}){
   string root=Environment.GetEnvironmentVariable(folder);if(string.IsNullOrEmpty(root))continue;
   foreach(string exe in new[]{@"Microsoft\Edge\Application\msedge.exe",@"Google\Chrome\Application\chrome.exe"}){
    string path=Path.Combine(root,exe);
    if(File.Exists(path))try{Process.Start(path,"--app=\""+target+"\"");return;}catch{}
   }
  }
  Process.Start(new ProcessStartInfo(target){UseShellExecute=true});
 }
}
