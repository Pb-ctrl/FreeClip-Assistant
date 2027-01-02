package local.freeclip.assist;
import android.content.SharedPreferences;
import java.io.*;
final class GestureSync {
 final Listen host;
 final SharedPreferences prefs;
 int[] config;
 int pending=-1,expected;
 String stable="";
 long since,sent;
 boolean blocked;
 GestureSync(Listen h){host=h;prefs=h.getSharedPreferences("p",0);}
 void read(OutputStream out)throws IOException{out.write(Tap.frame(32,0,0));}
 void accept(int[] v){
  if(v==null||!Tap.supports(v)){blocked=true;Listen.gestureState="同步未确认，请在华为官方应用核对";host.note("双击配置未确认");return;}
  config=v;
  Listen.gestureState="耳机回读 · 左 "+Tap.label(v[0])+" / 右 "+Tap.label(v[1]);
  if(pending>=0){
   if(v[pending]!=expected){blocked=true;Listen.gestureState="同步未确认，请在华为官方应用核对";host.note("手势回读不符，停止写入");}
   else host.note("手势回读成功");
   pending=-1;
  }else host.note("双击配置已读取");
 }
 void sync(OutputStream out,String ears)throws IOException{
  long t=host.now();
  if(blocked||config==null)return;
  if(pending>=0){if(t-sent>3000){blocked=true;Listen.gestureState="同步未确认，请在华为官方应用核对";host.note("手势回读超时，停止写入");}return;}
  if(!stable.equals(ears)){stable=ears;since=t;return;}
  if(t-since<900||t>=host.fresh||host.busy()||host.until!=0)return;
  for(int i=0;i<2;i++){
   int value=Tap.want(ears,i,prefs.getInt(i==0?"tapL":"tapR",i));
   if(config[i]==value)continue;
   if(value<0||value>7||(config[2]&(1<<value))==0){blocked=true;Listen.gestureState="同步未确认，请在华为官方应用核对";host.note("跳过不支持的手势");return;}
   Listen.gestureState="正在同步手势";pending=i;expected=value;sent=t;
   host.note(ears.equals("10")||ears.equals("01")?"切换单耳双击":"应用双耳配置");
   out.write(Tap.frame(31,i+1,value));read(out);return;
  }
 }
}
