package local.freeclip.assist;

import org.json.*;
import java.util.Locale;

/** Accept only reply fields, never walk page history, buttons, URLs or the user query. */
final class PageText {
 private final String query;
 private int budget=150, score;
 String answer="",source="Empty";
 PageText(String question){query=normalize(question);}
 private static String normalize(String s){return s==null?"":s.replaceAll("[\\s，。？！,!?]+","");}
 static String plain(String s){
  if(s==null||s.length()>10000)return "";
  String v=s.trim();
  if(v.startsWith("{")||v.startsWith("[")||v.contains("://")||v.matches("(?is).*<(script|style|html|iframe)\\b.*"))return "";
  v=v.replaceAll("(?i)</?(speak|voice|prosody|say-as|break|p|s|emphasis|sub|phoneme|audio|br|span|b|strong)\\b[^>]*>"," ").trim();
  if(v.matches("(?s).*<[a-zA-Z/][^>]*>.*")||v.matches("(?i)null|undefined|true|false|loading|加载中[.。…]*|请稍等[.。…]*|正在计算[.。…]*"))return "";
  return v;
 }
 private void accept(String s,int priority,String from){
  if(priority<=score)return;
  String v=plain(s);
  if(v.isEmpty()||normalize(v).equals(query))return;
  answer=v;score=priority;source=from;
 }
 void extra(String speech,String text){accept(speech,100,"ToSpeak");accept(text,65,"ExtraText");}
 private static String scalar(JSONObject o,String... keys){
  for(String k:keys){
   Object v=o.opt(k);
   if((v instanceof String||v instanceof Number)&&!v.toString().trim().isEmpty())return v.toString().trim();
  }
  return "";
 }
 void parse(Object raw,boolean calc){
  if(raw==null||score==100)return;
  try{walk(raw.toString(),calc,0,"");}catch(Exception|StackOverflowError ignored){}
 }
 private void walk(Object obj,boolean calc,int depth,String parent)throws JSONException {
  if(obj==null||depth>9||--budget<0)return;
  if(obj instanceof String){
   String s=((String)obj).trim();
   if(s.length()>131072||!(s.startsWith("{")||s.startsWith("[")))return;
   obj=new JSONTokener(s).nextValue();
  }
  if(obj instanceof JSONArray){
   JSONArray arr=(JSONArray)obj;
   for(int i=0;i<Math.min(arr.length(),24)&&budget>0;i++)walk(arr.opt(i),calc,depth+1,parent);
   return;
  }
  if(!(obj instanceof JSONObject))return;
  JSONObject o=(JSONObject)obj,head=o.optJSONObject("header");
  String name=(scalar(o,"name","type","cardType","card_type","paramType","param_type")+" "+(head==null?"":scalar(head,"name"))).toLowerCase(Locale.ROOT);
  if(name.matches(".*(query|suggestion|recommend|history|recognizer|recognizeresult|request|loading).*"))return;
  boolean math=calc||name.contains("calculat")||name.contains("arithmetic")||o.has("expression")||o.has("calculator_type")||o.has("result_unit");
  String question=scalar(o,"query","question");
  String speech=scalar(o,"to_speak","toSpeak","answerText","answer_text","resultText","result_text","displayAnswer");
  if(!speech.equals(question))accept(speech,90,"AnswerText");
  if(math){
   String value=scalar(o,"value","result","answer","approximate_value","approximateValue","displayValue","resultValue");
   String unit=scalar(o,"result_unit","resultUnit","unit");
   if(!value.isEmpty()&&!value.equals(question)){
    if(unit.length()<24&&!value.endsWith(unit))value+=unit;
    accept(value,95,"Calculation");
   }
  }
  String answerField=scalar(o,"answer","calculationResult","calcResult","calculateResult");
  if(!answerField.equals(question))accept(answerField,85,"Answer");
  String result=scalar(o,"result");
  if(!result.equals(question)&&result.matches("[-+−≈]?[0-9][0-9.,，]*(?:[eE][+-]?[0-9]+)?[%％]?"))accept(result,78,"NumericResult");
  if(name.contains("toast")||name.contains("general")||name.contains("speak")||name.contains("answer")||name.contains("richtext")||parent.equals("answer")||parent.equals("result")||parent.equals("extra_data")||parent.equals("extraData")||math){
   String text=scalar(o,"text","markdown_text","markdownText","text_with_tag","textWithTag");
   if(!text.equals(question))accept(text,70,"NestedText");
  }
  for(String k:new String[]{"payload","data","param","params","result","answer","instructions","instruction","extra_data","extraData","card","cardData","card_data","calculator","calculation","template","body","content","response","display"}){
   if(!o.has(k))continue;
   Object v=o.opt(k);
   if(k.equals("payload")&&v instanceof JSONObject&&name.matches(".*(toast|general|speak|answer|richtext).*")){
    String t=scalar((JSONObject)v,"text","markdown_text","markdownText","text_with_tag");
    if(!t.equals(scalar((JSONObject)v,"query")))accept(t,72,"Instruction");
   }
   walk(v,math||k.startsWith("calc"),depth+1,k);
  }
 }
}
