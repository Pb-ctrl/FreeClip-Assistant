package local.freeclip.assist;
final class AlarmReply {
 static boolean request(String q){
  if(q.matches(".*(取消|删除|关闭|关掉|查询|查看|有哪些|有没有|几个|不要|别设|不用|闹钟吗|倒计时|计时器).*"))return false;
  return q.matches(".*(闹钟|闹铃|叫我起床|叫醒我|叫我起来|[定订设].{0,18}点.{0,6}的?闹).*");
 }
 static String changed(java.util.Map<Long,Integer> old,java.util.Map<Long,Integer> now){
  Integer found=null;
  if(!now.keySet().containsAll(old.keySet()))return "";
  for(Long id:now.keySet())if(!now.get(id).equals(old.get(id))){
   if(found!=null)return "";
   found=now.get(id);
  }
  return found==null?"":confirmation(true,1,found/60,found%60);
 }
 static String confirmation(boolean saved,Integer enabled,Integer hour,Integer minute){
  if(!saved||enabled==null||enabled!=1||hour==null||minute==null||
     hour<0||hour>23||minute<0||minute>59)return "";
  return "已设置"+hour+"点"+(minute==0?"整":(minute<10?"零":"")+minute+"分")+"的闹钟。";
 }
}
