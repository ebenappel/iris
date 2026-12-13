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
 Button Add(string label,Action action){Button b=new Button{Text=label,Size=new Size(204,52),FlatStyle=FlatStyle.Flat,BackColor=Color.FromArgb(49,56,89),ForeColor=Color.White};b.Click+=(s,e)=>action();Controls[0].Controls.Add(b);return b;}
 Iris(){Text="Iris 3.3.0";Icon=Icon.ExtractAssociatedIcon(Application.ExecutablePath);BackColor=Color.FromArgb(16,20,42);ForeColor=Color.White;Font=new Font("Segoe UI",11);ClientSize=new Size(490,660);StartPosition=FormStartPosition.CenterScreen;
 var flow=new FlowLayoutPanel{Dock=DockStyle.Fill,Padding=new Padding(22),AutoScroll=true};Controls.Add(flow);
 flow.Controls.Add(new Label{Text="Iris  /  Desktop",Font=new Font("Segoe UI",20,FontStyle.Bold),Size=new Size(420,55)});
 state.Size=new Size(420,65);state.Text="Voice off. Ctrl + Alt + I brings Iris back. Close to minimise to the tray.";state.ForeColor=Color.Aquamarine;flow.Controls.Add(state);
 input.Width=414;input.Multiline=true;input.Height=65;flow.Controls.Add(input);
 Add("Review in Iris",()=>Ask(input.Text)).BackColor=Color.FromArgb(92,63,170);
 Add("Writing check",()=>{if(input.Text.Length==0){Open(url+"#write");return;}string t=input.Text;
 foreach(var pair in new[]{"teh:the","recieve:receive","definately:definitely","adress:address","alot:a lot","thier:their","color:colour","favorite:favourite","organize:organise","dont:don't","im:I'm","ive:I've","doesnt:doesn't","isnt:isn't","wierd:weird","seperate:separate","becuase:because","in order to:to","due to the fact that:because"}){var v=pair.Split(':');t=Regex.Replace(t,@"\b"+v[0]+@"\b",v[1],RegexOptions.IgnoreCase);}
 t=Regex.Replace(t,@"\b(the|of|and|it|is|to) +\1\b","$1",RegexOptions.IgnoreCase);t=Regex.Replace(t,@"\bi\b","I");t=Regex.Replace(t,@"(^|[.!?]\s+)([a-z])",m=>m.Value.ToUpperInvariant());
 if(t==input.Text)state.Text="No simple fixes found. Use the web writing pad for more checks.";else if(MessageBox.Show(t.Substring(0,Math.Min(t.Length,1500))+(t.Length>1500?"\n[Preview truncated]":"")+"\n\nApply changes to the text box?","Local writing suggestions",MessageBoxButtons.YesNo)==DialogResult.Yes){input.SelectAll();input.SelectedText=t;state.Text="Applied locally. Ctrl+Z to undo.";}});
 Add("WattleWrite",()=>Open("https://ebenappel.github.io/wattlewrite/"));Add("Google tools",()=>Open(url+"#google"));
 mic=Add("Start listening",Toggle);
 Add("Open Iris",()=>Open(url));Add("Files and converters",()=>Open(url+"#files"));Add("FileWorks",()=>Open(url+"fileworks/"));Add("CineVault",()=>Open("https://ebenappel.github.io/cinevault/"));
 Add("Paste clipboard text",()=>{if(Clipboard.ContainsText())input.Text=Clipboard.GetText();});
 Add("Read text aloud",()=>{try{if(voice==null)voice=new SpeechSynthesizer();voice.SpeakAsyncCancelAll();voice.SpeakAsync(input.Text);}catch{state.Text="Check Windows speech settings.";}});
 Add("Open or merge text",()=>{using(var dlg=new OpenFileDialog{Multiselect=true,Filter="Text files|*.txt;*.md;*.json;*.csv;*.html;*.log"}){if(dlg.ShowDialog()==DialogResult.OK)try{if(input.Text.Length>0&&MessageBox.Show("Replace the current text?","Iris",MessageBoxButtons.YesNo)!=DialogResult.Yes)return;long size=0;foreach(string path in dlg.FileNames)size+=new FileInfo(path).Length;if(size>4000000)throw new Exception("Use FileWorks for larger files.");input.Text=string.Join(Environment.NewLine,Array.ConvertAll(dlg.FileNames,path=>File.ReadAllText(path)));state.Text="Loaded locally. Save a copy when ready.";}catch(Exception err){state.Text=err.Message;}}});
 Add("Save text copy",()=>{using(var dlg=new SaveFileDialog{Filter="Plain text|*.txt|Markdown|*.md",FileName="Iris-copy",OverwritePrompt=true}){if(dlg.ShowDialog()==DialogResult.OK)try{File.WriteAllText(dlg.FileName,input.Text);state.Text="Saved locally.";}catch(Exception err){state.Text=err.Message;}}});
 Add("Hide to tray",Hide);Add("Quit Iris",Exit);
 tray.Text="Iris";tray.Icon=Icon;tray.Visible=true;tray.DoubleClick+=(s,e)=>Restore();tray.ContextMenuStrip=new ContextMenuStrip();tray.ContextMenuStrip.Items.Add("Show Iris",null,(s,e)=>Restore());tray.ContextMenuStrip.Items.Add("Toggle listening",null,(s,e)=>Toggle());tray.ContextMenuStrip.Items.Add("Quit",null,(s,e)=>Exit());
 Shown+=(s,e)=>{if(!RegisterHotKey(Handle,1,3,73))state.Text="Shortcut unavailable. Double-click the tray icon.";};
 FormClosing+=(s,e)=>{if(!quit&&e.CloseReason==CloseReason.UserClosing){e.Cancel=true;Hide();}else{Stop();UnregisterHotKey(Handle,1);tray.Dispose();if(voice!=null)voice.Dispose();}};}
 void Exit(){quit=true;Close();}
 void Ask(string t){if(t.Length>1500){state.Text="Use Files for longer text.";return;}Open(url+"#voice="+Uri.EscapeDataString(t));}
 void Stop(){if(engine!=null){var old=engine;engine=null;old.RecognizeAsyncCancel();old.Dispose();}mic.Text="Start listening";state.Text="Voice off";tray.Text="Iris";until=DateTime.MinValue;}
 void Toggle(){if(engine!=null){Stop();return;}try{
 var info=System.Linq.Enumerable.First(SpeechRecognitionEngine.InstalledRecognizers(),x=>x.Culture.TwoLetterISOLanguageName=="en");
 engine=new SpeechRecognitionEngine(info);engine.LoadGrammar(new DictationGrammar());engine.SetInputToDefaultAudioDevice();
 engine.SpeechRecognized+=(s,e)=>{if(e.Result.Confidence>=0.45)BeginInvoke((Action)(()=>Hear(e.Result.Text)));};engine.RecognizeAsync(RecognizeMode.Multiple);mic.Text="Stop listening";state.Text=tray.Text="Listening for Hi Iris";}catch{Stop();state.Text="Allow desktop microphone access and install English speech in Windows Settings.";}}
 void Hear(string t){if(engine==null)return;var m=Regex.Match(t,@"^(hi|high|hey|hello) (iris|irish)\b[,.! ]*(.*)",RegexOptions.IgnoreCase);if(!m.Success&&DateTime.Now>until)return;if(m.Success)t=m.Groups[3].Value;until=DateTime.Now.AddSeconds(30);if(t==""){System.Media.SystemSounds.Asterisk.Play();state.Text="Listening for 30 seconds";return;}
 switch(t.ToLower().Trim(' ','.','!')){case "stop listening":case "goodbye":Stop();break;case "open fileworks":case "open file works":Open(url+"fileworks/");break;case "open iris":Open(url);break;case "open cinevault":Open("https://ebenappel.github.io/cinevault/");break;default:input.Text=t;Ask(t);break;}}
}
