package local.freeclip.assist;

import android.content.*;
import android.media.*;
import android.os.*;
import android.speech.tts.*;
import java.io.File;
import java.util.*;

final class Reply extends BroadcastReceiver {
 final Listen app;
 final Handler main=new Handler(Looper.getMainLooper());
 final SharedPreferences prefs;
 String token,route; Answer content=new Answer();
 boolean finished,started,ended,anticipated;
 long submitted,last,limit;
 TextToSpeech tts;
 MediaPlayer player;
 File wave;
 Reply(Listen app){
  this.app=app;
  prefs=app.getSharedPreferences("p",0);
  app.registerReceiver(this,new IntentFilter("local.freeclip.assist.REPLY"),Context.RECEIVER_EXPORTED);
 }
 synchronized String begin(){
  cancel();
  if(!prefs.getBoolean("speak",true))return null;
  finished=started=ended=anticipated=false;
  submitted=last=0;content=new Answer();route=app.addr;
  return token=UUID.randomUUID().toString();
 }
 synchronized void submitted(){if(token!=null)submitted=app.now();}
 public synchronized void onReceive(Context c,Intent i){
  if(token==null||!token.equals(i.getStringExtra("ticket"))||finished)return;
  String kind=i.getStringExtra("kind"),text=i.getStringExtra("answer");
  if(kind==null||text==null)return;
  if("played".equals(kind)){nativePlay();return;}
  if("Diag.Dark".equals(kind)){app.note("已保持息屏");return;}
  if(started||submitted==0)return;
  if("end".equals(kind)){ended=true;return;}
  if(!kind.matches("[A-Za-z.]{1,64}"))return;
  boolean isSpeech=kind.equals("SpeechSynthesizer.Speak");
  anticipated|=isSpeech;
  app.note(kind.equals("Alarm.Check")?"闹钟核对开始":kind.matches("Alarm[.](Verified|Confirmed)")?"闹钟变化已确认":kind.startsWith("Alarm.")?"闹钟结果待确认":kind.startsWith("Alerts.")?"闹钟处理事件":kind.endsWith(".Calculation")?"计算结果卡片":kind.startsWith("Template.FrontendPage")?"动态回答卡片":text.isEmpty()?"回答类型":"收到文字回答");
  if(content.add(kind,text))last=app.now();
  }
 synchronized void nativePlay(){
  if(token==null||finished||submitted==0)return;
  app.note("原生已播放 · 取消补播");cancel();
 }
 boolean eligible(){
  return app.worn()&&app.allowedScreen()&&app.audio.getMode()==AudioManager.MODE_NORMAL&&prefs.getBoolean("speak",true);
 }
 AudioDeviceInfo headphones(){
  for(AudioDeviceInfo d:app.audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS))
   if(d.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP&&route!=null&&!route.isEmpty()&&route.equals(d.getAddress()))return d;
  return null;
 }
 synchronized boolean waiting(){
  if(token==null||finished||submitted==0)return false;
  long now=app.now();
  if(!eligible()){cancel();return false;}
  if(started){
   if(now>limit||headphones()==null){app.note("补播已取消");cancel();return false;}
   return true;
  }
  if(last==0)return now-submitted<(content.streaming?12000:4900);
  if(content.streaming&&!ended&&now-last<3000&&now-submitted<28000)return true;
  long grace=anticipated?5400:(ended?2100:3300);
  if(now-submitted>30000){cancel();return false;}
  if(now-submitted<grace||now-last<1500)return true;
  if(headphones()==null||app.audio.isMusicActive()){
   if(now-submitted<7500)return true;
   app.note("媒体正在播放或耳机不可用 · 跳过");cancel();return false;
  }
  String text=content.value();
  if(text.trim().isEmpty()||text.length()>TextToSpeech.getMaxSpeechInputLength()){
   app.note("回答过长或为空 · 跳过");cancel();return false;
  }
  started=true;limit=now+22000;
  String id=token;
  app.note("仅文字 · 正在合成");
  main.post(()->init(id,text));
  return true;
 }
 synchronized void init(String id,String text){
  if(!id.equals(token))return;
  try{tts=new TextToSpeech(app,status->main.post(()->synth(id,text,status)),"com.xiaomi.mibrain.speech");}
  catch(Exception e){fail(id,"合成引擎不可用");}
 }
 synchronized void synth(String id,String text,int status){
  if(!id.equals(token))return;
  try{
   if(status!=TextToSpeech.SUCCESS||tts.setLanguage(Locale.SIMPLIFIED_CHINESE)<0){fail(id,"中文语音不可用");return;}
   wave=File.createTempFile("clip-",".wav",app.getCacheDir());
   tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
    public void onStart(String key){}
    public void onError(String key){main.post(()->fail(id,"合成失败"));}
    public void onDone(String key){main.postDelayed(()->play(id),300);}
   });
   if(tts.synthesizeToFile(text,new Bundle(),wave,id)!=0)fail(id,"合成请求失败");
  }catch(Exception e){fail(id,"合成异常");}
 }
 synchronized void play(String id){
  if(!id.equals(token))return;
  try{
   AudioDeviceInfo dest=headphones();
   if(!eligible()||dest==null||app.audio.isMusicActive()){fail(id,"音频占用 · 跳过");return;}
   MediaPlayer p=player=new MediaPlayer();
   p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
   p.setDataSource(wave.getAbsolutePath());
   p.setVolume(0,0);
   p.setOnCompletionListener(x->fail(id,"补播完成"));
   p.setOnErrorListener((x,a,b)->{fail(id,"播放异常");return true;});
   p.prepare();
   if(!p.setPreferredDevice(dest)){fail(id,"无法指定耳机");return;}
   p.addOnRoutingChangedListener((AudioRouting.OnRoutingChangedListener)x->checkRoute(id),main);
   p.start();main.postDelayed(()->unmute(id,0),80);
  }catch(Exception e){fail(id,"无法播放合成音频");}
 }
 synchronized void checkRoute(String id){
  if(!id.equals(token)||player==null)return;
  AudioDeviceInfo d=player.getRoutedDevice();
  if(d!=null&&(d.getType()!=8||!route.equals(d.getAddress())))fail(id,"输出切换 · 停止补播");
 }
 synchronized void unmute(String id,int round){
  if(!id.equals(token)||player==null)return;
  try{
   AudioDeviceInfo d=player.getRoutedDevice();
   if(d==null&&round<4){main.postDelayed(()->unmute(id,round+1),50);return;}
   if(!eligible()||d==null||d.getType()!=8||!route.equals(d.getAddress())){fail(id,"未确认耳机输出");return;}
   limit=app.now()+player.getDuration()+3000L;
   player.seekTo(0);player.setVolume(1,1);app.note("FreeClip 正在补播");
  }catch(Exception e){fail(id,"耳机播放失败");}
 }
 synchronized void fail(String id,String message){
  if(id.equals(token)){app.note(message);cancel();}
 }
 synchronized void cancel(){
  token=null;finished=true;content=new Answer();
  if(player!=null){player.release();player=null;}
  if(tts!=null){tts.shutdown();tts=null;}
  if(wave!=null){wave.delete();wave=null;}
 }
 void destroy(){app.unregisterReceiver(this);cancel();}
}
