package local.freeclip.assist;
final class SoftCue {
 static short[] samples(){
  // Keep the silent loop starting at sample 4010 intact.
  short[] pcm=new short[4480];
  for(int j=0;j<2;j++){
   int hz=j==0?440:550, peak=j==0?1850:1500;
   for(int i=0;i<1450;i++){
    double phase=Math.min(1.0,Math.min(i/320.0,(1449-i)/544.0));
    double envelope=.5-.5*Math.cos(Math.PI*phase);
    pcm[320+j*2090+i]=(short)Math.round(peak*envelope*Math.sin(2*Math.PI*hz*i/16000));
   }
  }
  return pcm;
 }
}
