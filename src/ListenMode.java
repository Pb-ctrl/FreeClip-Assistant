package local.freeclip.assist;
final class ListenMode {
 static long wearDelay(boolean call){return call?850L:30000L;}
 static long retryDelay(boolean recent,boolean offline){return recent?1200L:offline?30000L:6000L;}
 static boolean reconnectTarget(String name,boolean done){return !done&&"HUAWEI FreeClip".equalsIgnoreCase(name);}
 static boolean guardMusic(boolean held,boolean allow){return held&&allow;}
 static final int SMART=0, PHONE=1, DIRECT=2, ONLY=3;
 static final String[] labels={"智能切换","手机监听","耳机直听","仅双击唤醒"};
 static int migrate(boolean only,boolean friendly){return only?ONLY:friendly?SMART:DIRECT;}
 static int preset(int l,int r){return l==0&&r==1?0:l==1&&r==0?1:l==0&&r==0?2:3;}
 static int action(int preset,int side,int custom){return preset==3?custom:preset==2||side==preset?0:1;}
 static final String[] reasons={"仅连接手机","双设备连接","播放媒体，音质优先","连接数未知，按设置使用耳机","连接数未知，按设置使用手机","手动手机监听","手动耳机直听","仅双击唤醒","等待耳机返回连接数","等待音乐恢复"};
 static boolean yieldAllowed(boolean routed,boolean engaged,boolean busy,long age){
  return routed&&!engaged&&!busy&&age>=0&&age<=2500;
 }
 static int decide(int mode,int count,boolean music,boolean quality,boolean unknownPhone){
  if(mode==ONLY)return 7;
  if(mode==PHONE)return 5;
  if(mode==DIRECT)return music?2:6;
  if(count>=2)return 1;
  if(count!=1)return unknownPhone?4:3;
  return music&&quality?2:0;
 }
 static boolean usePhone(int reason){return reason==1||reason==2||reason==4||reason==5||reason==8||reason==9;}
 static final String KEY="dualFriendly";
 static final boolean DEFAULT=true;
 static boolean phone(boolean friendly,boolean music){return friendly||music;}
 static long receiptDelay(long now,long deadline,boolean submitted,boolean idle){
  return submitted&&idle&&deadline>now?Math.min(9200,deadline-now):0;
 }
 static boolean target(int type,String address,String expected){
  return type==7&&expected!=null&&!expected.isEmpty()&&expected.equals(address);
 }
}
