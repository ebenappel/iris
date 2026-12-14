using System;
using System.IO;
using System.Drawing;
using System.Windows.Forms;
using System.Diagnostics;
using System.Speech.Recognition;
using System.Speech.Synthesis;
using System.Text.RegularExpressions;
using System.Runtime.InteropServices;
class Iris:Form{
 const string url="https://ebenappel.github.io/iris/";
 NotifyIcon tray=new NotifyIcon(); SpeechRecognitionEngine engine; SpeechSynthesizer voice; DateTime until; Button mic; TextBox input=new TextBox(); Label state=new Label();bool quit;
 [DllImport("user32.dll")] static extern bool RegisterHotKey(IntPtr w,int id,uint mods,uint key);
 [DllImport("user32.dll")] static extern bool UnregisterHotKey(IntPtr w,int id);
 [STAThread] static void Main(){Application.EnableVisualStyles();Application.Run(new Iris());}
 void Open(string u){try{Process.Start(new ProcessStartInfo(u){UseShellExecute=true});}catch{state.Text="Could not open the browser.";}}
 void Restore(){Show();WindowState=FormWindowState.Normal;Activate();input.Focus();}
 protected override void WndProc(ref Message m){if(m.Msg==0x312)Restore();base.WndProc(ref m);}
 Button Add(string label,Action action){Button b=new Button{Text=label,Size=new Size(204,50),FlatStyle=FlatStyle.Flat,BackColor=Color.FromArgb(28,35,54),ForeColor=Color.White};b.FlatAppearance.BorderColor=Color.FromArgb(56,68,96);b.Click+=(s,e)=>action();Controls[0].Controls.Add(b);return b;}
 Iris(){Text="Iris 4.0.0";Icon=Icon.ExtractAssociatedIcon(Application.ExecutablePath);BackColor=Color.FromArgb(9,12,20);ForeColor=Color.White;Font=new Font("Segoe UI",11);ClientSize=new Size(490,700);StartPosition=FormStartPosition.CenterScreen;
 var flow=new FlowLayoutPanel{Dock=DockStyle.Fill,Padding=new Padding(22),AutoScroll=true};Controls.Add(flow);
 flow.Controls.Add(new Label{Text="Iris 4.0  /  Desktop",Font=new Font("Segoe UI",20,FontStyle.Bold),Size=new Size(420,52)});
 state.Size=new Size(420,60);state.Text="Voice off. Ctrl + Alt + I brings Iris back. Close to minimise to the tray.";state.ForeColor=Color.FromArgb(56,189,248);flow.Controls.Add(state);
 input.Width=414;input.Multiline=true;input.Height=64;input.BackColor=Color.FromArgb(20,25,38);input.ForeColor=Color.White;flow.Controls.Add(input);
 Add("Run command in Iris",()=>RunCommand(input.Text)).BackColor=Color.FromArgb(109,40,217);
 Add("Writing check",()=>{if(input.Text.Length==0){Open(url+"#write");return;}string t=input.Text;
 foreach(var pair in new[]{"teh:the","recieve:receive","definately:definitely","adress:address","alot:a lot","thier:their","color:colour","favorite:favourite","organize:organise","dont:don't","im:I'm","ive:I've","doesnt:doesn't","isnt:isn't","wierd:weird","seperate:separate","becuase:because","in order to:to","due to the fact that:because"}){var v=pair.Split(':');t=Regex.Replace(t,@"\b"+v[0]+@"\b",v[1],RegexOptions.IgnoreCase);}
 t=Regex.Replace(t,@"\b(the|of|and|it|is|to) +\1\b","$1",RegexOptions.IgnoreCase);t=Regex.Replace(t,@"\bi\b","I");t=Regex.Replace(t,@"(^|[.!?]\s+)([a-z])",m=>m.Value.ToUpperInvariant());
 if(t==input.Text)state.Text="No simple fixes found. Use WattleWrite for full checks.";else if(MessageBox.Show(t.Substring(0,Math.Min(t.Length,1500))+(t.Length>1500?"\n[Preview truncated]":"")+"\n\nApply changes to the text box?","Local writing suggestions",MessageBoxButtons.YesNo)==DialogResult.Yes){input.SelectAll();input.SelectedText=t;state.Text="Applied locally. Ctrl+Z to undo.";}});
 mic=Add("Start listening",Toggle);
 Add("Weather (Greenway ACT)",()=>Ask("What's the weather in Greenway?"));
 Add("WattleWrite",()=>Open("https://ebenappel.github.io/wattlewrite/"));
 Add("FileWorks",()=>Open(url+"fileworks/"));
 Add("CineVault",()=>Open("https://ebenappel.github.io/cinevault/"));
 Add("Open Iris",()=>Open(url));
 Add("Gmail",()=>Open("https://mail.google.com/mail/u/0/#inbox"));
 Add("Google Calendar",()=>Open("https://calendar.google.com/"));
 Add("Google Drive",()=>Open("https://drive.google.com/"));
 Add("Google Maps",()=>Open("https://www.google.com/maps/"));
 Add("Paste clipboard text",()=>{if(Clipboard.ContainsText())input.Text=Clipboard.GetText();});
 Add("Read text aloud",()=>{try{if(voice==null)voice=new SpeechSynthesizer();voice.SpeakAsyncCancelAll();voice.SpeakAsync(input.Text);}catch{state.Text="Check Windows speech settings.";}});
 Add("Hide to tray",Hide);Add("Quit Iris",Exit);
 tray.Text="Iris 4.0";tray.Icon=Icon;tray.Visible=true;tray.DoubleClick+=(s,e)=>Restore();tray.ContextMenuStrip=new ContextMenuStrip();tray.ContextMenuStrip.Items.Add("Show Iris",null,(s,e)=>Restore());tray.ContextMenuStrip.Items.Add("Toggle listening",null,(s,e)=>Toggle());tray.ContextMenuStrip.Items.Add("Quit",null,(s,e)=>Exit());
 Shown+=(s,e)=>{if(!RegisterHotKey(Handle,1,3,73))state.Text="Shortcut unavailable. Double-click the tray icon.";};
 FormClosing+=(s,e)=>{if(!quit&&e.CloseReason==CloseReason.UserClosing){e.Cancel=true;Hide();}else{Stop();UnregisterHotKey(Handle,1);tray.Dispose();if(voice!=null)voice.Dispose();}};}
 void Exit(){quit=true;Close();}
 void Ask(string t){if(t.Length>1500){state.Text="Use Files for longer text.";return;}Open(url+"#cmd="+Uri.EscapeDataString(t));}
 void RunCommand(string raw){string t=(raw??"").Trim();if(t.Length==0){Open(url);return;}
 string low=t.ToLowerInvariant().TrimEnd('.','!','?');
 if(low=="open wattlewrite"||low=="wattlewrite"){Open("https://ebenappel.github.io/wattlewrite/");return;}
 if(low=="open fileworks"||low=="open file works"||low=="fileworks"){Open(url+"fileworks/");return;}
 if(low=="open cinevault"||low=="cinevault"){Open("https://ebenappel.github.io/cinevault/");return;}
 if(low=="open gmail"||low=="gmail"){Open("https://mail.google.com/mail/u/0/#inbox");return;}
 if(low=="open calendar"||low=="calendar"){Open("https://calendar.google.com/");return;}
 if(low=="open drive"||low=="drive"){Open("https://drive.google.com/");return;}
 if(low.StartsWith("maps to ")||low.StartsWith("directions to ")){Open("https://www.google.com/maps/search/?api=1&query="+Uri.EscapeDataString(t.Substring(t.IndexOf("to ")+3)));return;}
 if(low=="open maps"||low=="maps"){Open("https://www.google.com/maps/");return;}
 Ask(t);}
 void Stop(){if(engine!=null){var old=engine;engine=null;old.RecognizeAsyncCancel();old.Dispose();}mic.Text="Start listening";state.Text="Voice off";tray.Text="Iris 4.0";until=DateTime.MinValue;}
 void Toggle(){if(engine!=null){Stop();return;}try{
 var info=System.Linq.Enumerable.First(SpeechRecognitionEngine.InstalledRecognizers(),x=>x.Culture.TwoLetterISOLanguageName=="en");
 engine=new SpeechRecognitionEngine(info);engine.LoadGrammar(new DictationGrammar());engine.SetInputToDefaultAudioDevice();
 engine.SpeechRecognized+=(s,e)=>{if(e.Result.Confidence>=0.45)BeginInvoke((Action)(()=>Hear(e.Result.Text)));};engine.RecognizeAsync(RecognizeMode.Multiple);mic.Text="Stop listening";state.Text=tray.Text="Listening for Hi Iris";}catch{Stop();state.Text="Allow desktop microphone access and install English speech in Windows Settings.";}}
 void Hear(string t){if(engine==null)return;var m=Regex.Match(t,@"^(hi|high|hey|hello) (iris|irish)\b[,.! ]*(.*)",RegexOptions.IgnoreCase);if(!m.Success&&DateTime.Now>until)return;if(m.Success)t=m.Groups[3].Value;until=DateTime.Now.AddSeconds(30);if(t==""){System.Media.SystemSounds.Asterisk.Play();state.Text="Listening for 30 seconds";return;}
 string low=t.ToLower().Trim(' ','.','!');
 if(low=="stop listening"||low=="goodbye"){Stop();return;}
 input.Text=t;RunCommand(t);}
}
