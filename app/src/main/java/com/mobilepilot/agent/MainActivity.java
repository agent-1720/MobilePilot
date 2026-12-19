package com.mobilepilot.agent;
import android.app.*;import android.os.*;import android.content.*;import android.content.pm.*;import android.provider.Settings;import android.widget.*;import android.view.*;import java.util.*;
public class MainActivity extends Activity {
 void mailAlias(){
    LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);
    EditText name=new EditText(this),email=new EditText(this);
    name.setHint("Spoken name");email.setHint("Full email address");
    fields.addView(name);fields.addView(email);
    new AlertDialog.Builder(this).setTitle("Gmail recipient on this phone").setView(fields)
      .setMessage("Save one address per spoken name. Saving again replaces that name. Explicit send requests can send immediately.")
      .setPositiveButton("Save",(d,w)->{
        String n=TaskRequest.aliasKey(name.getText().toString()),e=email.getText().toString().trim();
        if(n.isEmpty()||!TaskRequest.address(e)){toast("Check name and email address");return;}
        getSharedPreferences("mailNames",0).edit().putString(n,e).apply();toast(n+" → "+e);
      }).setNeutralButton("Forget name",(d,w)->getSharedPreferences("mailNames",0).edit().remove(TaskRequest.aliasKey(name.getText().toString())).apply())
      .setNegativeButton("Cancel",null).show();
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
    super.onActivityResult(request,result,data);
    if(request!=400||result!=RESULT_OK||data==null||data.getData()==null)return;
    toast("Importing model…");
    new Thread(()->{
        boolean ok=NativeAgent.install(getApplicationContext(),data.getData());
        ui.post(()->toast(ok?"Model copied · tested on first use":"Import failed · check model and storage"));
    }).start();
 }
 GatewaySettings gateway;
 @Override protected void onDestroy(){if(gateway!=null)gateway.cancel();super.onDestroy();}
 TextView status,scopeText; EditText key,routerKey,groqKey; Spinner mode,pace; CheckBox gpu; EditText prefs; final Handler ui=new Handler(Looper.getMainLooper());
 final ArrayList<String> packages=new ArrayList<>(),labels=new ArrayList<>();final LinkedHashSet<String> chosen=new LinkedHashSet<>();
 final Runnable ticker=new Runnable(){public void run(){refresh();ui.postDelayed(this,1000);}};
 void text(LinearLayout l,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(0xff17243a);l.addView(t);}
 void button(LinearLayout l,String s,Runnable r){Button b=new Button(this);b.setText(s);b.setOnClickListener(v->r.run());l.addView(b);}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);ScrollView scroll=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(32,72,32,32);l.setBackgroundColor(0xfff5f7fa);scroll.addView(l);setContentView(scroll);
 text(l,"MobilePilot",36);text(l,"5.0.1 · Voice and screen control",18);text(l,"Choose which apps I can see. Say the full task or type it from the pointer.",16);
 status=new TextView(this);status.setTextSize(16);l.addView(status);
 key=new EditText(this);key.setHint("Gemini API key");key.setInputType(129);key.setSaveEnabled(false);key.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);key.setTextColor(0xff142033);l.addView(key);
 groqKey=new EditText(this);groqKey.setHint("Groq API key (gsk_…)");groqKey.setInputType(129);groqKey.setSaveEnabled(false);
 groqKey.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);l.addView(groqKey);
 loadApps();button(l,"Enable device control",()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
 scopeText=new TextView(this);scopeText.setTextSize(15);l.addView(scopeText);button(l,"Choose apps for live control",()->choose());
 text(l,"Control mode",17);
 mode=new Spinner(this);
 mode.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{
    "Gemini 3.8 Live + Flash","Gemini 3.8 Flash · on demand","Qwen3-VL 8B · OpenRouter","Groq · Whisper + Qwen 3.8","Native offline · optional Gemma","Ollama · Qwen3-VL 2B","OpenAI · Advanced"}));
 l.addView(mode);mode.setSelection(6);
 gateway=new GatewaySettings(this);l.addView(gateway);
 button(l,"Set Gmail recipient name",this::mailAlias);
 LinearLayout models=new LinearLayout(this);models.setOrientation(1);l.addView(models);
 button(models,"Import optional Gemma 3 1B .task",()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),400));
 routerKey=new EditText(this);routerKey.setHint("OpenRouter API key for Qwen");routerKey.setInputType(129);
 routerKey.setSaveEnabled(false);routerKey.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
 routerKey.setVisibility(View.GONE);l.addView(routerKey);
 TextView description=new TextView(this);description.setTextSize(14);description.setTextColor(0xff374961);l.addView(description);
 mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
    public void onNothingSelected(AdapterView<?> parent){}
    public void onItemSelected(AdapterView<?> parent,View item,int position,long id){
        if(gpu!=null)gpu.setVisibility(position==4?View.GONE:View.VISIBLE);if(prefs!=null)prefs.setVisibility(position==4?View.GONE:View.VISIBLE);
        key.setVisibility(position>=3?View.GONE:View.VISIBLE);groqKey.setVisibility(position==3?View.VISIBLE:View.GONE);
        routerKey.setVisibility(position==2?View.VISIBLE:View.GONE);
        gateway.setVisibility(position==6?View.VISIBLE:View.GONE);models.setVisibility(position==4?View.VISIBLE:View.GONE);
        description.setText(position==6?"Terra plans from the current app and checks results. Astra can help when a step stalls. Turn off Live for Android on-device speech. Cloud planning can incur API charges.":position==5?"Run Ollama on this phone at 127.0.0.1:11434 and pull qwen3-vl:2b. Offline speech and typed commands. No cloud fallback.":position==4?"Android offline speech and Accessibility controls. Try Scroll to Notifications or Open Blinkit and search for milk. Use Type if offline speech is unavailable. Say Read screen for offline OCR. Import a trusted Gemma 3 1B .task for extra navigation and screen questions.":position==3?"Groq receives speech clips and, when needed, selected app screenshots and UI text. No Gemini key required.":position==2?"Gemini transcribes your voice. OpenRouter and its Qwen provider receive task screens and text. Both keys are needed.":
            position==1?"Gemini transcribes speech. Local controls run first; AI images are sent only when reasoning is needed.":
            "Gemini receives voice and a continuous stream of selected app images. Flash can continue interrupted tasks.");
    }
 });
 text(l,"Action speed",16);pace=new Spinner(this);pace.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Deliberate","Balanced","Fast"}));pace.setSelection(2);l.addView(pace);
 gpu=new CheckBox(this);gpu.setText("GPU screen resizing (CPU fallback)");gpu.setChecked(true);l.addView(gpu);
 prefs=new EditText(this);prefs.setHint("Optional preferences, e.g. explain dates in English");prefs.setMaxLines(3);prefs.setSaveEnabled(false);prefs.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(300)});l.addView(prefs);
 button(l,"Start agent",()->startLive());button(l,"Stop agent",()->{stopService(new Intent(this,UniversalLiveService.class));stopService(new Intent(this,LiveVoiceService.class));if(PilotService.instance!=null)PilotService.instance.stop();refresh();});
 text(l,"Try “Open Clock and go to Timer” or “Open Calendar and explain this week”.",16);
 text(l,"Drag the pointer to move it. Tap for controls or the last result. Hold to stop a task. × ends the session. Mute pauses the microphone.",14);
 text(l,"An explicit send can send mail or chat messages immediately. Numbered chats count visible titles from the top. Restricted or ambiguous actions can stop the task. Avoid private screens. API charges may apply. Sessions last up to 9 minutes.",14);
 button(l,"Optional Instagram recorder",()->startActivity(new Intent(this,TrainerActivity.class)));refreshScope();}
 void loadApps(){PackageManager pm=getPackageManager();List<ResolveInfo> list=pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0);list.sort(new ResolveInfo.DisplayNameComparator(pm));Set<String> seen=new HashSet<>();for(ResolveInfo r:list){String p=r.activityInfo.packageName;if(p.equals(getPackageName())||PilotService.blocked(p)||!seen.add(p))continue;packages.add(p);labels.add(r.loadLabel(pm).toString()+" · "+p);}if(packages.contains("com.instagram.android"))chosen.add("com.instagram.android");}
 void refreshScope(){scopeText.setText(chosen.isEmpty()?"No apps selected":chosen.size()+" app(s) selected · control restricted to these apps");}
 void choose(){if(UniversalLiveService.instance!=null){toast("Stop the session before changing apps.");return;}if(packages.isEmpty()){toast("No eligible apps found.");return;}boolean[] checked=new boolean[packages.size()];for(int i=0;i<checked.length;i++)checked[i]=chosen.contains(packages.get(i));new AlertDialog.Builder(this).setTitle("Allow selected app screens").setMultiChoiceItems(labels.toArray(new String[0]),checked,(d,i,c)->checked[i]=c).setNegativeButton("Cancel",null).setPositiveButton("Apply",(d,w)->{chosen.clear();for(int i=0;i<checked.length;i++)if(checked[i])chosen.add(packages.get(i));refreshScope();}).show();}
 @Override protected void onResume(){super.onResume();ui.removeCallbacks(ticker);ui.post(ticker);}
 @Override protected void onPause(){ui.removeCallbacks(ticker);super.onPause();}
 void refresh(){if(status!=null)status.setText(PilotService.instance==null?"Device control: disabled":UniversalLiveService.instance==null?(mode!=null&&mode.getSelectedItemPosition()==6?"Device control enabled":"Ready · "+NativeAgent.status(this)):UniversalLiveService.instance.connected?(UniversalLiveService.instance.openai?"Agent active · "+UniversalLiveService.instance.voiceStatus:"Live agent active"):"Connecting…");}
 void startLive(){if(TrainerActivity.recorder!=null){toast("Finish or discard the training session first.");return;}if(Build.VERSION.SDK_INT<34){toast("Android 14 or later is required for window-only capture.");return;}if(PilotService.instance==null){toast("Enable device control first.");return;}if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},81);return;}if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},82);return;}boolean openai=mode.getSelectedItemPosition()==6;
 if(openai&&!gateway.valid())return;
 String server=openai?gateway.url():"";boolean audio=openai&&gateway.live.isChecked(),video=audio&&gateway.video.isChecked();
 boolean ollama=mode.getSelectedItemPosition()==5;boolean local=ollama||mode.getSelectedItemPosition()==4;boolean groq=mode.getSelectedItemPosition()==3;
 String k=openai?gateway.token():local?"":(groq?groqKey:key).getText().toString().trim();
 if(groq&&!k.matches("gsk_[A-Za-z0-9_-]+")){toast("Enter a Groq Console key beginning gsk_");return;}
 if(!local&&!groq&&!openai&&(k.isEmpty()||k.startsWith("sk-")||k.startsWith("gsk_")||k.startsWith("xai-"))){toast("Enter your Gemini API key.");return;}if(chosen.isEmpty()){toast("Choose at least one app.");return;}if(UniversalLiveService.instance!=null){toast("Session already active.");return;}ArrayList<String> apps=new ArrayList<>(chosen);int selected=mode.getSelectedItemPosition();boolean useFreefall=selected!=0;
 String extraKey=selected==2?routerKey.getText().toString().trim():"";
 if(selected==2&&(extraKey.isEmpty()||extraKey.equals(k))){toast("Enter a separate OpenRouter key for Qwen.");return;}
 if(extraKey.contains("\\n")||extraKey.contains("\\r")||!extraKey.matches("[ -~]*")){toast("Check OpenRouter key");return;}
 String sharing=openai?("Using "+server+". Your gateway and OpenAI can receive commands, app names, preferences, UI text and selected window images during planning. "+(audio?"OpenAI receives live microphone audio, including possible background speech."+(video?" Live can also see selected task images.":"")+" Mute silences audio. End the session to stop Live billing. If Live fails, voice switches to Android on-device recognition.":"Speech recognition runs on this device. Cloud planning stays enabled.")):ollama?"Only start with your own trusted Ollama server running. Selected app screenshots, chat content during text tasks, UI labels and commands may go to the local process on port 11434. Voice uses Android offline recognition. Explicit send requests run immediately. Stop cancels the task. × ends the 9-minute session.":local?"MobilePilot processes commands on your phone with Android on-device speech and selected app accessibility controls. Read screen takes one temporary screenshot of the selected window for offline text recognition. Optional Gemma reads UI labels locally. Explicit send commands can send emails and messages immediately. Numbered chats count visible conversation titles from the top. Saved email names are local to this app. Stop cancels the task. × ends the 9-minute session.":groq?"Groq receives detected speech clips, including possible background speech. For cloud planning it receives commands, preferences, selected app names, task screenshots and UI labels.":selected==2?"Google receives microphone audio for transcription. OpenRouter and its model provider receive task screenshots, app labels, UI data, preferences and requests.":
    selected==1?"Google receives microphone audio, requests, preferences, selected app labels, UI data and task screenshots.":
    "Google receives microphone audio, requests, preferences, UI data and continuous images of selected app windows, including while muted.";
 new AlertDialog.Builder(this).setTitle("Start hands-free control?").setMessage(local?sharing:sharing+
    " Selected chat screens may be analyzed by your chosen AI provider during text tasks. Explicit send requests dispatch messages without per-step confirmation. Avoid sensitive screens. Stop cancels the task. × ends sharing. Up to 9 minutes. API charges may apply.").setNegativeButton("Cancel",null).setPositiveButton("Start",(d,w)->{try{stopService(new Intent(this,LiveVoiceService.class));startForegroundService(new Intent(this,UniversalLiveService.class).setAction("start").putExtra("gateway",server).putExtra("live_audio",audio).putExtra("live_video",video).putExtra("ollama",ollama).putExtra("local",local).putExtra("groq",groq).putExtra("api_key",k).putStringArrayListExtra("scope",apps).putExtra("freefall",useFreefall).putExtra("gpu_resize",gpu.isChecked()).putExtra("router_key",extraKey).putExtra("prefs",prefs.getText().toString().trim()).putExtra("pace",new int[]{800,380,185}[pace.getSelectedItemPosition()]));}catch(Exception e){toast("Cannot start live agent.");}}).show();}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==81||r==82){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)startLive();else toast("Permission required.");}}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}
