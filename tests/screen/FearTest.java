package tr.probe;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.lang.reflect.*;

/** Tests the actual overlay service, peek menu and draggable food without a five-minute delay. */
public class FearTest extends Instrumentation {
 Object pet,trust;Class<?> cls;
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 @Override public void onStart(){
  Bundle result=new Bundle();
  try{
   getTargetContext().getSharedPreferences("pet",0).edit().remove("scareHideUntil").remove("scareWary").remove("sulk").remove("fullUntil").remove("sick").remove("portions").commit();
   Activity a=startActivitySync(new Intent().setClassName("tr.findik","tr.findik.Main").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   runOnMainSync(()->{
    Button start=find(a.getWindow().getDecorView(),"Başlat");if(start==null)throw new IllegalStateException("Start missing");
    start.performClick();
   });
   cls=getTargetContext().getClassLoader().loadClass("tr.findik.Pet");
   for(int i=0;i<50;i++){pet=field(cls,"live").get(null);if(pet!=null&&get(pet,"buddy")!=null)break;SystemClock.sleep(100);}
   if(pet==null)throw new AssertionError("Pet service not started");
   trust=get(pet,"trust");
   View buddy=(View)get(pet,"buddy");
   for(int n=0;n<3;n++){
    tap(buddy);SystemClock.sleep(85);tap(buddy);SystemClock.sleep(220);
   }
   long until=(Long)get(trust,"hideUntil");
   if(until-System.currentTimeMillis()<295000||until-System.currentTimeMillis()>303000)throw new AssertionError("Five minute hiding not started: "+until);
   SystemClock.sleep(2300);
   // A normal phone touch cannot wake a scared pet.
   runOnMainSync(()->invoke(pet,"walkTo",new Class<?>[]{float.class,float.class},360f,640f));
   if((Long)get(trust,"hideUntil")!=until)throw new AssertionError("Touch revealed scared pet");
   // Advance the peek schedule without altering the five-minute hiding deadline.
   runOnMainSync(()->set(trust,"nextPeek",System.currentTimeMillis()-1));
   waitFor(()->Boolean.TRUE.equals(get(pet,"peekWindow")),5,"peek");
   View peek=(View)get(pet,"buddy");
   down(peek,18,20);SystemClock.sleep(700);up(peek,18,20);
   waitFor(()->get(pet,"sheet")!=null,4,"peek menu");
   runOnMainSync(()->{
    Button food=find((View)get(pet,"list"),"Yem ver");
    if(food==null)throw new IllegalStateException("Yem ver missing");food.performClick();
   });
   waitFor(()->get(pet,"lure")!=null,4,"seed");
   long before=(Long)get(pet,"fed");
   View bait=(View)get(pet,"lure");
   down(bait,28,28);motion(bait,MotionEvent.ACTION_MOVE,68,48);up(bait,68,48);
   waitFor(()->get(pet,"lure")==null&&(Long)get(pet,"fed")>before,12,"seed eaten");
   if(!Boolean.TRUE.equals(get(trust,"wary")))throw new AssertionError("Pet should still be wary until stroked");
   down(buddy,22,25);motion(buddy,MotionEvent.ACTION_MOVE,54,48);up(buddy,54,48);
   waitFor(()->!Boolean.TRUE.equals(get(trust,"wary")),2,"calmed by petting");
   result.putString("stream","\nFEAR_SMOKE_OK: three double taps, hide, peek menu, drag food, stroke to calm\n");
   finish(Activity.RESULT_OK,result);
  }catch(Throwable t){result.putString("stream","\nFEAR_SMOKE_FAILED "+android.util.Log.getStackTraceString(t));finish(Activity.RESULT_CANCELED,result);}
 }
 static Field field(Class<?> c,String name){try{Field f=c.getDeclaredField(name);f.setAccessible(true);return f;}catch(Exception e){throw new RuntimeException(e);}}
 static Object get(Object o,String name){try{return field(o.getClass(),name).get(o);}catch(Exception e){throw new RuntimeException(e);}}
 static void set(Object o,String name,Object value){try{field(o.getClass(),name).set(o,value);}catch(Exception e){throw new RuntimeException(e);}}
 static void invoke(Object o,String name,Class<?>[] types,Object... args){try{Method m=o.getClass().getDeclaredMethod(name,types);m.setAccessible(true);m.invoke(o,args);}catch(Exception e){throw new RuntimeException(e);}}
 Button find(View v,String text){
  if(v instanceof Button&&((Button)v).getText().toString().contains(text))return(Button)v;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){Button b=find(g.getChildAt(i),text);if(b!=null)return b;}}return null;
 }
 long downTime;
 void down(View v,float x,float y){downTime=SystemClock.uptimeMillis();motion(v,MotionEvent.ACTION_DOWN,x,y);}
 void up(View v,float x,float y){motion(v,MotionEvent.ACTION_UP,x,y);}
 void tap(View v){down(v,20,32);up(v,20,32);}
 void motion(View v,int action,float x,float y){
  long time=SystemClock.uptimeMillis();runOnMainSync(()->{MotionEvent e=MotionEvent.obtain(downTime,time,action,x,y,0);try{v.dispatchTouchEvent(e);}finally{e.recycle();}});
 }
 interface Condition{boolean yes();}
 void waitFor(Condition c,int sec,String what)throws Exception{
  for(int i=0;i<sec*10;i++){final boolean[] ok={false};runOnMainSync(()->ok[0]=c.yes());if(ok[0])return;SystemClock.sleep(100);}
  throw new AssertionError("Timeout: "+what);
 }
}
