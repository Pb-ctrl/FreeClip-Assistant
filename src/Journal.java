package local.freeclip.assist;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.concurrent.*;
import local.freeclip.assist.Events.Row;

public class Journal extends Activity {
 final Handler handler=new Handler(Looper.getMainLooper());
 final ExecutorService io=Executors.newSingleThreadExecutor();
 final String[] tabs={"交互记录","运行日志","异常","统计"},levels={"DEBUG","INFO","WARN","ERROR","FATAL"};
 final boolean[] mods=new boolean[Report.labels.length],lv=new boolean[levels.length];
 final String[] times={"近 5 分钟","近 30 分钟","今天","近 24 小时","近 7 天","自定义"};
 int tab,period=2,revision;long begin,end;
 volatile boolean visible,working;
 boolean freeze;long last=-1;
 EditText search;TextView health;ListView list;Button range,hold;
 List<Row> data=Collections.emptyList(),filtered=Collections.emptyList(),exportRows;
 String exportText;
 List<Report.Turn> turns=new ArrayList<>();
 String[] titles={};int[] colors={};
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density);}
 LinearLayout box(boolean vertical){
  LinearLayout b=new LinearLayout(this);b.setOrientation(vertical?1:0);return b;
 }
 Button button(LinearLayout parent,String s,View.OnClickListener click){
  Button b=new Button(this);b.setText(s);b.setTextSize(14);b.setTextColor(0xff075e55);b.setAllCaps(false);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(3),0,dp(3),0);
  parent.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));b.setOnClickListener(click);return b;
 }
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void refresh(){revision++;last=-1;load();}
 void choose(String name,String[] items,boolean[] flags){
  boolean[] copy=flags.clone();
  new AlertDialog.Builder(this).setTitle(name+" · 不选即全部").setMultiChoiceItems(items,copy,(d,i,v)->copy[i]=v)
    .setPositiveButton("应用",(d,i)->{System.arraycopy(copy,0,flags,0,copy.length);refresh();})
    .setNeutralButton("全部",(d,i)->{Arrays.fill(flags,false);refresh();}).show();
 }
 void chooseTime(){
  new AlertDialog.Builder(this).setItems(times,(d,i)->{
   if(i!=5){period=i;range.setText(times[i]);refresh();return;}
   LinearLayout v=box(true);EditText a=new EditText(this),b=new EditText(this);
   a.setHint("开始 yyyy-MM-dd HH:mm");b.setHint("结束 yyyy-MM-dd HH:mm");v.addView(a);v.addView(b);
   new AlertDialog.Builder(this).setTitle("本地时间范围").setView(v).setPositiveButton("应用",(dlg,n)->{
    try{
     DateTimeFormatter f=DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT);
     long x=LocalDateTime.parse(a.getText(),f).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
     long y=LocalDateTime.parse(b.getText(),f).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()+59999;
     if(y<x)throw new IllegalArgumentException();begin=x;end=y;period=5;range.setText(times[5]);refresh();
    }catch(Exception bad){toast("时间格式或顺序错误");}
   }).show();
  }).show();
 }
 String snapshot(){
  android.content.SharedPreferences p=getSharedPreferences("p",0);
  return Listen.summary()+"\n"+ListenMode.labels[Listen.mode(this)]+" · 补播"+(p.getBoolean("speak",true)?"开启":"关闭")+"\n"+Listen.gestureState;
 }
 void diagnostic(){
  new AlertDialog.Builder(this).setTitle("诊断最近的问题").setItems(Report.problems,(d,n)->{
   String state=snapshot();
   Events.add(getNoBackupFilesDir(),"生成本地诊断");
   new AlertDialog.Builder(this).setTitle("诊断范围").setItems(new String[]{"近 5 分钟","近 30 分钟","近 24 小时"},(z,i)->{
    long low=System.currentTimeMillis()-new long[]{300000,1800000,86400000}[i];
    io.execute(()->{
     List<Row> relevant=Events.rows(getNoBackupFilesDir(),System.currentTimeMillis());relevant.removeIf(r->r.time<low);
     String text=Report.diagnose(n,relevant,state);
     runOnUiThread(()->{if(visible)detail("本地诊断 · "+new String[]{"5 分钟","30 分钟","24 小时"}[i],text);});
    });
   }).show();
  }).show();
 }
 void detail(String title,String text){
  TextView body=new TextView(this);body.setText(text);body.setTextIsSelectable(true);body.setTextSize(15);body.setPadding(36,16,36,16);
  ScrollView sc=new ScrollView(this);sc.addView(body);
  new AlertDialog.Builder(this).setTitle(title).setView(sc).setPositiveButton("关闭",null)
   .setNegativeButton("复制",(d,i)->{if(text.length()>100000){toast("记录较长，请使用导出");return;}
    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("FreeClip",text));toast("已复制脱敏记录");})
   .setNeutralButton("导出",(d,i)->save(text,null)).show();
 }
 void save(String text,List<Row> rows){
  exportText=text;exportRows=rows;
  try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain")
   .putExtra(Intent.EXTRA_TITLE,rows==null?"FreeClip-诊断.txt":"FreeClip-记录.jsonl"),81);}
  catch(Exception e){toast("无法打开文件选择器");}
 }
 protected void onActivityResult(int code,int result,Intent i){
  super.onActivityResult(code,result,i);if(code!=81)return;
  List<Row> rows=exportRows;String text=exportText;exportRows=null;exportText=null;
  if(result!=RESULT_OK||i==null||i.getData()==null)return;
  if(rows==null&&text==null){toast("请重新选择导出内容");return;}
  io.execute(()->{
   try(BufferedWriter out=new BufferedWriter(new OutputStreamWriter(getContentResolver().openOutputStream(i.getData(),"wt"),"UTF-8"))){
    if(rows==null)out.write(text);else for(Row r:rows){out.write(r.json());out.newLine();}
   }catch(Exception e){Events.add(getNoBackupFilesDir(),"本地状态写入失败");runOnUiThread(()->toast("导出失败"));return;}
   runOnUiThread(()->toast("已导出脱敏记录"));
  });
 }
 void options(){
  new AlertDialog.Builder(this).setItems(new String[]{"导出当前筛选记录","详细调试 · "+(Events.debug?"关闭":"开启")+"（本次运行）","清空本应用日志"},(d,i)->{
   if(i==0){save(null,filtered);return;}
   if(i==1){Events.debug=!Events.debug;Events.add(getNoBackupFilesDir(),"设置已更新");refresh();return;}
   new AlertDialog.Builder(this).setMessage("清空本机 FreeClip 日志和统计？已导出的文件不受影响。").setNegativeButton("取消",null)
    .setPositiveButton("清空",(a,b)->{freeze=false;hold.setText("暂停");io.execute(()->{
     Events.clear(getNoBackupFilesDir());runOnUiThread(()->{toast(Events.errors==0?"已清空":"部分日志未清空");refresh();});
    });}).show();
  }).show();
 }
 final BaseAdapter adapter=new BaseAdapter(){
  public int getCount(){return titles.length;}
  public Object getItem(int n){return titles[n];}
  public long getItemId(int n){return n;}
  public View getView(int n,View cell,ViewGroup root){
   TextView v=cell==null?new TextView(Journal.this):(TextView)cell;
   v.setPadding(dp(15),dp(13),dp(12),dp(13));v.setTextSize(15);v.setLineSpacing(dp(3),1);v.setBackgroundColor(Color.WHITE);
   v.setTextColor(colors[n]);v.setText(titles[n]);return v;
  }
 };
 static boolean selected(boolean[] a,int i){for(boolean b:a)if(b)return i>=0&&a[i];return true;}
 void load(){
  if(!visible||working||freeze||last==Events.change)return;
  working=true;long stamp=Events.change;int rev=revision,t=tab;
  String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
  boolean[] lm=mods.clone(),ll=lv.clone();
  long now=System.currentTimeMillis(),lo=new long[]{now-300000,now-1800000,LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),now-86400000,now-Events.WEEK,begin}[period],hi=period==5?end:now;
  io.execute(()->{
   try{
    List<Row> all=Events.rows(getNoBackupFilesDir(),now),rows=new ArrayList<>();
    Set<String> hits=new HashSet<>();
    for(Row r:all)if(r.time>=lo&&r.time<=hi&&selected(lm,Arrays.asList(Report.modules).indexOf(r.d.module))&&selected(ll,Arrays.asList(levels).indexOf(r.d.level))&&(t!=2||Report.issue(r))&&(q.isEmpty()||Report.full(r).toLowerCase(Locale.ROOT).contains(q))){
     rows.add(r);if(!r.turn.equals("-"))hits.add(r.sessionId+r.turn);
    }
    if(t==0){rows.clear();for(Row r:all)if(hits.contains(r.sessionId+r.turn))rows.add(r);}
    List<Report.Turn> groups=new ArrayList<>(Report.turns(rows).values());Collections.reverse(groups);
    String[] names=new String[t==0?groups.size():t==3?1:rows.size()];int[] ink=new int[names.length];
    for(int i=0;i<names.length;i++){
     ink[i]=0xff163b39;
     if(t==0){Report.Turn a=groups.get(i);names[i]=a.summary();ink[i]=a.warning.isEmpty()?0xff09685b:0xffa35208;}
     else if(t==3)names[i]=Report.stats(rows);
     else{Row r=rows.get(rows.size()-1-i);names[i]=Report.line(r)+(r.sessionId.equals("旧版")?"  ·  旧版":"");
       if(r.d.level.matches("ERROR|FATAL"))ink[i]=0xffad2e26;else if(r.d.level.equals("WARN"))ink[i]=0xff965100;}
    }
    long size=Events.size(getNoBackupFilesDir());
    runOnUiThread(()->{
     working=false;if(!visible||freeze||rev!=revision)return;
     last=stamp;filtered=rows;turns=groups;titles=names;colors=ink;adapter.notifyDataSetChanged();
     health.setText((names.length==0?"暂无匹配记录":names.length+" 项")+"   ·   "+size/1024+" KiB / 10 MiB   ·   最多 7 天"+
      (Events.debug?"   调试中":"")+"\n丢弃 "+Events.lost.get()+"   读写异常 "+Events.errors+"   损坏 "+Events.corrupt);
    });
   }catch(Exception e){runOnUiThread(()->{working=false;last=stamp;health.setText("日志读取失败，监听不受影响");});}
  });
 }
 final Runnable tick=new Runnable(){public void run(){if(visible){load();handler.postDelayed(this,1500);}}};
 protected void onResume(){super.onResume();visible=true;last=-1;tick.run();}
 protected void onPause(){visible=false;handler.removeCallbacks(tick);super.onPause();}
 protected void onDestroy(){io.shutdown();super.onDestroy();}
 public void onCreate(Bundle b){
  super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  LinearLayout root=box(true);root.setBackgroundColor(0xffeef6f5);root.setPadding(dp(12),dp(28),dp(12),dp(26));setContentView(root);
  LinearLayout nav=box(false);root.addView(nav);button(nav,"‹ 返回",v->finish());button(nav,"故障诊断",v->diagnostic());button(nav,"管理",v->options());
  LinearLayout bar=box(false);root.addView(bar);
  for(int i=0;i<4;i++){int k=i;button(bar,tabs[i],v->{tab=k;for(int j=0;j<4;j++)bar.getChildAt(j).setAlpha(j==tab?1:.58f);resumeList();}).setAlpha(i==0?1:.58f);}
  search=new EditText(this);search.setSingleLine();search.setHint("搜索事件、日期、模块或交互编号");search.setTextSize(15);root.addView(search);
  search.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){}
   public void afterTextChanged(android.text.Editable e){resumeList();}
  });
  LinearLayout controls=box(false);root.addView(controls);
  range=button(controls,"今天",v->chooseTime());button(controls,"模块",v->choose("模块",Report.labels,mods));button(controls,"级别",v->choose("级别",levels,lv));
  hold=button(controls,"暂停",v->{if(freeze)resumeList();else{freeze=true;hold.setText("继续");}});
  health=new TextView(this);health.setPadding(dp(6),dp(6),0,dp(8));health.setTextSize(13);root.addView(health);
  list=new ListView(this);list.setDividerHeight(dp(5));list.setAdapter(adapter);root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
  list.setOnItemClickListener((p,v,n,id)->{
   if(tab==0&&n<turns.size())detail("交互时间线",Report.detail(turns.get(n).rows));
   else if(tab==3)detail("运行统计",titles[0]);
   else if(n<filtered.size())detail("事件详情",Report.full(filtered.get(filtered.size()-1-n)));
  });
 }
 void resumeList(){freeze=false;hold.setText("暂停");titles=new String[0];filtered=Collections.emptyList();turns=new ArrayList<>();adapter.notifyDataSetChanged();refresh();}
}
