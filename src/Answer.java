package local.freeclip.assist;

// One instance per assistant turn. Never concatenate alternate cards.
final class Answer {
 String card="",stream="",speech="",alarm="",page=""; int pageRank;
 int rank;
 boolean streaming,overflow;
 boolean add(String kind,String text){
  if(kind.equals("Template.StyleToastStreamStart"))streaming=true;
  if(text==null||text.trim().isEmpty()||text.length()>10000)return false;
  if(kind.equals("Alarm.Confirmed")||kind.equals("Alarm.Verified")){
   if(text.equals(alarm))return false;
   alarm=text;return true;
  }
  if(kind.startsWith("Template.FrontendPage.")){
   int p=kind.endsWith(".ToSpeak")?4:kind.endsWith(".Calculation")?3:kind.endsWith(".ExtraText")?1:2;
   if(p<pageRank||text.equals(page))return false;
   pageRank=p;page=text;return true;
  }
  if(kind.equals("Template.ToastStream")){
   streaming=true;
   if(stream.endsWith(text)||stream.startsWith(text))return false;
   if(stream.length()+text.length()>20000){overflow=true;return false;}
   stream=text.startsWith(stream)?text:stream+text;
   return true;
  }
  if(kind.equals("SpeechSynthesizer.Speak")){
   if(text.equals(speech))return false;
   speech=text;return true;
  }
  int priority=kind.equals("Template.Calculator")?3:kind.equals("Template.Toast")?1:2;
  if(priority<rank||text.equals(card))return false;
  rank=priority;card=text;return true;
 }
 String value(){
  String v=overflow?"":!stream.isEmpty()?stream:!card.isEmpty()?card:!page.isEmpty()?page:!speech.isEmpty()?speech:alarm;
  return v.replaceAll("\\[([^\\]]+)\\]\\(https?://[^)]+\\)","$1").replace("**","").replace("`","").trim();
 }
}
