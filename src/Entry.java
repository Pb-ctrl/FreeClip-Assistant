package local.freeclip.assist;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import android.service.voice.VoiceInteractionService;
import android.content.*;
import android.media.*;
import android.os.SystemClock;
import android.app.Service;
import android.os.Bundle;
import android.os.ResultReceiver;
import java.nio.*;
public class Entry implements IXposedHookLoadPackage {
 volatile Service parent;
 volatile AlarmCheck check;
 volatile String ticket;
 volatile long submitted;
 String dialog;
 boolean heard;
 static Object get(Object x,String method){
 if(x==null)return null;
 try{return XposedHelpers.callMethod(x,method);}catch(Throwable ignored){return null;}
 }
 static Object unpack(Object x){
 if(x==null)return null;
 if(x.getClass().getName().endsWith(".Optional"))return get(x,"get");
 return x;
 }
 static String asText(Object value){
 if(value==null)return "";
 if(!(value instanceof CharSequence)&&!(value instanceof Number))value=get(value,"get");
 if(value instanceof Number)return value.toString();
 return value instanceof CharSequence?value.toString().trim():"";
 }
 synchronized void sendReply(String kind,String value){
 if(ticket==null||parent==null||SystemClock.elapsedRealtime()>=expires)return;
 try{
 Intent i=new Intent("local.freeclip.assist.REPLY").setPackage("local.freeclip.assist").addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
 parent.sendBroadcast(i.putExtra("ticket",ticket).putExtra("kind",kind).putExtra("answer",value));
 }catch(Throwable ignored){}
 }
 synchronized void played(){
 if(ticket==null||heard||submitted==0||SystemClock.elapsedRealtime()>=expires)return;
 heard=true;sendReply("played","");
 }
 synchronized void instruction(Object item){
 if(ticket==null||item==null||SystemClock.elapsedRealtime()>=expires)return;
 String type=asText(get(item,"getFullName"));
 String id=asText(get(item,"getDialogId"));
 if(type.equals("SpeechRecognizer.RecognizeResult")){if(dialog==null&&!id.isEmpty())dialog=id;return;}
 if(submitted==0||heard)return;
 if(dialog!=null&&!id.isEmpty()&&!dialog.equals(id))return;
 if(check!=null&&(type.equals("Template.Query")||type.startsWith("Alerts.SetAlert"))){
 try{check.observe(type,get(item,"getPayload"));}catch(Throwable ignored){}
 }
 if(type.matches("Alerts[.][A-Za-z]{1,50}")){sendReply(type,"");return;}
 if(!type.startsWith("Template.")&&!type.equals("SpeechSynthesizer.Speak")&&!type.equals("Dialog.Finish")&&!type.equals("Nlp.FinishAnswer")&&!type.equals("FullScreenTemplate.Dialog"))return;
 if(dialog==null&&!id.isEmpty())dialog=id;
 if(type.equals("Template.StyleToastStreamFinish")||type.equals("Dialog.Finish")||type.equals("Nlp.FinishAnswer")){sendReply("end","");return;}
 Object payload=get(item,"getPayload");
 String text="";
 if(type.equals("Template.FrontendPage")||type.equals("Template.H5Page")){
 try{
 Object extra=unpack(get(payload,"getExtraData"));
 PageText page=new PageText(asText(get(extra,"getQuery")));
 page.extra(asText(get(extra,"getToSpeak")),asText(get(extra,"getText")));
 String category=(asText(get(payload,"getParamType"))+" "+asText(get(payload,"getCardType"))).toLowerCase(java.util.Locale.ROOT);
 boolean calc=category.contains("calculat")||category.contains("arithmetic");
 page.parse(unpack(get(payload,"getInstructions")),calc);
 page.parse(unpack(get(payload,"getParam")),calc);
 sendReply("Template.FrontendPage."+page.source,page.answer);
 }catch(Throwable ignored){sendReply("Template.FrontendPage.Unreadable","");}
 return;
 }
 if(type.equals("Template.ToastStream"))text=asText(get(payload,"getMarkdownText"));
 if(type.equals("Template.Calculator")){
 text=asText(get(payload,"getValue"));
 if(text.isEmpty())text=asText(get(payload,"getApproximateValue"));
 if(!text.isEmpty())text+=asText(get(payload,"getResultUnit"));
 }
 if(type.equals("Template.Toast")||type.equals("Template.General")||type.equals("Template.Answer")||type.equals("Template.RichText")||type.equals("SpeechSynthesizer.Speak")||type.equals("FullScreenTemplate.Dialog")){
 for(String method:new String[]{"getText","getAnswer","getContent","getDescription"}){
 text=asText(get(payload,method));if(!text.isEmpty())break;
 }
 }
 if(type.equals("SpeechSynthesizer.Speak")&&text.isEmpty())text=PageText.plain(asText(get(payload,"getTextWithTag")));
 if(type.matches("[A-Za-z.]{1,64}"))sendReply(type,text.length()<=10000?text:"");
 }
 volatile ResultReceiver callback, diagnostics; volatile long expires;
 volatile long ignoreBefore;
 long lastSent, voicedMs;
 boolean ready;
 double noise;
 synchronized void observe(AudioRecord r,Object[] args,int count){
 ResultReceiver cb=callback;long t=SystemClock.elapsedRealtime();
 if(cb==null||t>=active||count<=0||r.getAudioSource()!=1||r.getAudioFormat()!=2)return;
 if(!ready){
 AudioDeviceInfo d=r.getRoutedDevice();
 if(d==null||d.getType()!=7)return;
 ready=true;cb.send(1,null);
 }
 if(t<ignoreBefore)return;
 Object buf=args[0];int start=args.length>=3&&!(buf instanceof ByteBuffer)?(int)args[1]:0;
 int n=buf instanceof short[]?count:count/2;
 if(n<16)return;
 ByteBuffer bb=buf instanceof ByteBuffer?((ByteBuffer)buf).duplicate().order(ByteOrder.nativeOrder()):null;
 long power=0;int crossings=0,prev=0;
 for(int j=0;j<n;j++){
 int v;
 if(buf instanceof short[])v=((short[])buf)[start+j];
 else if(buf instanceof byte[]){byte[] a=(byte[])buf;int k=start+2*j;v=(a[k]&255)|(a[k+1]<<8);}
 else if(bb!=null)v=bb.getShort(j*2);
 else return;
 if((v<0)!=(prev<0))crossings++;
 power+=(long)v*v;prev=v;
 }
 double rms=Math.sqrt(power/(double)n);
 long ms=Math.max(1,1000L*n/(r.getSampleRate()*r.getChannelCount()));
 if(rms>Math.max(100,noise*2.7)&&crossings<n*0.48){
 voicedMs=Math.min(250,voicedMs+ms);
 if(voicedMs>=75&&t-lastSent>=85){cb.send(2,null);lastSent=t;}
 }else{
 voicedMs=Math.max(0,voicedMs-ms);
 noise=noise*.94+Math.min(450,rms)*.06;
 }
 }
 volatile long active, darkUntil; volatile AudioManager audio;
 public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p){
 if("com.miui.voiceassist".equals(p.processName)){
 Class<?> cls=XposedHelpers.findClassIfExists("com.xiaomi.voiceassistant.VoiceService",p.classLoader);
 if(cls==null)return;
 XposedBridge.hookAllMethods(cls,"onStartCommand",new XC_MethodHook(){
 protected void beforeHookedMethod(MethodHookParam m){
 Intent i=(Intent)m.args[0];if(i==null)return;
 if(!i.getBooleanExtra("local.freeclip.input",false)&&!i.getBooleanExtra("clip.stop",false)){
  String act=i.getAction(),from=i.getStringExtra("voice_assist_start_from_key");
  boolean bt=Intent.ACTION_VOICE_COMMAND.equals(act)||(Intent.ACTION_ASSIST.equals(act)&&"headset".equals(from))||
   ("com.xiaoai.ACTION_BLUETOOTH_START_VOICEASSIST".equals(act)&&i.getBooleanExtra("bluetooth_param",true)&&"bluetooth_voice_key".equals(from));
  if(bt)try{
   Service v=(Service)m.thisObject;
   Bundle ans=v.getContentResolver().call(android.net.Uri.parse("content://local.freeclip.assist.tap"),"bluetooth",null,null);
   if(bt&&ans!=null&&ans.getBoolean("accepted")){m.setResult(Service.START_NOT_STICKY);return;}
  }catch(RuntimeException unavailable){XposedBridge.log("FreeClip: handoff unavailable");}
 }
 callback=null;active=0;darkUntil=0;
 if("com.xiaoai.ACTION_BLUETOOTH_START_VOICEASSIST".equals(i.getAction())&&!i.getBooleanExtra("bluetooth_param",true)&&ticket!=null){
 submitted=SystemClock.elapsedRealtime();expires=submitted+30000;
 }else{ticket=null;submitted=0;}
 if(i.getBooleanExtra("local.freeclip.input",false)&&i.getBooleanExtra("bluetooth_param",false)){
 Service service=(Service)m.thisObject;
 parent=service;dialog=null;heard=false;ticket=i.getStringExtra("clip.ticket");
 check=null;
 if(ticket!=null)try{check=new AlarmCheck(Entry.this);}catch(Throwable ignored){}
 if(!service.getSystemService(android.os.PowerManager.class).isInteractive())
 darkUntil=SystemClock.elapsedRealtime()+2200;
 audio=((Service)m.thisObject).getSystemService(AudioManager.class);active=SystemClock.elapsedRealtime()+16500;
 ignoreBefore=SystemClock.elapsedRealtime()+920;voicedMs=0;lastSent=0;ready=false;noise=38;
 callback=i.getParcelableExtra("clip.events");if(callback!=null){diagnostics=callback;expires=SystemClock.elapsedRealtime()+24000;callback.send(3,null);}
 }
 }});
 XposedBridge.hookAllMethods(android.os.PowerManager.WakeLock.class,"acquireLocked",new XC_MethodHook(){
 protected void beforeHookedMethod(MethodHookParam m){
 if(SystemClock.elapsedRealtime()>=darkUntil)return;
 if(!"xiaoai:ScreenWakeLockManager".equals(XposedHelpers.getObjectField(m.thisObject,"mTag")))return;
 int flags=XposedHelpers.getIntField(m.thisObject,"mFlags");
 if((flags&0x10000000)==0)return;
 m.setObjectExtra("clipFlags",Integer.valueOf(flags));
 XposedHelpers.setIntField(m.thisObject,"mFlags",1);
 sendReply("Diag.Dark","");
 }
 protected void afterHookedMethod(MethodHookParam m){
 Integer old=(Integer)m.getObjectExtra("clipFlags");
 if(old!=null)XposedHelpers.setIntField(m.thisObject,"mFlags",old);
 }
 });
 try{new AlarmHook(this).install(p.classLoader);}catch(Throwable ignored){XposedBridge.log("FreeClip: alarm observer unavailable");}
 Class<?> engine=XposedHelpers.findClassIfExists("p31.g",p.classLoader);
 if(engine!=null)for(String method:new String[]{"onNlpResult","onFlowableInstruction"}){
 XposedBridge.hookAllMethods(engine,method,new XC_MethodHook(){
 protected void beforeHookedMethod(MethodHookParam m){
 if(ticket==null||SystemClock.elapsedRealtime()>=expires||m.args.length!=3)return;
 Object part=m.args[1];
 if(part instanceof Object[]){for(Object item:(Object[])part)instruction(item);}else instruction(part);
 }
 });
 }
 XposedBridge.hookAllMethods(android.media.AudioTrack.class,"play",new XC_MethodHook(){
 protected void afterHookedMethod(MethodHookParam m){
 if(!m.hasThrowable()&&ticket!=null&&submitted!=0&&((android.media.AudioTrack)m.thisObject).getPlayState()==3)played();
 }
 });
 if(engine!=null)for(String name:new String[]{"onError","onNlpResult","onPlayBegin","onPlayFinish","onRequestStopped","onAsrResult"}){
 XposedBridge.hookAllMethods(engine,name,new XC_MethodHook(){
 protected void beforeHookedMethod(MethodHookParam m){
 ResultReceiver target=diagnostics;
 if(target==null||SystemClock.elapsedRealtime()>=expires)return;
 int event=0;
 switch(name){
 case "onError":event=5;break;
 case "onNlpResult":event=6;break;
 case "onPlayBegin":played();event=7;break;
 case "onPlayFinish":event=8;break;
 case "onRequestStopped":event=9;break;
 case "onAsrResult":event=10;break;
 }
 try{
 Bundle info=new Bundle();
 if(event==5&&m.args.length>0)info.putInt("error",((Number)XposedHelpers.callMethod(m.args[0],"getErrorCode")).intValue());
 target.send(event,info);
 }catch(Throwable ignored){}
 }
 });
 }
 if(engine!=null)XposedBridge.hookAllMethods(engine,"onAsrResult",new XC_MethodHook(){
 protected void beforeHookedMethod(MethodHookParam m){
 long t=SystemClock.elapsedRealtime();
 if(t>=active||t<ignoreBefore)return;
 
 ResultReceiver cb=callback;if(cb!=null)cb.send(4,null);
 }
 });
 XposedBridge.hookAllMethods(AudioRecord.class,"read",new XC_MethodHook(){
 protected void afterHookedMethod(MethodHookParam m){
 if(callback==null||m.hasThrowable()||SystemClock.elapsedRealtime()>=active)return;
 try{observe((AudioRecord)m.thisObject,m.args,(int)m.getResult());}catch(Exception ignored){}
 }
 });
 return;
 }
 if(!"com.miui.voiceassist:core".equals(p.processName))return;
 XposedBridge.hookAllMethods(VoiceInteractionService.class,"onCreate",new XC_MethodHook(){
 protected void afterHookedMethod(MethodHookParam param){
 VoiceInteractionService v=(VoiceInteractionService)param.thisObject;
 if(!v.getClass().getName().equals("com.xiaomi.voiceassistant.AssistInteractionService"))return;
 v.registerReceiver(new BroadcastReceiver(){public void onReceive(Context c,Intent i){
 try{v.startService(new Intent("com.xiaoai.ACTION_BLUETOOTH_START_VOICEASSIST").setPackage("com.miui.voiceassist").putExtra("voice_assist_start_from_key","bluetooth_voice_key").putExtra("bluetooth_param",true).putExtra("local.freeclip.input",true).putExtra("clip.music",i.getStringExtra("clip.music")).putExtra("clip.ticket",i.getStringExtra("clip.ticket")).putExtra("clip.events",(ResultReceiver)i.getParcelableExtra("clip.events")));if(isOrderedBroadcast())setResultCode(1);}catch(Exception ignored){}
 }},new IntentFilter("local.freeclip.assist.WAKE"),"local.freeclip.assist.permission.WAKE",null,Context.RECEIVER_EXPORTED);
 }
 });
 }
}
