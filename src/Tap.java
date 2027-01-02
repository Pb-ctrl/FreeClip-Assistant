package local.freeclip.assist;
final class Tap {
 static int crc(byte[] a){int c=0;for(int i=0;i<a.length-2;i++){c^=(a[i]&255)<<8;for(int j=0;j<8;j++)c=((c&32768)!=0?(c<<1)^4129:c<<1)&65535;}return c;}
 static boolean validMode(boolean only,int left,int right){return !only||left==0||right==0;}
 static String label(int code){return code==0?"语音助手":code==1?"播放暂停":code==2?"下一首":code==7?"上一首":"其他";}
 static boolean supports(int[] config){return config.length==3&&(config[2]&3)==3;}
 static int want(String ears,int side,int normal){
  return (side==0&&"10".equals(ears))||(side==1&&"01".equals(ears))?0:normal;
 }
 static byte[] frame(int cmd,int side,int action){
  byte[] b=side==0?new byte[]{90,0,7,0,1,32,1,0,2,0,0,0}:new byte[]{90,0,6,0,1,31,(byte)side,1,(byte)action,0,0};
  int c=crc(b);b[b.length-2]=(byte)(c>>8);b[b.length-1]=(byte)c;return b;
 }
 static int[] parse(byte[] a){
  int[] v={-1,-1,0};
  for(int i=6;i+1<a.length-2;){
   int k=a[i++]&255,n=a[i++]&255;if(i+n>a.length-2)return null;
   if((k==1||k==2)&&n==1)v[k-1]=a[i]&255;
   if(k==3)for(int j=i;j<i+n;j++)if(a[j]>=0&&a[j]<8)v[2]|=1<<a[j];
   i+=n;
  }
  return v[0]<0||v[1]<0?null:v;
 }
}
