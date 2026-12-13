using System;
using System.Diagnostics;
using System.IO;
class Launch {
 [STAThread] static void Main(){
 string page=new Uri(Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"index.html")).AbsoluteUri;
 foreach(string folder in new[]{"ProgramFiles(x86)","ProgramFiles","LOCALAPPDATA"}){
 string root=Environment.GetEnvironmentVariable(folder);if(string.IsNullOrEmpty(root))continue;
 foreach(string exe in new[]{@"Microsoft\Edge\Application\msedge.exe",@"Google\Chrome\Application\chrome.exe"}){
 string path=Path.Combine(root,exe);
 if(File.Exists(path))try{Process.Start(path,"--app=\""+page+"\"");return;}catch{}
 }}
 Process.Start(page);
 }
}
