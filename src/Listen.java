package local.freeclip.assist;
import android.app.*;
import android.bluetooth.*;
import android.os.*;
import android.content.*;
import android.media.*;
import java.io.*;
import java.util.*;
import com.k2fsa.sherpa.onnx.*;
public class Listen extends Service {
 static volatile boolean live; static volatile String level=""; long meter; int peak;
 static volatile String state="尚未启动",history="";
 volatile boolean done;
 volatile long fresh;
 volatile String ears="?";
 volatile BluetoothSocket socket;
 AudioManager audio; Reply reply;
 Thread worker;
 KeywordSpotter engine;
 OnlineStream stream;
 AudioRecord rec;
 volatile boolean routed,phoneInput;
 volatile int decision=-1;
 volatile long initialQuery;
 boolean music;
 long resumeGuard;
 static synchronized int mode(Context c){
  SharedPreferences p=c.getSharedPreferences("p",0);
  if(!p.contains("wakeMode")){
   int m=ListenMode.migrate(p.getBoolean("tapOnly",false),p.getBoolean(ListenMode.KEY,true));
   int l=p.getInt("tapL",0),r=p.getInt("tapR",1);
   p.edit().putInt("wakeMode",m).putInt("preset",ListenMode.preset(l,r))
    .putInt("customL",l).putInt("customR",r).apply();
   Events.add(c.getNoBackupFilesDir(),"唤醒模式和手势已迁移");
  }
  return p.getInt("wakeMode",0);
 }
 volatile long bandUntil;
 final BroadcastReceiver bandYield=new BroadcastReceiver(){
  public void onReceive(Context c,Intent i){
   if(Build.VERSION.SDK_INT<34||!"com.miui.voiceassist".equals(getSentFromPackage()))return;
   try{
    if(getSentFromUid()!=getPackageManager().getPackageUid("com.miui.voiceassist",0))return;
    long t=now();
    if(!ListenMode.yieldAllowed(routed,done||manual||pendingTap||until!=0,
       audio.getMode()!=AudioManager.MODE_NORMAL,t-i.getLongExtra("at",-3000))){
     note("手环播放让路已跳过");return;
    }
    bandUntil=t+10000;
    note("手环播放临时释放通话通道");
   }catch(Exception e){note("手环播放让路失败",e);}
  }
 };
 int choose(){
  SharedPreferences p=getSharedPreferences("p",0);
  int m=mode(this),n=count();
  long t=now();
  if(t<bandUntil||t<musicGuard)return 9;
  if(m==0&&n==0&&t<initialQuery)return 8;
  if(m==0||m==2){
   if(t>=nextMedia){music=audio.isMusicActive();nextMedia=t+320;}
  }
  int pick=ListenMode.decide(m,n,music,p.getBoolean("quality",true),p.getBoolean("unknownPhone",false));
  if(m==0&&n==1&&pick==0&&p.getBoolean("quality",true)&&t<resumeGuard)return 9;
  return pick;
 }
 volatile long until;
 long keyUp,deadline;
 static volatile String gestureState="等待耳机回读";
 static volatile Listen current;
 volatile boolean manual,pendingTap;
 volatile long lastTap;
 boolean only(){return getSharedPreferences("p",0).getBoolean("tapOnly",false);}
 boolean allowedScreen(){return manual||(!screenOn&&!power.isInteractive());}
 boolean requestTap(){
  synchronized(gate){
   if(done||now()>=fresh||!ears.contains("1")||out()==null||busy()){note("跳过双击，未佩戴或通话中");return false;}
   if(pendingTap||manual||until!=0||now()-lastTap<1800){note("跳过重复双击");return true;}
   lastTap=now();pendingTap=true;gate.notifyAll();note("收到耳机助手请求");return true;
  }
 }
 volatile long lastVoice;
 volatile int round; volatile long playbackLimit; volatile boolean playing;
 volatile boolean speaking,receiving;
 ResultReceiver events(){
 final int session=++round;
 playing=false;playbackLimit=0;speaking=false;receiving=false;lastVoice=0;
 ResultReceiver local=new ResultReceiver(new Handler(Looper.getMainLooper())){
 protected void onReceiveResult(int code,Bundle unused){
 if(done)return;
 if(code>=5&&(round==session||round==session+1)){
 if(code==5)note("小爱错误码 "+unused.getInt("error"));
 if(code==6)note("小爱已返回处理结果");
 if(code==7){reply.nativePlay();playbackLimit=now()+30000;playing=true;note("小爱开始播放");}
 if(code==8){playing=false;note("小爱播放结束");}
 if(code==9)note("小爱请求结束");
 if(code==10)note("小爱返回识别事件");
 return;
 }
 if(session!=round)return;
 if(code==3)note("小爱已接收检测请求");
 if(code==4){lastVoice=now()+280;speaking=true;note("识别进度更新");}
 if(code==1){receiving=true;note("已接入小爱录音检测");}
 if(code==2){lastVoice=now();speaking=true;}
 }
 };
 return portable(local);
 }
 static ResultReceiver portable(ResultReceiver local){
 Parcel parcel=Parcel.obtain();
 try{local.writeToParcel(parcel,0);parcel.setDataPosition(0);return ResultReceiver.CREATOR.createFromParcel(parcel);}
 finally{parcel.recycle();}
 }
 final float[][] pre=new float[7][1600];
 boolean boosted; int mediaFrames,mediaSent,mediaHits;
 float gain=1f;
 int filled,index;
 double quietFloor=6;
 long runTo,nextMedia;
 String addr;
 boolean feed(short[] b,int n){
 long power=0;int high=0;
 for(int i=0;i<n;i++){int v=b[i];power+=(long)v*v;high=Math.max(high,Math.abs(v));}
 // Keep the normal gate for steady noise. Catch softer onsets above the recent floor.
 double rms=Math.sqrt(power/(double)n);
 boolean soft=rms>=16&&rms>quietFloor*2.3&&high>=55;
 if(boosted){
   mediaFrames++;
   soft |= rms>=9 && rms>quietFloor*1.65 && high>=30;
   // Boost only quiet phone input. Leave the headset path and output volume unchanged.
   float cap=Math.min(3.0f,29000f/Math.max(1,high));
   gain=Math.max(1f,Math.min(cap,gain+0.35f));
 }
 int slots=boosted?7:5;
 if(high>140||power>n*32L*32||soft)runTo=now()+(boosted?1900:1650);
 if(rms<=32)quietFloor=quietFloor*.94+rms*.06;
 if(now()>runTo){
 float[] slot=pre[index];for(int i=0;i<n;i++)slot[i]=b[i]*gain/32768f;
 Arrays.fill(slot,n,slot.length,0);index=(index+1)%slots;filled=Math.min(slots,filled+1);return false;
 }
 while(filled>0){stream.acceptWaveform(pre[(index+slots-filled)%slots],16000);filled--;}
 float[] a=new float[n];for(int i=0;i<n;i++)a[i]=b[i]*gain/32768f;
 stream.acceptWaveform(a,16000);if(boosted)mediaSent++;return true;
 }
 boolean notified; AudioTrack cueTrack;
 void cue(){
 AudioTrack t=null;
 try{
 AudioDeviceInfo dest=out();
 if(!worn()){note("跳过提示音：未佩戴");return;}
 if(dest==null){note("跳过提示音：耳机未连接");return;}
 if(busy()){note("跳过提示音：通话中");return;}
 int rate=16000;
 short[] pcm=SoftCue.samples();
 t=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).setAudioFormat(new AudioFormat.Builder().setEncoding(2).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.length*2).build();
 if(!t.setPreferredDevice(dest)){note("提示音路由设置失败");return;}
 if(t.write(pcm,0,pcm.length)!=pcm.length){note("提示音写入失败");return;}
 // Keep our communication route active until the assistant finishes capture.
 // Only the zero-valued tail is repeated. The two tones play once.
 boolean kept=t.setLoopPoints(4010,4479,-1)==AudioTrack.SUCCESS;
 t.play();
 SystemClock.sleep(50);
 AudioDeviceInfo x=t.getRoutedDevice();
 if(x==null||x.getType()!=7||!x.getAddress().equals(dest.getAddress())){note("提示音路由未确认");return;}
 SystemClock.sleep(300);if(kept){cueTrack=t;t=null;}note("已向耳机播放柔和双提示音");
 }catch(Exception e){note("提示失败",e);}
 finally{if(t!=null)t.release();}
 }
 void finishKey(){
 if(keyUp==0)return;
 keyUp=0;round++;reply.submitted();
 if(cueTrack!=null){cueTrack.release();cueTrack=null;}
 try{
 startService(new Intent("com.xiaoai.ACTION_BLUETOOTH_START_VOICEASSIST").setPackage("com.miui.voiceassist")
 .putExtra("voice_assist_start_from_key","bluetooth_voice_key").putExtra("clip.stop",true).putExtra("bluetooth_param",false));
 note("已结束本轮指令输入");
 if(routed){
 SystemClock.sleep(260);
 }
 }catch(Exception ex){note("结束输入失败",ex);}
 finally{dropRoute();}
 }
 PowerManager.WakeLock lock;
 PowerManager power;
 final Object gate=new Object();
 volatile boolean screenOn=true;
 volatile int epoch;
 final BroadcastReceiver screen=new BroadcastReceiver(){
 public void onReceive(Context context,Intent intent){
   updateScreen();
 }
 };
 void updateScreen(){
   synchronized(gate){
     boolean on=power.isInteractive();
     if(screenOn!=on){
       epoch++;screenOn=on;
       gate.notifyAll();
     }
   }
 }
 void pauseFor(long ms)throws InterruptedException{
   synchronized(gate){if(!done&&!pendingTap)gate.wait(ms);}
 }
 void waitForScreenOff()throws InterruptedException{
   synchronized(gate){
     if(!done&&!pendingTap&&(screenOn||only())){gate.wait();updateScreen();}
   }
 }
 public IBinder onBind(Intent i){return null;}
 void note(String s){note(s,null);}
 synchronized void note(String s,Throwable ex){
  try{
   Events.Def d=Events.def(s);
   if(state.equals(d.text)&&d.code.matches("PHONE|PHONE_MIC|MEDIA|CLIP|WAIT|OFF|CALL|PROGRESS|SOURCE|SCREEN|ONLY|CARD|TEXT|PAGE"))return;
   state=d.text;
   Events.record(getNoBackupFilesDir(),s,ex,ears,screenOn);
  }catch(Exception ignored){Events.errors++;}
 }
 static String summary(){
  Listen a=current;
  if(a==null)return "服务未运行";
  String e=a.now()>=a.fresh?"待确认":a.ears.equals("11")?"双耳":a.ears.equals("10")?"左耳":a.ears.equals("01")?"右耳":"未佩戴";
  String mic=a.keyUp!=0?(a.notified?"耳机指令输入":"等待输入"):a.rec==null?"未监听":a.phoneInput?"手机麦克风":"耳机麦克风";
  return (a.socket!=null&&a.socket.isConnected()?"已连接":"等待连接")+"  ·  "+e+"  ·  "+(a.screenOn?"亮屏":"息屏")+"\n"+mic+"  ·  "+(a.routed?"已申请通话通道":"未占用通话通道")+
   "\n连接设备  "+(a.count()==0?"未知":a.count()+" 台")+"  ·  "+ListenMode.labels[mode(a)]+
   "\n"+(a.until!=0?"小爱交互中":a.only()?"仅双击，不监听":a.screenOn?"亮屏暂停关键词":a.now()>=a.fresh||!a.ears.contains("1")?"等待确认佩戴":a.decision<0?"正在连接":ListenMode.reasons[a.decision]);
 }
 public void onCreate(){
 super.onCreate();Events.reset();mode(this);live=true;note("服务启动");
 power=getSystemService(PowerManager.class);
 IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_ON);
 filter.addAction(Intent.ACTION_SCREEN_OFF);
 filter.addAction(Intent.ACTION_USER_PRESENT);
 registerReceiver(screen,filter);
 if(Build.VERSION.SDK_INT>=34)registerReceiver(bandYield,new IntentFilter("local.freeclip.assist.BAND_YIELD"),Context.RECEIVER_EXPORTED);
 updateScreen();
 audio=getSystemService(AudioManager.class);reply=new Reply(this);
 NotificationManager nm=getSystemService(NotificationManager.class);
 nm.createNotificationChannel(new NotificationChannel("listen","耳机监听",2));
 PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE);
 startForeground(9,new Notification.Builder(this,"listen").setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("FreeClip 小爱助手").setContentText("双击可唤醒 · 亮屏暂停关键词监听").setContentIntent(pi).setOngoing(true).build());
 lock=getSystemService(PowerManager.class).newWakeLock(1,"FreeClip:detector");
 current=this;new Thread(this::watch).start();worker=new Thread(this::listen);worker.start();
 }
 public int onStartCommand(Intent i,int f,int id){try{getFileStreamPath("enabled").createNewFile();}catch(IOException e){note("本地状态写入失败",e);}
 return START_STICKY;}
 public void onDestroy(){current=null;done=true;synchronized(reconnect){reconnect.notifyAll();}live=false;reply.destroy();if(Build.VERSION.SDK_INT>=34)unregisterReceiver(bandYield);unregisterReceiver(screen);synchronized(gate){gate.notifyAll();}fresh=0;close();worker.interrupt();super.onDestroy();}
 void close(){try{if(socket!=null)socket.close();}catch(Exception ignored){}}
 long now(){return SystemClock.elapsedRealtime();}
 boolean worn(){return !done && allowedScreen() && now()<fresh && ears.contains("1");}
 volatile int links;
 volatile long linksUntil;
 int count(){return now()<linksUntil?links:0;}
 final Object reconnect=new Object();
 long linkSignal;
 volatile long fastUntil;
 public static final class LinkReceiver extends BroadcastReceiver {
  public void onReceive(Context ctx,Intent intent){
   Listen service=current;
   if(service==null||service.done)return;
   try{
    BluetoothDevice d=intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
    if(d==null||!ListenMode.reconnectTarget(d.getName(),service.done))return;
    synchronized(service.reconnect){service.fastUntil=service.now()+15000;service.linkSignal++;service.reconnect.notifyAll();}
    service.note("耳机重新连接，检查音频通道");
   }catch(RuntimeException e){service.note("耳机重连检查失败",e);}
  }
 }
 void watch(){
 boolean idleLogged=false;
 while(!done){
 long signal;
 synchronized(reconnect){signal=linkSignal;}
 boolean offline=false;
 try{
 if(out()==null){offline=true;if(!idleLogged)note("耳机未连接，等待蓝牙事件");idleLogged=true;}
 else{
 idleLogged=false;
 if(done)return;int generation=epoch;BluetoothDevice d=null;
 for(BluetoothDevice x:getSystemService(BluetoothManager.class).getAdapter().getBondedDevices())
 if("HUAWEI FreeClip".equalsIgnoreCase(x.getName())){if(d!=null)throw new IOException("多个同名耳机");d=x;}
 if(d==null||out()==null)throw new IOException("等待连接");
 try(BluetoothSocket s=d.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"))){
 socket=s;if(done)return;s.connect();
 DataInputStream in=new DataInputStream(s.getInputStream());
 byte[] q={90,0,7,0,43,37,1,0,2,0,0,0};
 int crc=crc(q);q[10]=(byte)(crc>>8);q[11]=(byte)crc;
 long poll=0,seen=now(),lastNotice=0;initialQuery=now()+3000;Links list=new Links();boolean firstList=true;
 GestureSync sync=new GestureSync(this);sync.read(s.getOutputStream());note("读取双击配置");
 while(!done){
 if(done)break;
 if(now()-seen>(ears.equals("00")?17000:8500))break;
 if(now()>=poll){s.getOutputStream().write(q);poll=now()+(ears.equals("00")?12000:5000);}
 long tick=now();
 if(list.pending&&tick>=list.deadline){
  list.pending=false;list.due=tick+10000;
  if(links!=0||firstList)note("连接列表超时");
  links=0;firstList=false;
 }
 if(!list.pending&&tick>=list.due&&(firstList||ears.contains("1"))){
  list.begin(tick);s.getOutputStream().write(Links.query());
  if(firstList)note("查询实际连接数");
 }
 sync.sync(s.getOutputStream(),ears);
 if(in.available()==0){Thread.sleep(ears.equals("00")?700:260);continue;}
 if(in.readUnsignedByte()!=90)continue;
 int n=in.readUnsignedShort();if(n<3||n>4096)break;
 byte[] a=new byte[n+5];a[0]=90;a[1]=(byte)(n>>8);a[2]=(byte)n;in.readFully(a,3,n+2);
 if(crc(a)!=((a[n+3]&255)*256+(a[n+4]&255)))continue;
 if(a[4]==43&&a[5]==54){
  list.changed(now());if(firstList||now()-lastNotice>1500){note("连接状态变化");lastNotice=now();}continue;
 }
 if(a[4]==43&&a[5]==49){
  int result=list.accept(a);
  if(result!=0){
   list.pending=false;
   if(list.dirty){list.due=now()+300;continue;}
   if(result<0){
    if(links!=0||firstList)note("连接列表无效");links=0;list.due=now()+10000;
   }else{
    boolean changed=count()!=result;
    links=result;initialQuery=0;linksUntil=now()+36000;
    if(changed)note(result==1?"仅连接手机":"已连接两台设备");
   }
   firstList=false;
  }
  continue;
 }
 if(a[4]==1&&a[5]==32){
  int[] v=Tap.parse(a);sync.accept(v);
  if(v!=null){getSharedPreferences("tap",0).edit().putInt("left",v[0]).putInt("right",v[1]).putInt("mask",v[2]).apply();note("双击配置已读取");}
  else note("双击配置未确认");
  continue;
 }
 if(a[4]!=43||a[5]!=37)continue;
 int[] e={-1,-1,-1};
 for(int j=6;j+1<n+3;){int k=a[j++]&255,z=a[j++]&255;if(j+z>n+3)break;if(z==1&&k<=2)e[k]=a[j]&255;j+=z;}
 seen=now();
 if(e[1]<0||e[1]>1||e[2]<0||e[2]>1){fresh=0;ears="?";continue;}
 synchronized(gate){
 if(done)break;
 boolean first=now()>=fresh||!ears.contains("1");
 String next=""+e[1]+e[2];
 if(!next.equals(ears))note(next.equals("11")?"双耳佩戴":next.equals("00")?"未佩戴 · 已暂停":"单耳佩戴");
 ears=next;if(!ears.equals("00"))poll=Math.min(poll,seen+5000);fresh=seen+6500;
 if(first&&ears.contains("1")&&!screenOn&&!only())gate.notifyAll();
 }
 }
 }
 }
 }catch(Exception ignored){if(!done)note("耳机控制连接失败，等待重连",ignored);}finally{links=0;linksUntil=0;gestureState="等待连接耳机";fresh=0;ears="?";close();}
 try{synchronized(reconnect){if(!done&&signal==linkSignal)reconnect.wait(ListenMode.retryDelay(now()<fastUntil,offline));}}catch(InterruptedException e){return;}
 }
 }
 AudioDeviceInfo out(){
 for(AudioDeviceInfo x:audio.getAvailableCommunicationDevices())if(x.getType()==7&&x.getProductName().toString().toLowerCase().contains("freeclip"))return x;
 return null;
 }
 void release(){
 index=0;filled=0;gain=1f;quietFloor=6;runTo=0;level="";if(rec!=null){rec.release();rec=null;}
 if(stream!=null){stream.release();stream=null;}
 }
 void dropRoute(){
 if(!routed)return;
 try{audio.clearCommunicationDevice();routed=false;note("已释放耳机通话通道");}
 catch(RuntimeException e){note("释放耳机通道失败",e);}
 }
 volatile String musicId;
 volatile long musicWait;
 volatile long musicGuard;
 boolean heldMusic;
 Intent musicIntent(String id){
  return new Intent("local.freeclip.assist.MUSIC").setPackage("com.miui.voiceassist")
    .addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra("clip.music",id);
 }
 synchronized void startMusicTurn(){
  final String id=UUID.randomUUID().toString();
  heldMusic=false;musicId=id;musicWait=0;
  try{
   ResultReceiver sink=new ResultReceiver(new Handler(Looper.getMainLooper())){
    protected void onReceiveResult(int code,Bundle data){
     synchronized(Listen.this){
      if(!id.equals(musicId)||done)return;
      if(code==1){heldMusic=true;note("已请求临时暂停音乐");}
      if(code==2){heldMusic=false;musicWait=now()+9200;note("等待音乐播放器确认");}
      if(code==3||code==4||code==5){
       note(code==3?"音乐已播放":code==4?"音乐已暂停":"音乐播放器未确认");
       musicWait=0;Listen.this.notifyAll();
      }
      if(code==7)note("临时暂停失败");
     }
    }
   };
   sendBroadcast(musicIntent(id).putExtra("active",audio.isMusicActive()).putExtra("sink",portable(sink)));
  }catch(RuntimeException e){note("音乐通信失败",e);}
 }
 synchronized void endMusicTurn(){
  String id=musicId;if(id==null)return;
  musicId=null;
  if(musicWait!=0){note("音乐播放器未确认");musicWait=0;}
  try{
   boolean allow=!done&&now()<fresh&&ears.contains("1")&&!busy()&&out()!=null;
   sendBroadcast(musicIntent(id).putExtra("end",true).putExtra("resume",allow));
   if(ListenMode.guardMusic(heldMusic,allow)){
    musicGuard=now()+6000;
    note("等待临时暂停的音乐恢复");
   }
  }
  catch(RuntimeException e){note("音乐通信失败",e);}
 }
 // Lighting the screen stops capture, but a submitted music request still owns its receipt.
 synchronized void awaitMusicReceipt()throws InterruptedException{
  long remaining=ListenMode.receiptDelay(now(),musicWait,keyUp==0&&until!=0,rec==null&&!routed);
  if(remaining==0)return;
  note("亮屏等待音乐回执");
  long end=now()+remaining;
  while(!done&&musicWait!=0&&(remaining=end-now())>0)wait(remaining);
 }
 void clear(){reply.cancel();finishKey();manual=false;
 release();dropRoute();endMusicTurn();Events.end(getNoBackupFilesDir());
 if(lock.isHeld())lock.release();
 }
 long nextMode;int mode; boolean busy(){if(now()>=nextMode){mode=audio.getMode();nextMode=now()+180;}int m=mode;return m==1||m==2||m==3||m==4;}
 void wake()throws Exception{
 if(!lock.isHeld())lock.acquire(24000);if(!manual&&boosted){mediaHits++;note("手机增强 · 命中 "+mediaHits+" · 分析帧 "+mediaSent+"/"+mediaFrames);}
 if(!manual)note("检测到小爱同学");
 startMusicTurn();release();
 if(!routed){
  AudioDeviceInfo dst=out();
  if(dst==null||!ListenMode.target(dst.getType(),dst.getAddress(),addr)){
   note("耳机已变化，跳过接管");clear();return;
  }
  note("唤醒后接管耳机");
  long start=now();
  try{
   routed=audio.setCommunicationDevice(dst);
   boolean ready=false;
   while(routed&&worn()&&allowedScreen()&&!busy()&&now()-start<2600){
    AudioDeviceInfo dev=audio.getCommunicationDevice();
    if(dev!=null&&ListenMode.target(dev.getType(),dev.getAddress(),addr)&&now()-start>=650){ready=true;break;}
    Thread.sleep(75);
   }
   if(!ready){note("耳机通道未确认，跳过对话");clear();return;}
   note(now()-start<1000?"耳机接管完成 · 1秒内":"耳机接管完成 · 约1至3秒");
  }catch(RuntimeException e){note("接管耳机失败",e);clear();return;}
 }
 if(!worn()||!routed||!allowedScreen()||busy()){clear();return;}
 if(worn()&&routed&&allowedScreen()&&!busy()){
 String ticket=reply.begin();ResultReceiver callback=events();deadline=now()+15500;notified=false;until=now()+11000;keyUp=now()+5650;
 Intent wake=new Intent("com.xiaoai.ACTION_BLUETOOTH_START_VOICEASSIST")
 .setPackage("com.miui.voiceassist").putExtra("voice_assist_start_from_key","bluetooth_voice_key").putExtra("bluetooth_param",true).putExtra("local.freeclip.input",true).putExtra("clip.music",musicId).putExtra("clip.ticket",ticket).putExtra("clip.events",callback);
 try{
 if(startService(wake)==null)throw new IOException("入口未找到");
 note("已请求小爱蓝牙语音服务");
 }catch(Exception err){
 note("系统拒绝直接启动",err);
 Intent i=new Intent("local.freeclip.assist.WAKE").putExtra("clip.music",musicId).putExtra("clip.ticket",ticket).putExtra("clip.events",callback).setPackage("com.miui.voiceassist").addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
 sendOrderedBroadcast(i,null,new BroadcastReceiver(){public void onReceive(Context ctx,Intent msg){
 note(getResultCode()==1?"模块已请求小爱蓝牙语音服务":"请在 LSPosed 启用小爱作用域");
 }},null,0,null,null);
 }
 }
 
 }
 void listen(){
 try{
 short[] buf=new short[1600];
 while(!done){
 try{
 if(pendingTap){
   manual=true;pendingTap=false;
   AudioDeviceInfo dst=out();
   if(!worn()||busy()||dst==null||now()-lastTap>2500){note("双击过期或耳机不可用");clear();continue;}
   addr=dst.getAddress();wake();continue;
 }
 if(!manual&&(screenOn||power.isInteractive()||only())){
 if(only()&&rec!=null)release();
 if(only()&&engine!=null){engine.release();engine=null;}
 updateScreen();awaitMusicReceipt();clear();until=0;playing=false;round++;
 note(only()?"仅双击 · 录音已关闭":"亮屏暂停 · 息屏后自动恢复");
 waitForScreenOff();continue;
 }
 if(!worn()||busy()){
  clear();until=0;
  boolean call=busy();
  note(call?"通话中 · 暂停":ears.equals("00")?"未佩戴 · 已暂停":"等待确认佩戴");
  synchronized(gate){
   if(!done&&!pendingTap&&!screenOn&&!only()&&(call||!worn()))
    gate.wait(ListenMode.wearDelay(call));
  }
  continue;
 }
 if(keyUp!=0){
 long t=now();
 if(speaking&&lastVoice>0){
 if(t-lastVoice>=950||t>=deadline){finishKey();until=t+4900;note(t>=deadline?"长句超时 · 已提交":"智能收尾 · 已提交");}
 else keyUp=deadline;
 }else if(t>=keyUp){finishKey();note(receiving?"静音超时 · 已提交":"兼容计时 · 已提交");}
 }
 if(keyUp==0&&until!=0&&reply.waiting()){Thread.sleep(100);continue;}
 if(keyUp==0&&until!=0&&(now()<until||now()<musicWait||(playing&&now()<playbackLimit))){Thread.sleep(350);continue;}
 if(keyUp!=0){
 for(AudioRecordingConfiguration r:audio.getActiveRecordingConfigurations()){
 AudioDeviceInfo src=r.getAudioDevice();
 if(src!=null&&r.getClientAudioSource()==1&&!r.isClientSilenced()&&keyUp!=0){
 if(src.getType()==7&&!notified&&out()!=null&&src.getAddress().equals(out().getAddress())){
 notified=true;note("蓝牙指令输入就绪");cue();keyUp=now()+5650;
 }else if(src.getType()!=7)note("对话期间 · 输入类型 "+src.getType());
 }
 }
 Thread.sleep(120);continue;}
 if(until!=0){resumeGuard=now()+2100;clear();until=0;continue;}
 if(engine==null){
 note("加载本地关键词模型");
 KeywordSpotterConfig c=new KeywordSpotterConfig();
 OnlineModelConfig model=c.getModelConfig();
 model.setNumThreads(1);model.setTokens("tokens.txt");
 model.getTransducer().setEncoder("encoder.onnx");model.getTransducer().setDecoder("decoder.onnx");model.getTransducer().setJoiner("joiner.onnx");
 c.setKeywordsFile("keywords.txt");c.setKeywordsScore(2.6f);c.setNumTrailingBlanks(1);c.setKeywordsThreshold(getSharedPreferences("p",0).getFloat("threshold",0.10f));
 engine=new KeywordSpotter(getAssets(),c);note("关键词模型就绪");
 }
 if(rec==null&&routed){dropRoute();if(routed){pauseFor(1500);continue;}}
 int pick=choose();
 if(decision!=pick){decision=pick;note("收音选择 · "+ListenMode.reasons[pick]);}
 boolean usePhone=ListenMode.usePhone(pick);
 if(rec!=null&&phoneInput!=usePhone){clear();continue;}
 if(rec==null){
 phoneInput=usePhone;boosted=phoneInput&&getSharedPreferences("p",0).getBoolean("mediaBoost",true);
 
 AudioDeviceInfo dst=out();
 if(dst==null)throw new IOException("未找到 FreeClip 通话设备");
 addr=dst.getAddress();
 if(!phoneInput){
 note("连接耳机麦克风");
 routed=audio.setCommunicationDevice(dst);
 if(!routed)throw new IOException("通话通道不可用");
 for(int i=0;i<25&&worn()&&!busy();i++){AudioDeviceInfo dev=audio.getCommunicationDevice();if(pendingTap||ListenMode.usePhone(choose())||dev!=null&&dev.getType()==7)break;Thread.sleep(100);}
 }
 if(!worn()||busy()||pendingTap||ListenMode.usePhone(choose())!=phoneInput)continue;
 AudioDeviceInfo input=null;
 for(AudioDeviceInfo x:audio.getDevices(1))if(x.getType()==(phoneInput?15:7)&&(phoneInput||x.getAddress().equals(dst.getAddress())))input=x;
 if(input==null)throw new IOException("找不到目标麦克风");
 rec=new AudioRecord(6,16000,16,2,Math.max(12800,AudioRecord.getMinBufferSize(16000,16,2)));
 if(!rec.setPreferredDevice(input))throw new IOException("输入切换失败");
 rec.startRecording();stream=engine.createStream("");
 }
 int n=rec.read(buf,0,buf.length);
 AudioDeviceInfo actual=rec.getRoutedDevice();
 if(n<=0||actual==null||actual.getType()!=(phoneInput?15:7)||(!phoneInput&&!actual.getAddress().equals(addr)))throw new IOException("录音路由不匹配");
 if(!worn()||busy()||pendingTap)continue;
 if(phoneInput&&pick!=2)note("手机麦克风监听");else note((phoneInput?(boosted?"媒体播放 · 手机增强收音":"媒体播放 · 手机收音"):"FreeClip 收音")+" · "+ears);
 
 for(short v:buf)peak=Math.max(peak,Math.abs((int)v));
 if(now()-meter>1000){
 level=peak==0?"静音":Math.round(20*Math.log10(peak/32768.0))+" dB";
 
 peak=0;meter=now();
 }
 if(!feed(buf,n))continue;
 boolean detected=false;
 while(engine.isReady(stream)){
  engine.decode(stream);
  if(!engine.getResult(stream).getKeyword().isEmpty()){detected=true;break;}
 }
 if(detected&&worn()&&!power.isInteractive()&&!busy()&&!pendingTap)wake();
 }catch(InterruptedException ex){break;}catch(Exception ex){note("暂停",ex);clear();Thread.sleep(3000);}
 }
 }catch(Throwable ex){note("服务异常",ex);stopSelf();}
 finally{clear();if(engine!=null)engine.release();if(done)note("已停止");}
 }
 static int crc(byte[] a){int c=0;for(int i=0;i<a.length-2;i++){c^=(a[i]&255)<<8;for(int j=0;j<8;j++)c=((c&32768)!=0?(c<<1)^4129:c<<1)&65535;}return c;}
}


