package local.freeclip.assist;
import android.app.*;
import android.os.*;
import android.content.*;
import android.widget.*;
public class Main extends Activity {
 Handler h=new Handler(Looper.getMainLooper()); TextView status,log,applied; Button toggle;
 TextView line(LinearLayout l,String text,int size){
 TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(0xff153847);t.setPadding(0,24,0,24);l.addView(t);return t;}
 Runnable update=new Runnable(){public void run(){
 if(applied!=null)applied.setText(Listen.live?Listen.gestureState:"服务已关闭，设置待同步");
 status.setText(Listen.summary());log.setText("最近交互    "+Events.latest);
 toggle.setText(Listen.live?"关闭自动监听":"开启自动监听");h.postDelayed(this,500);}};
 protected void onResume(){super.onResume();h.post(update);}
 protected void onPause(){h.removeCallbacks(update);super.onPause();}
 public void onCreate(Bundle b){
 super.onCreate(b); ScrollView v=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(54,130,54,96);v.setBackgroundColor(0xffeff7f6);v.addView(l);setContentView(v);
 line(l,"FREECLIP   /   0.11.5     本地唤醒",14).setTextColor(0xff007865);
 status=line(l,"",18);
 log=line(l,"",15);
 Button logs=new Button(this);logs.setText("日志与诊断    ›");l.addView(logs);
 logs.setOnClickListener(v1->startActivity(new Intent(this,Journal.class)));
 line(l,"佩戴耳机后双击唤醒，听到两声提示后说指令。语音唤醒仅在息屏时可用。\n摘下两只耳机后暂停。",16);
 toggle=new Button(this);l.addView(toggle);
 toggle.setOnClickListener(x->{if(Listen.live){getFileStreamPath("enabled").delete();stopService(new Intent(this,Listen.class));}else begin();});
 line(l,"唤醒灵敏度    低 — 高 · 重启监听生效",15);
 SeekBar bar=new SeekBar(this);l.addView(bar);bar.setMax(8);
 SharedPreferences p=getSharedPreferences("p",0);bar.setProgress(Math.round((.45f-p.getFloat("threshold",.10f))*20));
 bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
 public void onProgressChanged(SeekBar b,int v,boolean user){if(user)p.edit().putFloat("threshold",.45f-v*.05f).apply();}
 public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){Events.add(getNoBackupFilesDir(),"设置已更新");}});
 int mode=Listen.mode(this);
 line(l,"唤醒方式",17);
 RadioGroup modes=new RadioGroup(this);l.addView(modes);
 String[] labels={"智能切换 · 单设备耳机，双设备手机","手机监听 · 待机不占用耳机","耳机直听 · 播放音乐时改用手机","仅双击唤醒 · 待机不录音"};
 for(int k=0;k<4;k++){RadioButton rb=new RadioButton(this);rb.setId(501+k);rb.setText(labels[k]);modes.addView(rb);}
 modes.check(mode+501);
 LinearLayout options=new LinearLayout(this);options.setOrientation(1);l.addView(options);
 options.setVisibility(mode==0?0:8);
 Switch quality=new Switch(this);quality.setText("单设备播放音乐时优先音质");
 options.addView(quality);quality.setChecked(p.getBoolean("quality",true));
 quality.setOnCheckedChangeListener((view,on)->{p.edit().putBoolean("quality",on).apply();changed("音质优先设置已更新");});
 line(options,"连接数量未知时，优先使用",15);
 RadioGroup fallback=new RadioGroup(this);fallback.setOrientation(0);options.addView(fallback);
 for(int i=0;i<2;i++){RadioButton r=new RadioButton(this);r.setId(610+i);r.setText(i==0?"耳机麦克风":"手机麦克风");fallback.addView(r);}
 fallback.check(p.getBoolean("unknownPhone",false)?611:610);
 fallback.setOnCheckedChangeListener((g,id)->{p.edit().putBoolean("unknownPhone",id==611).apply();changed("未知连接收音设置已更新");});
 line(options,"连接数量未知时，上述选择优先于音质设置。使用耳机麦克风可能影响音乐音质或占用另一台设备的音频。",14);
 modes.setOnCheckedChangeListener((g,id)->{
  int m=id-501;if(m<0||m>3||m==Listen.mode(this))return;
  if(!Tap.validMode(m==3,p.getInt("tapL",0),p.getInt("tapR",1))){warn();g.check(501+Listen.mode(this));return;}
  p.edit().putInt("wakeMode",m).putBoolean("tapOnly",m==3).putBoolean(ListenMode.KEY,m!=2).apply();
  options.setVisibility(m==0?0:8);
  changed(new String[]{"已选择智能切换","已选择手机监听","已选择耳机直听","已选择仅双击"}[m]);
 });
 line(l,"双耳手势",17);
 Button preset=new Button(this);l.addView(preset);
 String[] choices={"左耳唤醒","右耳唤醒","双耳唤醒","自定义"};
 preset.setText("手势预设    "+choices[p.getInt("preset",0)]+"  ›");
 preset.setOnClickListener(v1->new AlertDialog.Builder(this).setTitle("双耳手势预设").setItems(choices,(dialog,k)->{
  int left=ListenMode.action(k,0,p.getInt("customL",0)),right=ListenMode.action(k,1,p.getInt("customR",1));
  if(!Tap.validMode(Listen.mode(this)==3,left,right)){warn();return;}
  p.edit().putInt("preset",k).putInt("tapL",left).putInt("tapR",right).apply();
  preset.setText("手势预设    "+choices[k]+"  ›");
  updateGestures(p);changed("手势预设已更新");
 }).show());
 gesture(l,p,0);gesture(l,p,1);updateGestures(p);applied=line(l,"等待耳机回读",14);
 line(l,"选择自定义可分别设置左右耳，切换预设保留上次自定义组合。",14);
 line(l,"单耳佩戴时双击唤醒。亮屏也可双击。手势会写入耳机，影响其他已连接设备。",14);
 Switch boost=new Switch(this);boost.setText("手机收音时增强弱声唤醒");boost.setTextSize(16);
 boost.setChecked(p.getBoolean("mediaBoost",true));l.addView(boost);
 boost.setOnCheckedChangeListener((button,on)->{p.edit().putBoolean("mediaBoost",on).apply();Events.add(getNoBackupFilesDir(),"设置已更新");});
 Switch speak=new Switch(this);speak.setText("文字回答未播报时，耳机自动补播");speak.setTextSize(16);
 speak.setChecked(p.getBoolean("speak",true));speak.setPadding(0,40,0,30);l.addView(speak);
 speak.setOnCheckedChangeListener((button,on)->{p.edit().putBoolean("speak",on).apply();Events.add(getNoBackupFilesDir(),"设置已更新");});
 line(l,"智能收尾 · 仅记录事件，不保存录音",15);
 
 }
 void warn(){
  Events.add(getNoBackupFilesDir(),"跳过设置，需保留唤醒手势");
  Toast.makeText(this,"仅双击模式需要至少一侧双击唤醒小爱",Toast.LENGTH_LONG).show();
 }
 final Button[] sides=new Button[2];
 void changed(String text){
  Events.add(getNoBackupFilesDir(),text);
  Listen a=Listen.current;if(a!=null)synchronized(a.gate){a.gate.notifyAll();}
 }
 void updateGestures(SharedPreferences p){
  for(int i=0;i<2;i++){
   int code=p.getInt(i==0?"tapL":"tapR",i);
   sides[i].setText((i==0?"左耳双击    ":"右耳双击    ")+(code==0?"唤醒小爱":Tap.label(code)));
   sides[i].setEnabled(p.getInt("preset",0)==3);
  }
 }
 void gesture(LinearLayout l,SharedPreferences p,int side){
  String[] names={"唤醒小爱","播放或暂停","下一首","上一首"};
  int[] codes={0,1,2,7};
  String key=side==0?"tapL":"tapR",label=side==0?"左耳双击":"右耳双击";
  int index=side;
  for(int k=0;k<4;k++)if(p.getInt(key,side)==codes[k])index=k;
  Button b=sides[side]=new Button(this);b.setText(label+"    "+names[index]);l.addView(b);
  b.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(label).setItems(names,(d,k)->{
    if(!Tap.validMode(p.getBoolean("tapOnly",false),side==0?codes[k]:p.getInt("tapL",0),side==1?codes[k]:p.getInt("tapR",1))){warn();return;}
    p.edit().putInt(key,codes[k]).putInt(side==0?"customL":"customR",codes[k]).apply();b.setText(label+"    "+names[k]);
    Events.add(getNoBackupFilesDir(),"手势设置已更新");
  }).show());
 }
 void begin(){
 if(checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=0||checkSelfPermission("android.permission.RECORD_AUDIO")!=0){
 requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT","android.permission.RECORD_AUDIO","android.permission.POST_NOTIFICATIONS"},1);return;}
 startForegroundService(new Intent(this,Listen.class));}
 public void onRequestPermissionsResult(int code,String[] names,int[] results){if(results.length>=2&&results[0]==0&&results[1]==0)begin();}
}



