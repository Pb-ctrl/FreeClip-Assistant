package local.freeclip.assist;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.SystemClock;
import java.util.*;

final class AlarmCheck {
 final Entry entry;
 final String token;
 final Context context;
 volatile Map<Long,Integer> before;
 boolean started;
 AlarmCheck(Entry e){
  entry=e;token=e.ticket;context=e.parent;
  new Thread(()->{before=read();},"ClipAlarmBaseline").start();
 }
 Map<Long,Integer> read(){
  Map<Long,Integer> rows=new HashMap<>();
  try(Cursor c=context.getContentResolver().query(Uri.parse("content://com.android.deskclock/alarm"),
      new String[]{"_id","hour","minutes","enabled","type"},null,null,null)){
   if(c==null)return null;
   while(c.moveToNext()){
    if(c.getInt(3)!=1||c.getInt(4)!=0||c.isNull(1)||c.isNull(2))continue;
    int h=c.getInt(1),m=c.getInt(2);
    if(h>=0&&h<24&&m>=0&&m<60)rows.put(c.getLong(0),60*h+m);
   }
   return rows;
  }catch(Throwable ignored){return null;}
 }
 boolean valid(){
  return token!=null&&token.equals(entry.ticket)&&entry.check==this&&!entry.heard&&entry.submitted>0&&SystemClock.elapsedRealtime()-entry.submitted<4700;
 }
 void observe(String kind,Object payload){
  if(started||!valid())return;
  boolean alarm=false;
  if(kind.equals("Template.Query"))alarm=AlarmReply.request(Entry.asText(Entry.get(payload,"getText")));
  if(kind.equals("Alerts.SetAlert"))alarm="ALARM".equals(String.valueOf(Entry.get(payload,"getType")));
  if(kind.equals("Alerts.SetAlerts")){
   Object list=Entry.get(payload,"getAlerts");
   if(list instanceof List)for(Object a:(List<?>)list)if("ALARM".equals(String.valueOf(Entry.get(a,"getType"))))alarm=true;
  }
  if(!alarm)return;
  started=true;entry.sendReply("Alarm.Check","");
  new Thread(()->{
   for(int wait:new int[]{350,650,1200,1050}){
    SystemClock.sleep(wait);
    synchronized(entry){if(!valid())return;}
    Map<Long,Integer> after=read();
    synchronized(entry){
     if(!valid())return;
     if(before==null||after==null){entry.sendReply("Alarm.ReadUnavailable","");return;}
     String text=AlarmReply.changed(before,after);
     if(!text.isEmpty()){entry.sendReply("Alarm.Verified",text);return;}
    }
   }
   synchronized(entry){if(valid())entry.sendReply("Alarm.NoUniqueChange","");}
  },"ClipAlarmCheck").start();
 }
}
