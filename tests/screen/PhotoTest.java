package tr.probe;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
public class PhotoTest extends Instrumentation {
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 @Override public void onStart(){
  Bundle result=new Bundle();
  try{
   int before=count();
   getTargetContext().getSharedPreferences("pet",0).edit().putInt("fur",4).putInt("headStyle",4).putInt("bodyStyle",2).putInt("faceStyle",1).commit();
   Activity activity=startActivitySync(new Intent().setClassName("tr.findik","tr.findik.Photo").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   ready(activity,"Fotoğraf çek · 3 sn",20);
   click(activity,"Poz: Gülümse");
   click(activity,"Fotoğraf çek · 3 sn");
   waitCount(before+1);
   ready(activity,"Fotoğraf çek · 3 sn",20);
   click(activity,"Ön kamera ↻");
   ready(activity,"Arka kamera ↻",20);
   ready(activity,"Fotoğraf çek · 3 sn",20);
   click(activity,"Fotoğraf çek · 3 sn");
   waitCount(before+2);
   runOnMainSync(activity::finish);
   result.putString("stream","\nPHOTO_SMOKE_OK: front and rear camera images saved\n");
   finish(Activity.RESULT_OK,result);
  }catch(Throwable t){result.putString("stream","\nPHOTO_SMOKE_FAILED "+android.util.Log.getStackTraceString(t));finish(Activity.RESULT_CANCELED,result);}
 }
 private int count(){
  int n=0;
  try(Cursor c=getTargetContext().getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,new String[]{"_id"},MediaStore.Images.Media.RELATIVE_PATH+"=? AND "+MediaStore.Images.Media.IS_PENDING+"=0",new String[]{"Pictures/Findik/"},null)){
   if(c!=null)n=c.getCount();
  }return n;
 }
 private void waitCount(int expected)throws Exception{
  for(int i=0;i<45;i++){if(count()>=expected)return;SystemClock.sleep(1000);}
  throw new Exception("Expected "+expected+" saved photos, got "+count());
 }
 private Button find(View v,String name){
  if(v instanceof Button&&name.equals(((Button)v).getText().toString()))return (Button)v;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){Button b=find(g.getChildAt(i),name);if(b!=null)return b;}}
  return null;
 }
 private void ready(Activity a,String text,int time)throws Exception{
  for(int i=0;i<time*4;i++){
   final boolean[] found={false};runOnMainSync(()->{Button b=find(a.getWindow().getDecorView(),text);found[0]=b!=null&&b.isEnabled();});
   if(found[0])return;SystemClock.sleep(250);
  }throw new Exception("Not ready: "+text);
 }
 private void click(Activity a,String text)throws Exception{
  ready(a,text,5);runOnMainSync(()->find(a.getWindow().getDecorView(),text).performClick());
 }
}
