package local.freeclip.assist;
import android.content.*;
import android.net.Uri;
import android.database.Cursor;
import android.os.Bundle;
public class TapBridge extends ContentProvider {
 public boolean onCreate(){return true;}
 public Bundle call(String method,String arg,Bundle extras){
  if(!"com.miui.voiceassist".equals(getCallingPackage()))return null;
  Listen service=Listen.current;
  if(service==null)return null;
  if("assist".equals(method)){service.note("助手活动入口");return null;}
  if(!"bluetooth".equals(method))return null;
  service.note("蓝牙服务入口");
  Bundle result=new Bundle();
  result.putBoolean("accepted",service.requestTap());return result;
 }
 public Cursor query(Uri u,String[] p,String s,String[] a,String sort){return null;}
 public String getType(Uri u){return null;}
 public Uri insert(Uri u,ContentValues v){return null;}
 public int delete(Uri u,String s,String[] a){return 0;}
 public int update(Uri u,ContentValues v,String s,String[] a){return 0;}
}

