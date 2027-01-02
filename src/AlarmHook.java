package local.freeclip.assist;
import android.content.*;
import android.net.Uri;
import android.os.SystemClock;
import de.robv.android.xposed.*;

final class AlarmHook {
 final Entry entry;
 AlarmHook(Entry e){entry=e;}
 static final class Call {String ticket,answer="";}
 final ThreadLocal<Call> current=new ThreadLocal<>();
 void install(ClassLoader loader){
  Class<?> util=XposedHelpers.findClassIfExists("com.xiaomi.voiceassistant.instruction.utils.d",loader);
  if(util==null)return;
  XC_MethodHook write=new XC_MethodHook(){
   protected void afterHookedMethod(MethodHookParam m){
    Call call=current.get();
    if(call==null||m.hasThrowable()||m.args.length<2||!(m.args[0] instanceof Uri)
       ||!(m.args[1] instanceof ContentValues))return;
    try{
     Uri uri=(Uri)m.args[0];
     if(!"com.android.deskclock".equals(uri.getAuthority())||!uri.getPath().matches("/alarm(/[0-9]+)?/?"))return;
     Object result=m.getResult();
     boolean saved=result instanceof Uri?ContentUris.parseId((Uri)result)>0:Integer.valueOf(1).equals(result);
     ContentValues v=(ContentValues)m.args[1];
     String text=AlarmReply.confirmation(saved,v.getAsInteger("enabled"),v.getAsInteger("hour"),v.getAsInteger("minutes"));
     if(!text.isEmpty())call.answer=text;
    }catch(Throwable ignored){}
   }
  };
  XposedBridge.hookAllMethods(ContentResolver.class,"insert",write);
  XposedBridge.hookAllMethods(ContentResolver.class,"update",write);
  if(!XposedBridge.hookAllMethods(util,"addAlarm",new XC_MethodHook(){
   protected void beforeHookedMethod(MethodHookParam m){
    String id=entry.ticket;
    if(id==null||entry.submitted==0||SystemClock.elapsedRealtime()>=entry.expires)return;
    Call c=new Call();c.ticket=id;current.set(c);
    m.setObjectExtra("clipAlarm",c);
   }
   protected void afterHookedMethod(MethodHookParam m){
    Call c=(Call)m.getObjectExtra("clipAlarm");
    if(c==null)return;
    current.remove();
    synchronized(entry){
     if(!c.ticket.equals(entry.ticket)||entry.heard||entry.submitted==0)return;
     if(m.hasThrowable()||c.answer.isEmpty())entry.sendReply("Alarm.Unconfirmed","");
     else entry.sendReply("Alarm.Confirmed",c.answer);
    }
   }
  }).isEmpty())XposedBridge.log("FreeClip: alarm observer ready");
 }
}
