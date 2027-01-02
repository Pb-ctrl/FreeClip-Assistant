package local.freeclip.assist;
import java.time.*;
import java.time.format.*;
import java.util.*;
import local.freeclip.assist.Events.Row;

final class Report {
 static final String[] modules={"SERVICE","BLUETOOTH","WEAR","GESTURE","WAKE","AUDIO","CUE","INPUT","XIAOAI","TTS","ACTION","SYSTEM"};
 static final String[] labels={"服务","蓝牙","佩戴","手势","唤醒","音频","提示音","输入","小爱","补播","指令","系统"};
 static String module(Row r){return labels[Arrays.asList(modules).indexOf(r.d.module)];}
 static String clock(long time){return Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MM-dd HH:mm:ss.SSS"));}
 static String line(Row r){
  return clock(r.time)+"   "+module(r)+"   "+r.d.level+"\n"+r.d.text+(r.count>1?" ×"+r.count:"")+(r.ms>0?" · "+r.ms+" ms":"")+(r.trace.length()>1?"\n"+r.trace:"");
 }
 static String full(Row r){
  return line(r)+"\n"+r.d.module+" / "+r.d.code+" / "+r.d.result+"   "+r.version+"   "+r.sessionId+" · "+r.turn+
   (r.turn.equals("-")?"":"   "+r.trigger+" "+r.wear+" "+r.screen);
 }
 static String detail(List<Row> rows){
  StringBuilder b=new StringBuilder();
  for(Row r:rows)b.append(full(r)).append("\n\n");
  return b.toString();
 }
 static boolean issue(Row r){return r.d.level.matches("WARN|ERROR|FATAL")||r.d.result.equals("RECOVERED");}
 static class Turn {
  List<Row> rows=new ArrayList<>();boolean paused,played,closed,released,asked;String warning="",source="";
  void add(Row r){
   rows.add(r);String k=r.d.code;
   if(k.equals("M_PLAY")){played=true;source=r.d.text;}
   if(k.equals("M_PAUSE")){paused=true;source=r.d.text;}
   if(k.equals("M_TIMEOUT"))source=r.d.text;
   if(!source.startsWith("音乐")&&k.matches("PLAYED|SPOKEN")){played=true;source=k.equals("SPOKEN")?"补播结束":"原生播放结束";}
   if(k.matches("CLOSED|UNFINISHED"))closed=true;
   if(k.equals("REQUEST"))asked=true;
   if(k.equals("RELEASE"))released=true;
   if(issue(r))warning=r.d.text;
  }
  String summary(){
   Row a=rows.get(0),b=rows.get(rows.size()-1);
   return clock(a.time).substring(0,14)+"   "+a.trigger+"   "+a.turn+"\n"+
    (!source.isEmpty()?source:closed?"播放未确认":"记录未闭合")+(released?" · 通道已释放":asked?" · 释放未确认":"")+
    " · "+(b.time-a.time)+" ms"+(warning.isEmpty()?"":"\n"+warning);
  }
 }
 static Map<String,Turn> turns(List<Row> rows){
  Map<String,Turn> m=new LinkedHashMap<>();
  for(Row r:rows)if(!r.turn.equals("-"))m.computeIfAbsent(r.sessionId+r.turn,k->new Turn()).add(r);
  return m;
 }
 static String avg(long sum,int n){return n==0?"暂无数据":sum/n+" ms";}
 static String stats(List<Row> rows){
  int key=0,tap=0,play=0,tts=0,warn=0,recovered=0,ready=0,end=0,answers=0;
  long total=0,input=0,wait=0,phone=0,clip=0,sco=0,mic=0,route=0;
  String session="",kind="";
  for(Row r:rows){
   if(r.sessionId.equals("旧版"))continue;
   if(!session.equals(r.sessionId)){session=r.sessionId;mic=route=0;}
   String k=r.d.code;
   if(issue(r)&&!k.equals("RESTORED"))warn+=r.count;
   if(mic>0&&k.matches("KEY|TAP|SCREEN|OFF|ONLY|STOP|CALL|WAIT|PHONE|PHONE_MIC|CLIP|MEDIA|RETRY|LINK_LOST")){
    if(kind.equals("CLIP"))clip+=r.time-mic;else phone+=r.time-mic;mic=0;
   }
   if(k.matches("PHONE|PHONE_MIC|CLIP|MEDIA")){kind=k;mic=r.time;}
   if(k.matches("REQUEST|CONNECT"))route=r.time;
   if(k.equals("RELEASE")&&route>0){sco+=r.time-route;route=0;}
   if(k.equals("KEY"))key++;if(k.equals("TAP"))tap++;
   if(k.equals("SPOKEN"))tts++;if(k.equals("RESTORED"))recovered++;
   if(k.equals("READY")&&r.ms>0){ready++;total+=r.ms;}
   if(k.equals("END_INPUT")&&r.ms>0){end++;input+=r.ms;clip+=r.ms;}
   if(k.matches("NATIVE|SPEAK")&&r.ms>0){answers++;wait+=r.ms;}
  }
  for(Turn t:turns(rows).values())if((t.played||t.paused)&&t.rows.get(0).d.code.matches("KEY|TAP"))play++;
  return "已检测唤醒   "+(key+tap)+" 次\n关键词   "+key+"     蓝牙助手   "+tap+"\n播放或暂停确认   "+play+"     补播结束   "+tts+
    "\n\n交互结果确认率   "+(key+tap==0?"暂无数据":(100*play/(key+tap))+"%")+
    "\n平均接管   "+avg(total,ready)+"\n平均指令输入   "+avg(input,end)+"\n平均等待回答   "+avg(wait,answers)+
    "\n\n手机收音   "+phone/1000+" 秒\n耳机收音   "+clip/1000+" 秒\n通话路由申请   "+sco/1000+" 秒"+
    "\n\n警告及错误   "+warn+"     连接恢复   "+recovered+
    "\n\n仅统计筛选范围内有起止记录的新版本事件。时长为估算，不能衡量电量。完成率不包含未检测到的呼叫。";
 }
 static final String[] problems={"关键词没反应","双击没反应","没有提示音","耳机输入异常","没有回答","没有补播","音乐未播放","耳机被占用","蓝牙连接异常","服务停止","耗电异常","其他"};
 static String diagnose(int p,List<Row> rows,String state){
  String[] signals={"KEY","TAP","CUE","MIC","PLAYED|SPOKEN","SPOKEN","M_PLAY|M_WAIT|M_TIMEOUT","RELEASE","TAP_READY|RESTORED","START","RELEASE","KEY|TAP"};
  String[] advice={"核对息屏、佩戴和唤醒模式。未命中的发声无法自动计数。","核对耳机回读及另一台设备是否接收手势。","提交播放不能证明实际听到声音。检查蓝牙通道和耳机音量。","核对耳机麦克风是否就绪及是否被通话占用。","检查识别、处理结果和播放结束记录。","检查原生播放、文字来源与补播开关。","核对同一轮的播放器确认与蓝牙输出。已发送指令不代表已播放。","检查是否选择耳机直听及有无释放记录。","检查佩戴、连接重试与恢复时间。","核对服务开关和后台权限。","对比两种收音时长，实际电量需系统测量。","核对最近一轮未完成步骤。"};
  Row hit=null,hook=null,err=null;Turn last=null;
  for(Turn t:turns(rows).values())last=t;
  for(Row r:rows){if(r.d.code.matches(signals[p]))hit=r;if(r.d.code.equals("RECEIVED"))hook=r;if(issue(r))err=r;}
  String missing="";
  if(last!=null){
   Set<String> seen=new HashSet<>();for(Row r:last.rows)seen.add(r.d.code);
   for(String k:new String[]{"RECEIVED","MIC","CUE","ASR","RELEASE"})if(!seen.contains(k))missing+=" "+Events.codes.get(k).text;
   if(!last.played&&!last.paused)missing+=" 播放结束";
  }
  return "FreeClip "+Events.VERSION+" · "+problems[p]+"\n"+state+"\n\n范围内相关事件\n"+(hit==null?"未观察到，原因未确认":line(hit))+
   "\n最近模块通信   "+(hook==null?"未观察到":clock(hook.time))+"\n最近异常或恢复\n"+(err==null?"暂无":line(err))+
   "\n\n建议\n"+advice[p]+"\n\n最近交互\n"+(last==null?"无可关联记录":last.summary()+"\n未观察到的步骤："+(missing.isEmpty()?"无":missing)+"\n\n"+detail(last.rows));
 }
}
