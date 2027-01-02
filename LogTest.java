package local.freeclip.assist;
import java.io.*;
import java.time.*;
class LogTest{
 static void flush()throws Exception{Events.writer.submit(()->{}).get();}
 static void emit(File d,String msg)throws Exception{Events.add(d,msg);flush();}
 static String read(File d){StringBuilder b=new StringBuilder();for(Events.Row r:Events.rows(d,System.currentTimeMillis()))b.append(r.d.level+" "+r.d.text+" "+r.trace+"\n");return b.toString();}
 public static void main(String[] args)throws Exception{
  File d=new File(args[0]);Instant t=Instant.now();
  if(ListenMode.wearDelay(false)!=30000||ListenMode.wearDelay(true)!=850||
   ListenMode.retryDelay(false,true)!=30000||ListenMode.retryDelay(false,false)!=6000||
   ListenMode.retryDelay(true,true)!=1200||ListenMode.retryDelay(true,false)!=1200)throw new AssertionError("重连等待");
  if(!ListenMode.reconnectTarget("Huawei FreeClip",false)||ListenMode.reconnectTarget(null,false)||ListenMode.reconnectTarget("other",false)||ListenMode.reconnectTarget("HUAWEI FreeClip",true))throw new AssertionError();
  for(String key:new String[]{"LINK_SIGNAL","LINK_IDLE","LINK_ERROR"})if(!Events.codes.containsKey(key))throw new AssertionError(key);
  if(!ListenMode.guardMusic(true,true)||ListenMode.guardMusic(false,true)||ListenMode.guardMusic(true,false)||!Events.codes.containsKey("GUARD"))throw new AssertionError();
  if(!ListenMode.yieldAllowed(true,false,false,200)||ListenMode.yieldAllowed(true,false,false,2501)||
     ListenMode.yieldAllowed(true,false,true,10)||ListenMode.yieldAllowed(true,true,false,10)||ListenMode.yieldAllowed(false,false,false,1))throw new AssertionError("让路条件");
  emit(d,"手环播放临时释放通话通道");emit(d,"手环播放让路已跳过");emit(d,"手环播放让路失败");
  if(!read(d).contains("INFO 手环播放临时释放通话通道")||!read(d).contains("WARN 手环播放让路已跳过")||!read(d).contains("ERROR 手环播放让路失败"))throw new AssertionError("让路日志");
  Events.clear(d);
  if(ListenMode.migrate(false,true)!=0||ListenMode.migrate(false,false)!=2||ListenMode.migrate(true,true)!=3)throw new AssertionError("升级");
  for(int i=0;i<8;i++){
   boolean music=(i&1)!=0,quality=(i&2)!=0,fallback=(i&4)!=0;
   for(int n=0;n<3;n++){
    boolean expected=n==0?fallback:n==2||music&&quality;
    if(ListenMode.usePhone(ListenMode.decide(0,n,music,quality,fallback))!=expected||
       !ListenMode.usePhone(ListenMode.decide(1,n,music,quality,fallback))||
       ListenMode.usePhone(ListenMode.decide(2,n,music,quality,fallback))!=music||
       ListenMode.decide(3,n,music,quality,fallback)!=7)throw new AssertionError("收音优先级");
   }
  }
  for(int k=0;k<4;k++){
   int l=ListenMode.action(k,0,7),r=ListenMode.action(k,1,2);
   if(ListenMode.preset(l,r)!=k||k==3&&(l!=7||r!=2)||Tap.want("10",0,l)!=0||Tap.want("01",1,r)!=0)throw new AssertionError("手势");
  }
  Links links=new Links();links.begin(100);
  byte[] row={90,0,20,0,43,49,2,1,2,3,1,0,4,6,0,0,0,0,0,0,5,1,9,0,0};
  if(links.accept(row)!=0||links.accept(row)!=0)throw new AssertionError("重复设备");
  row[11]=1;row[22]=0;if(links.accept(row)!=1)throw new AssertionError("已配对未连接");
  links.begin(500);row[22]=1;links.accept(row);row[11]=0;
  if(links.accept(row)!=2)throw new AssertionError("双连接");
  links.begin(900);row[21]=6;if(links.accept(row)!=-1)throw new AssertionError("畸形数据");
  links.changed(1000);if(!links.dirty)throw new AssertionError("枚举期间状态变化");
  for(String msg:new String[]{"仅连接手机","已连接两台设备","连接列表超时","连接列表无效","手势预设已更新","唤醒模式和手势已迁移"}){
   if(Events.def(msg).code.equals("UNKNOWN"))throw new AssertionError(msg);
  }
  if(ListenMode.receiptDelay(100,4500,true,true)!=4400||ListenMode.receiptDelay(100,0,true,true)!=0||
     ListenMode.receiptDelay(100,200,false,true)!=0||ListenMode.receiptDelay(100,200,true,false)!=0||
     ListenMode.receiptDelay(100,100,true,true)!=0||!Events.def("亮屏等待音乐回执").code.equals("M_SCREEN"))
   throw new AssertionError("音乐回执边界");
  if(!ListenMode.DEFAULT||!ListenMode.phone(true,false)||!ListenMode.phone(true,true)||
     ListenMode.phone(false,false)||!ListenMode.phone(false,true)||
     !ListenMode.target(7,"a","a")||ListenMode.target(7,"b","a")||ListenMode.target(15,"a","a"))throw new AssertionError();
  for(String e:new String[]{"INFO 双设备友好 · 手机收音","INFO 已释放耳机通话通道","WARN 耳机已变化，跳过接管","ERROR 接管耳机失败"}){
   emit(d,e.substring(e.indexOf(' ')+1));
   if(!read(d).contains(e))throw new AssertionError();
  }
  Events.clear(d);
  if(Tap.want("01",1,1)!=0||Tap.want("10",0,7)!=0||Tap.want("11",1,1)!=1||Tap.want("11",0,2)!=2)throw new AssertionError();
  int[] keys=Tap.parse(new byte[]{90,0,15,0,1,32,1,1,0,2,1,1,3,4,0,1,2,7,0,0});
  if(!Tap.supports(keys)||keys[0]!=0||keys[1]!=1||keys[2]!=135||Tap.parse(new byte[]{0,0,0,0,1,32,1,5,0,0})!=null)throw new AssertionError();
  for(String e:new String[]{"INFO 收到耳机助手请求","INFO 跳过重复双击","ERROR 双击配置未确认"}){
   emit(d,e.substring(e.indexOf(' ')+1));
   if(!read(d).contains(e))throw new AssertionError();
  }
  Events.clear(d);
  if(Tap.validMode(true,1,1)||!Tap.validMode(true,0,1)||!Tap.validMode(false,1,2))throw new AssertionError();
  byte[] wr=Tap.frame(31,2,0);
  if(wr[6]!=2||wr[7]!=1||wr[8]!=0||Tap.crc(wr)!=((wr[9]&255)*256+(wr[10]&255)))throw new AssertionError();
  emit(d,"手势回读不符，停止写入");
  if(!read(d).contains("ERROR 手势回读不符"))throw new AssertionError();
  Events.clear(d);
  short[] pcm=SoftCue.samples();
  if(pcm.length!=4480)throw new AssertionError();
  int[] peaks=new int[2];
  for(int i=0;i<pcm.length;i++){
   int j=i<2410?0:1, k=i-320-2090*j;
   if((k<=0||k>=1449)&&pcm[i]!=0)throw new AssertionError("静音区");
   peaks[j]=Math.max(peaks[j],Math.abs((int)pcm[i]));
   if(i>0&&Math.abs(pcm[i]-pcm[i-1])>350)throw new AssertionError("波形突变");
  }
  if(peaks[0]<1800||peaks[0]>1850||peaks[1]<1450||peaks[1]>1500)throw new AssertionError();
  for(String e:new String[]{"INFO 提示音已提交播放","INFO 跳过提示音：未佩戴","ERROR 提示音写入失败"}){
   emit(d,e.substring(e.indexOf(' ')+1));
   if(!read(d).contains(e))throw new AssertionError(e);
  }
  Events.clear(d);
  emit(d,"日志测试成功");
  emit(d,"跳过测试");
  emit(d,"日志测试失败");
  emit(d,"token=secret");
  String s=read(d);
  if(!s.contains("INFO 日志测试成功")||!s.contains("WARN 跳过")||!s.contains("ERROR 日志测试失败")||s.contains("secret")||!s.contains("隐藏"))throw new AssertionError(s);
  long now=System.currentTimeMillis();
  if(!Events.rows(d,now+Events.WEEK+10000).isEmpty())throw new AssertionError("过期");
  Events.clear(d);
  try(PrintWriter w=new PrintWriter(Events.legacy(d),"UTF-8")){
   w.println(t+" 0.10.0 free 12345678 INFO 已停止");
   w.println(t+" 0.10.0 free 12345678 INFO token=secret");
   w.println("{broken");
  }
  if(!read(d).contains("已停止")||read(d).contains("secret")||Events.corrupt==0)throw new AssertionError("旧记录");
  Events.clear(d);
  for(String m:new String[]{"收到耳机助手请求","唤醒后接管耳机","耳机接管完成","蓝牙指令输入就绪","已向耳机播放柔和双提示音","已结束本轮指令输入","已释放耳机通话通道","小爱开始播放","小爱播放结束","本轮结束","检测到小爱同学","接管耳机失败","本轮结束"})Events.add(d,m);
  flush();
  java.util.List<Events.Row> rows=Events.rows(d,System.currentTimeMillis());
  if(Report.turns(rows).size()!=2||!Report.stats(rows).contains("50%")||!Report.diagnose(1,rows,"测试").contains("未观察到"))throw new AssertionError("交互");
  for(int i=0;i<Report.problems.length;i++)Report.diagnose(i,rows,"测试");
  Events.record(d,"接管耳机失败",new IOException("token=secret"),"secret",true);flush();
  if(read(d).contains("secret")||!read(d).contains("IOException"))throw new AssertionError("堆栈");
  String clean=rows.get(0).json();
  if(Events.Row.parse(clean.replace("收到耳机助手请求","secret")).json().contains("secret"))throw new AssertionError("导出");
  Events.clear(d);
  for(int i=0;i<23;i++)Events.append(d,clean+"\n",System.currentTimeMillis(),clean.getBytes("UTF-8").length+1);
  if(Events.rows(d,System.currentTimeMillis()).size()!=Events.SLOTS||Events.size(d)>10485760)throw new AssertionError("轮换");
  emit(Events.file(d),"已停止");if(Events.errors==0)throw new AssertionError("失败隔离");
  emit(d,"服务启动");if(!read(d).contains("日志写入已恢复"))throw new AssertionError("恢复");
  Events.clear(d);
  for(int i=0;i<32;i++)Events.add(d,"耳机控制连接失败，等待重连");
  emit(d,"双击配置已读取");
  if(Events.rows(d,System.currentTimeMillis()).size()!=3||!read(d).contains("已恢复"))throw new AssertionError("聚合");
  Events.clear(d);
  synchronized(Events.class){for(int i=0;i<250;i++)Events.add(d,"设置已更新");Events.add(d,"接管耳机失败");}
  flush();if(Events.lost.get()==0||!read(d).contains("接管耳机失败"))throw new AssertionError("队列");
  Events.clear(d);if(Events.size(d)!=0)throw new AssertionError("清空");
  synchronized(Events.io){
   Events.add(d,"设置已更新");
   for(int i=0;i<100;i++){synchronized(Events.class){if(Events.pending.isEmpty())break;}Thread.sleep(2);}
   Events.clear(d);
  }
  flush();if(Events.size(d)!=0)throw new AssertionError("旧批次回写");
  for(String result:new String[]{"音乐已播放","音乐已暂停","音乐播放器未确认","已请求临时暂停音乐"}){
   Events.clear(d);emit(d,"检测到小爱同学");emit(d,result);Events.end(d);flush();
   Report.Turn turn=Report.turns(Events.rows(d,System.currentTimeMillis())).values().iterator().next();
   boolean hold=result.contains("临时");
   if(!turn.summary().contains(hold?"播放未确认":result)||read(d).contains("本轮结束，未确认播放")!=hold||turn.played!=result.equals("音乐已播放"))throw new AssertionError(turn.summary());
  }
  System.out.println("PASS modes, gestures, cue, event levels, legacy, privacy, sessions, diagnosis, retention, rotation, recovery, aggregation, queue, clear");
 }
}
