package local.freeclip.assist;
import java.io.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.json.JSONObject;

final class Events {
 static final String VERSION="0.11.5";
 static final int LIMIT=512*1024,SLOTS=19;
 static final long WEEK=604800000L;
 static final Map<String,Def> names=new LinkedHashMap<>(),codes=new LinkedHashMap<>();
 static final class Def {
  final String module,level,result,code,text;
  Def(String mod,String lvl,String res,String key,String msg){
   module=mod;level=lvl;result=res;code=key;text=msg;names.put(msg,this);codes.put(key,this);
  }
 }
 static void group(String mod,String lvl,String res,String rows){
  for(String row:rows.split("[|]")){int i=row.indexOf(' ');new Def(mod,lvl,res,row.substring(0,i),row.substring(i+1));}
 }
 static {
  group("SERVICE","INFO","STATE","START 服务启动|STOP 已停止|BOOT 启动请求|SCREEN 亮屏暂停 · 息屏后自动恢复|ONLY 仅双击 · 录音已关闭|CALL 通话中 · 暂停");
  group("SERVICE","FATAL","FAILED","CRASH 服务异常");
  group("SERVICE","WARN","RETRY","RETRY 暂停");
  group("MUSIC","INFO","STATE","GUARD 等待临时暂停的音乐恢复");
  group("BLUETOOTH","INFO","STATE","LINK_SIGNAL 耳机重新连接，检查音频通道|LINK_IDLE 耳机未连接，等待蓝牙事件");
  group("BLUETOOTH","WARN","FAILED","LINK_ERROR 耳机重连检查失败");
  group("BLUETOOTH","WARN","RETRY","LINK_LOST 耳机控制连接失败，等待重连");
  group("BLUETOOTH","INFO","RECOVERED","RESTORED 耳机控制连接已恢复");
  group("BLUETOOTH","INFO","STATE","LINK_QUERY 查询实际连接数|LINK_ONE 仅连接手机|LINK_TWO 已连接两台设备|LINK_CHANGE 连接状态变化");
  group("BLUETOOTH","WARN","UNKNOWN","LINK_INVALID 连接列表无效|LINK_LATE 连接列表超时");
  for(int i=0;i<ListenMode.reasons.length;i++)new Def("AUDIO","INFO","STATE","PICK_"+i,"收音选择 · "+ListenMode.reasons[i]);
  group("AUDIO","INFO","STATE","PHONE_MIC 手机麦克风监听");
  group("SYSTEM","INFO","STATE","MIGRATE 唤醒模式和手势已迁移|SMART 已选择智能切换|FIX_PHONE 已选择手机监听|QUALITY 音质优先设置已更新|FALLBACK_MIC 未知连接收音设置已更新|PRESET 手势预设已更新");
  group("WEAR","INFO","STATE","BOTH 双耳佩戴|ONE 单耳佩戴|OFF 未佩戴 · 已暂停|WAIT 等待确认佩戴");
  group("GESTURE","INFO","START","TAP 收到耳机助手请求|TAP_READ 读取双击配置|SINGLE 切换单耳双击|PAIR 应用双耳配置");
  group("GESTURE","DEBUG","STATE","BRIDGE 蓝牙服务入口|ASSIST 助手活动入口|G_SERVICE 助手服务入口");
  group("GESTURE","INFO","SUCCESS","TAP_READY 双击配置已读取|TAP_WRITE 手势回读成功");
  group("GESTURE","INFO","SKIPPED","DUP 跳过重复双击|DENY 跳过双击，未佩戴或通话中");
  group("GESTURE","WARN","SKIPPED","STALE 双击过期或耳机不可用|UNSUPPORTED 跳过不支持的手势");
  group("GESTURE","ERROR","FAILED","MISMATCH 手势回读不符，停止写入|TAP_TIMEOUT 手势回读超时，停止写入|TAP_FAIL 双击配置未确认|HANDOFF 助手转交异常");
  group("WAKE","INFO","STATE","MODEL 加载本地关键词模型|MODEL_OK 关键词模型就绪|KEY 检测到小爱同学");
  group("WAKE","DEBUG","STATE","BOOST 手机增强");
  group("AUDIO","INFO","STATE","BAND_YIELD 手环播放临时释放通话通道");
  group("AUDIO","WARN","SKIPPED","BAND_BUSY 手环播放让路已跳过");
  group("AUDIO","ERROR","FAILED","BAND_ERROR 手环播放让路失败");
  group("AUDIO","INFO","STATE","PHONE 双设备友好 · 手机收音|MEDIA 媒体播放|CLIP FreeClip 收音|CONNECT 连接耳机麦克风|REQUEST 唤醒后接管耳机");
  group("AUDIO","INFO","SUCCESS","READY 耳机接管完成|RELEASE 已释放耳机通话通道");
  group("AUDIO","WARN","SKIPPED","CHANGED 耳机已变化，跳过接管");
  group("AUDIO","ERROR","FAILED","ROUTE_TIMEOUT 耳机通道未确认，跳过对话|ROUTE_FAIL 接管耳机失败|DROP_FAIL 释放耳机通道失败");
  group("CUE","INFO","SUBMITTED","CUE 提示音已提交播放");
  group("CUE","INFO","SKIPPED","NO_WEAR 跳过提示音：未佩戴|NO_DEVICE 跳过提示音：耳机未连接|IN_CALL 跳过提示音：通话中");
  group("CUE","ERROR","FAILED","CUE_ROUTE 提示音路由设置失败|CUE_WRITE 提示音写入失败|CUE_FAIL 提示失败|CUE_UNKNOWN 提示音路由未确认");
  group("INPUT","INFO","STATE","MIC 蓝牙指令输入就绪|MONITOR 已接入小爱录音检测|END_INPUT 已结束本轮指令输入|VAD 智能收尾 · 已提交|LONG 长句超时 · 已提交|COMPAT 兼容计时 · 已提交");
  group("INPUT","DEBUG","STATE","PROGRESS 识别进度更新|SOURCE 其他输入设备");
  group("INPUT","WARN","TIMEOUT","SILENCE 静音超时 · 已提交");
  group("INPUT","ERROR","FAILED","END_FAIL 结束输入失败");
  group("XIAOAI","INFO","STATE","SENT 已请求小爱蓝牙语音服务|RECEIVED 小爱已接收检测请求|ASR 小爱返回识别事件|RESULT 小爱已返回处理结果|NATIVE 小爱开始播放|FINISH 小爱请求结束|FALLBACK 模块已请求小爱蓝牙语音服务|CARD 回答类型|TEXT 收到文字回答|CALC 计算结果卡片|PAGE 动态回答卡片");
  group("ACTION","INFO","STATE","M_HOLD 已请求临时暂停音乐|M_WAIT 等待音乐播放器确认|M_SCREEN 亮屏等待音乐回执");
  group("ACTION","INFO","SUCCESS","M_PLAY 音乐已播放|M_PAUSE 音乐已暂停");
  group("ACTION","WARN","TIMEOUT","M_TIMEOUT 音乐播放器未确认");
  group("ACTION","ERROR","FAILED","M_ERR 音乐通信失败|M_HOLD_ERR 临时暂停失败");
  group("XIAOAI","INFO","SUCCESS","PLAYED 小爱播放结束");
  group("XIAOAI","WARN","RETRY","REJECT 系统拒绝直接启动");
  group("XIAOAI","ERROR","FAILED","NO_HOOK 请在 LSPosed 启用小爱作用域|VA_ERROR 小爱错误码");
  group("XIAOAI","DEBUG","STATE","DARK 已保持息屏");
  group("ACTION","INFO","STATE","ALARM 闹钟核对开始|VERIFIED 闹钟变化已确认|ALERT 闹钟处理事件|OBSERVE 闹钟观察已就绪");
  group("ACTION","WARN","UNKNOWN","ALARM_UNKNOWN 闹钟结果待确认|ALARM_FAIL 闹钟观察不可用");
  group("TTS","INFO","STATE","SYNTH 仅文字 · 正在合成|SPEAK FreeClip 正在补播");
  group("TTS","INFO","SUCCESS","SPOKEN 补播完成");
  group("TTS","INFO","CANCELLED","CANCEL 补播已取消|NATIVE_CANCEL 原生已播放 · 取消补播");
  group("TTS","INFO","SKIPPED","OCCUPIED 音频占用 · 跳过|MEDIA_BUSY 媒体正在播放或耳机不可用 · 跳过|NO_TEXT 回答过长或为空 · 跳过");
  group("TTS","WARN","CANCELLED","SWITCH 输出切换 · 停止补播");
  group("TTS","ERROR","FAILED","ENGINE 合成引擎不可用|LANG 中文语音不可用|SYNTH_FAIL 合成失败|SYNTH_REQUEST 合成请求失败|SYNTH_ERROR 合成异常|PLAYER 播放异常|PIN 无法指定耳机|OUTPUT 无法播放合成音频|HEADSET 未确认耳机输出|SOUND 耳机播放失败");
  group("SYSTEM","INFO","STATE","SET_TAP 手势设置已更新|MODE_ONLY 已选择仅双击|FRIEND 已选择双设备友好|DIRECT 已选择耳机直听|SETTING 设置已更新|CHECK 生成本地诊断|TEST 日志测试成功|CLOSED 本轮结束|RECOVER 日志写入已恢复");
  group("SYSTEM","WARN","UNKNOWN","UNKNOWN 未知事件，内容已隐藏|SET_SKIP 跳过设置，需保留唤醒手势|SKIP 跳过测试|LOSS 日志队列溢出|UNFINISHED 本轮结束，未确认播放");
  group("SYSTEM","ERROR","FAILED","TEST_FAIL 日志测试失败|STORAGE 本地状态写入失败");
  names.put("已向耳机播放柔和双提示音",codes.get("CUE"));names.put("已向耳机播放双提示音",codes.get("CUE"));
  names.put("耳机接管完成 · 1秒内",codes.get("READY"));names.put("耳机接管完成 · 约1至3秒",codes.get("READY"));
 }
 static Def def(String s){
  Def v=names.get(s);if(v!=null)return v;
  String[] prefixes={"手机增强","FreeClip 收音","媒体播放","对话期间 · 输入类型","小爱错误码","系统拒绝直接启动","提示失败","结束输入失败","暂停 ·","服务异常"};
  String[] ids={"BOOST","CLIP","MEDIA","SOURCE","VA_ERROR","REJECT","CUE_FAIL","END_FAIL","RETRY","CRASH"};
  for(int i=0;i<ids.length;i++)if(s!=null&&s.startsWith(prefixes[i]))return codes.get(ids[i]);
  return codes.get("UNKNOWN");
 }
 static String id(){return UUID.randomUUID().toString().substring(0,8);}
 static volatile boolean debug;
 static volatile String session=id(),latest="暂无新交互";
 static volatile long change,errors,corrupt;
 static final AtomicLong lost=new AtomicLong();
 static final class Row {
  long time,ms;String sessionId,turn,trigger,wear,screen,version=VERSION,trace="";
  int count=1;Def d;
  Row(Def a,long t){d=a;time=t;sessionId=session;turn="-";trigger="-";wear="?";screen="?";}
  String json()throws Exception{
   return new JSONObject().put("time",Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toOffsetDateTime().toString()).put("version",version).put("module",d.module).put("level",d.level).put("event",d.code).put("result",d.result).put("reason",d.code).put("message",d.text).put("sessionId",sessionId).put("interactionId",turn).put("trigger",trigger).put("screen",screen).put("wear",wear).put("durationMs",ms).put("count",count).put("exception",trace).toString();
  }
  static String safe(String s,String re){return s.matches(re)?s:"-";}
  static Row parse(String s)throws Exception{
   if(!s.startsWith("{")){
    String[] p=s.split(" ",6);if(p.length!=6)throw new IOException();
    Row r=new Row(def(p[5]),Instant.parse(p[0]).toEpochMilli());r.version=safe(p[1],"[0-9.]{3,12}");r.sessionId="旧版";return r;
   }
   JSONObject j=new JSONObject(s);
   Row r=new Row(codes.get(j.getString("event")),Instant.parse(j.getString("time")).toEpochMilli());
   if(r.d==null)throw new IOException();
   r.sessionId=safe(j.optString("sessionId"),"[a-f0-9]{8}");
   r.turn=safe(j.optString("interactionId"),"[a-f0-9]{8}");
   r.trigger=safe(j.optString("trigger"),"关键词|蓝牙助手");
   r.wear=safe(j.optString("wear"),"00|10|01|11");
   r.screen=safe(j.optString("screen"),"亮屏|息屏");
   r.version=safe(j.optString("version"),"[0-9.]{3,12}");
   r.trace=safe(j.optString("exception"),"(IOException|SecurityException|IllegalStateException|IllegalArgumentException|RuntimeException|Exception|Throwable)( @(Listen|Reply|Entry|GestureSync|AlarmHook|Events):[0-9]{1,6}){0,3}|");
   r.ms=Math.max(0,j.optLong("durationMs"));r.count=Math.max(1,j.optInt("count",1));return r;
  }
 }
 static String turn="-",trigger="-";static long start,route,input,submit,link;static boolean played;static String music="";
 static synchronized void reset(){session=id();turn=trigger="-";link=0;latest="暂无新交互";}
 static void add(File dir,String msg){record(dir,msg,null,"?",false);}
 static synchronized void record(File dir,String msg,Throwable ex,String ears,boolean on){
  try{
   Def d=def(msg);String k=d.code;if(!debug&&d.level.equals("DEBUG"))return;
   long now=System.currentTimeMillis(),t=System.nanoTime()/1000000;
   if(k.equals("KEY")||k.equals("TAP")){
    turn=id();trigger=k.equals("KEY")?"关键词":"蓝牙助手";start=t;route=input=submit=0;played=false;music="";
   }
   Row r=new Row(d,now);
   if(!d.module.matches("WEAR|BLUETOOTH|SERVICE")&&(!d.module.equals("SYSTEM")||k.equals("CLOSED"))&&(!d.module.equals("GESTURE")||k.matches("TAP|STALE|DUP"))){
    r.turn=turn;r.trigger=trigger;
   }
   r.wear=Row.safe(ears,"00|10|01|11");r.screen=on?"亮屏":"息屏";
   if(k.equals("REQUEST"))route=t;
   if(k.equals("MIC"))input=t;
   if(k.equals("END_INPUT"))submit=t;
   if(k.equals("LINK_LOST")&&link==0)link=t;
   if(k.equals("TAP_READY")&&link!=0){Row ok=new Row(codes.get("RESTORED"),now);ok.ms=t-link;link=0;enqueue(dir,ok);}
   if(k.equals("READY")&&route>0)r.ms=t-route;
   if(k.equals("END_INPUT")&&input>0)r.ms=t-input;
   if(k.matches("NATIVE|SPEAK")&&submit>0)r.ms=t-submit;
   if(k.matches("PLAYED|SPOKEN"))played=true;
   if(k.matches("M_PLAY|M_PAUSE|M_TIMEOUT"))music=d.text;
   if(k.equals("CLOSED")){
    if(turn.equals("-"))return;
    r.ms=t-start;if(!played&&music.isEmpty())r.d=codes.get("UNFINISHED");
    latest=Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalTime().toString().substring(0,5)+"   "+trigger+" · "+(!music.isEmpty()?music:played?"播放结束":"播放未确认")+" · "+r.ms+" ms";
    turn=trigger="-";
   }
   if(ex!=null){
    String name=ex.getClass().getSimpleName();r.trace=name.matches("IOException|SecurityException|IllegalStateException|IllegalArgumentException|RuntimeException|Exception")?name:"Throwable";
    int n=0;for(StackTraceElement frame:ex.getStackTrace()){
     String c=frame.getClassName();if(c.matches("local[.]freeclip[.]assist[.](Listen|Reply|Entry|GestureSync|AlarmHook|Events)")){
      r.trace+=" @"+c.substring(c.lastIndexOf('.')+1)+":"+Math.max(0,frame.getLineNumber());if(++n==3)break;}
    }
   }
   enqueue(dir,r);
  }catch(Exception unavailable){errors++;}
 }
 static synchronized void end(File dir){if(!turn.equals("-"))add(dir,"本轮结束");}
 static final ArrayDeque<Row> pending=new ArrayDeque<>();
 static final ExecutorService writer=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"clip-log");t.setDaemon(true);return t;});
 static boolean running;static long dropped;
 static boolean important(Row r){return r.d.level.matches("ERROR|WARN|FATAL")||r.d.code.matches("KEY|TAP|CLOSED");}
 static synchronized void enqueue(File dir,Row r){
  if(pending.size()>=128){
   lost.incrementAndGet();dropped++;
   if(!important(r))return;
   Iterator<Row> it=pending.iterator();boolean removed=false;
   while(it.hasNext())if(!important(it.next())){it.remove();removed=true;break;}
   if(!removed)pending.removeFirst();
  }
  pending.add(r);
  if(!running){running=true;writer.execute(()->drain(dir));}
 }
 static final Map<String,Row> repeat=new LinkedHashMap<>();
 static boolean failed;
 static long generation;
 static void drain(File dir){
  for(;;){
   long batchGeneration;List<Row> b=new ArrayList<>();
   synchronized(Events.class){
    batchGeneration=generation;
    if(pending.isEmpty()){running=false;return;}
    if(dropped>0){Row loss=new Row(codes.get("LOSS"),System.currentTimeMillis());loss.count=(int)dropped;dropped=0;b.add(loss);}
    while(!pending.isEmpty()&&b.size()<32)b.add(pending.removeFirst());
   }
   synchronized(io){
    if(batchGeneration!=generation)continue;
    try{
     StringBuilder sb=new StringBuilder();
     if(failed)sb.append(new Row(codes.get("RECOVER"),System.currentTimeMillis()).json()).append('\n');
     for(Row r:b){
      String k=r.d.code;
      if(r.turn.equals("-")&&k.matches("LINK_LOST|WAIT|RETRY|NO_HOOK|UNKNOWN|DUP|DENY|TAP_FAIL|CALL|OFF")){
       Row prev=repeat.get(k);
       if(prev!=null&&r.time-prev.time>=0&&r.time-prev.time<60000){prev.count++;continue;}
       if(prev!=null)r.count=prev.count;
       repeat.put(k,r);sb.append(r.json()).append('\n');r.count=1;
      }else sb.append(r.json()).append('\n');
      if(k.equals("RESTORED"))repeat.remove("LINK_LOST");
     }
     if(sb.length()>0){append(dir,sb.toString(),System.currentTimeMillis(),LIMIT);failed=false;}
    }catch(Exception e){errors++;repeat.clear();failed=true;lost.addAndGet(b.size());change++;}
   }
  }
 }
 static final Object io=new Object();
 static File file(File d){return segment(d,0);}
 static File segment(File d,int n){return new File(new File(d,"logs"),n==0?"events.current.jsonl":"events."+n+".jsonl");}
 static File legacy(File d){return new File(d,"events.log");}
 static void truncate(File f)throws IOException{if(f.isFile())try(FileOutputStream out=new FileOutputStream(f)){}}
 static long maintenance;
 static void maintain(File d,long now)throws IOException{
  if(maintenance!=0&&now>=maintenance&&now-maintenance<3600000)return;
  for(int i=-1;i<SLOTS;i++){
   File f=i<0?legacy(d):segment(d,i);
   if(f.isFile()&&f.length()>0&&f.lastModified()<now-WEEK)truncate(f);
  }
  maintenance=now;
 }
 static void append(File d,String lines,long now,int limit)throws Exception{
  File f=file(d);if(!f.getParentFile().isDirectory()&&!f.getParentFile().mkdirs())throw new IOException();
  maintain(d,now);
  byte[] data=lines.getBytes("UTF-8");
  if(data.length>limit)throw new IOException();
  if(f.length()+data.length>limit){
   for(int i=SLOTS-1;i>0;i--){
    File from=segment(d,i-1);
    if(from.isFile()&&!from.renameTo(segment(d,i)))throw new IOException();
   }
  }
  try(FileOutputStream a=new FileOutputStream(f,true)){a.write(data);}
  change++;
 }
 static long size(File d){long n=legacy(d).length();for(int i=0;i<SLOTS;i++)n+=segment(d,i).length();return n;}
 static List<Row> rows(File dir,long now){
  List<Row> all=new ArrayList<>();long bad=0;
  synchronized(io){
   try{maintain(dir,now);}catch(IOException e){errors++;}
   for(int i=SLOTS-1;i>=-1;i--){
    File f=i<0?legacy(dir):segment(dir,i);if(!f.isFile())continue;
    try(BufferedReader in=new BufferedReader(new InputStreamReader(new FileInputStream(f),"UTF-8"))){
     String s;while((s=in.readLine())!=null)try{
      Row r=Row.parse(s);if(now-r.time<=WEEK&&r.time<=now+60000)all.add(r);
     }catch(Exception e){bad++;}
    }catch(IOException e){errors++;}
   }
   corrupt=bad;
  }
  all.sort(Comparator.comparingLong(r->r.time));return all;
 }
 static void clear(File dir){
  synchronized(io){
   synchronized(Events.class){generation++;pending.clear();dropped=0;latest="暂无新交互";}
   try{for(int i=0;i<SLOTS;i++)truncate(segment(dir,i));truncate(legacy(dir));repeat.clear();errors=corrupt=0;lost.set(0);failed=false;}
   catch(Exception e){errors++;}
   change++;
  }
 }
}
