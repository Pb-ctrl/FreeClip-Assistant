package local.freeclip.assist;

// 2B31 enumerates paired devices. Only completed lists describe current links.
final class Links {
 static byte[] query(){
  byte[] b={90,0,5,0,43,49,1,0,0,0};
  int c=Tap.crc(b);b[8]=(byte)(c>>8);b[9]=(byte)c;return b;
 }
 private final byte[] states=new byte[257];
 private int size,seen,connected;
 long due,deadline;
 boolean pending,dirty;
 void begin(long t){
  size=seen=connected=0;java.util.Arrays.fill(states,(byte)0);
  pending=true;dirty=false;deadline=t+3000;due=t+30000;
 }
 void changed(long t){if(pending)dirty=true;else due=Math.min(due,t+350);}
 int accept(byte[] a){
  if(!pending||a.length<8||a[4]!=43||a[5]!=49)return 0;
  int count=-1,index=-1,state=-1,stop=a.length-2;boolean device=false;
  for(int j=6;j<stop;){
   if(j+2>stop)return -1;
   int k=a[j++]&255,n=a[j++]&255;if(j+n>stop)return -1;
   if(k==4)device=n==6;
   if(k==2||k==3||k==5){
    if(n<1||n>4)return -1;
    int v=0;for(int i=0;i<n;i++)v=(v<<8)|(a[j+i]&255);
    if(k==2)count=v;else if(k==3)index=v;else state=v;
   }
   j+=n;
  }
  if(!device)return 0;
  if(count<1||count>256||index<0||index>256||state<0||state>255||(size!=0&&count!=size))return -1;
  size=count;
  byte value=(byte)(state>0?2:1);
  if(states[index]!=0)return states[index]==value?0:-1;
  states[index]=value;seen++;if(state>0)connected++;
  if(seen!=size)return 0;
  return connected==0?-1:Math.min(2,connected);
 }
}
