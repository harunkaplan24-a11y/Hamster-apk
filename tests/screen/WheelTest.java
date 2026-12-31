package tr.probe;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.lang.reflect.*;

public class WheelTest extends Instrumentation {
 Object pet;
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 @Override public void onStart(){
  Bundle result=new Bundle();
  try{
   getTargetContext().getSharedPreferences("pet",0).edit().putLong("fed",System.currentTimeMillis()).remove("scareHideUntil").remove("scareWary").remove("sulk").remove("fullUntil").remove("sick").commit();
   Activity a=startActivitySync(new Intent().setClassName("tr.findik","tr.findik.Main").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   runOnMainSync(()->{Button start=find(a.getWindow().getDecorView(),"Başlat");if(start==null)throw new IllegalStateException("Start missing");start.performClick();});
   Class<?> cls=getTargetContext().getClassLoader().loadClass("tr.findik.Pet");
   for(int i=0;i<50;i++){pet=field(cls,"live").get(null);if(pet!=null&&get(pet,"buddy")!=null)break;SystemClock.sleep(100);}
   if(pet==null)throw new AssertionError("Pet service not started");
   // Simulate the elapsed walking time instead of waiting several minutes.
   runOnMainSync(()->set(pet,"roamMillis",get(pet,"nextExerciseAfter")));
   waitFor(()->get(pet,"wheel")!=null,5,"automatic wheel");
   WindowManager.LayoutParams wp=(WindowManager.LayoutParams)get(pet,"wheelPos");
   if((wp.flags&WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)==0||wp.alpha>=.8f||wp.x<=0||wp.y>150)throw new AssertionError("Wheel must be top-right and touch-through");
   runOnMainSync(()->set(pet,"wheelApproachDuration",1L));
   waitFor(()->(Long)get(pet,"wheelRunUntil")>System.currentTimeMillis(),5,"running");
   View buddy=(View)get(pet,"buddy");
   if(buddy.getVisibility()==View.VISIBLE)throw new AssertionError("Duplicate hamster while in wheel");
   runOnMainSync(()->invoke(pet,"walkTo",new Class<?>[]{float.class,float.class},(float)wp.x,(float)wp.y));
   if((Long)get(pet,"dizzyUntil")!=0)throw new AssertionError("Wheel touch made pet dizzy");
   runOnMainSync(()->set(pet,"wheelRunUntil",System.currentTimeMillis()-1));
   waitFor(()->get(pet,"wheel")==null&&(Long)get(pet,"pantUntil")>System.currentTimeMillis(),4,"wheel vanished and panting");
   if(buddy.getVisibility()!=View.VISIBLE)throw new AssertionError("Pet did not reappear");
   runOnMainSync(()->set(pet,"pantUntil",System.currentTimeMillis()-1));
   waitFor(()->(Long)get(pet,"pantUntil")==0,4,"pant recovery");
   // Ten whole rotations in a single stroke, starting inside the existing pet window.
   // The first nine rotations cannot trigger dizziness.
   runOnMainSync(()->{
    int[] origin=new int[2];buddy.getLocationOnScreen(origin);
    float cx=origin[0]+buddy.getWidth()*.5f,cy=origin[1]+buddy.getHeight()*.60f,r=buddy.getWidth()*.37f;
    long start=SystemClock.uptimeMillis();
    send(buddy,MotionEvent.ACTION_DOWN,start,cx+r,cy,origin);
    for(int k=1;k<=10*32;k++){
     double rad=k*Math.PI*2/32;
     send(buddy,MotionEvent.ACTION_MOVE,start,cx+r*(float)Math.cos(rad),cy+r*(float)Math.sin(rad),origin);
     if(k<=9*32&&(Long)get(pet,"dizzyUntil")>0)throw new AssertionError("Dizzy before ten turns");
    }
    send(buddy,MotionEvent.ACTION_UP,start,cx+r,cy,origin);
   });
   waitFor(()->(Long)get(pet,"dizzyUntil")>System.currentTimeMillis(),3,"ten turns trigger dizziness");
   result.putString("stream","\nWHEEL_SMOKE_OK: passive top-right wheel, running, disappears, panting, ten-turn gesture\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable t){result.putString("stream","\nWHEEL_SMOKE_FAILED "+android.util.Log.getStackTraceString(t));finish(Activity.RESULT_CANCELED,result);}
 }
 static void send(View view,int a,long start,float rawX,float rawY,int[] origin){
  MotionEvent e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),a,rawX,rawY,0);e.offsetLocation(-origin[0],-origin[1]);
  try{view.dispatchTouchEvent(e);}finally{e.recycle();}
 }
 static Field field(Class<?> c,String name){try{Field f=c.getDeclaredField(name);f.setAccessible(true);return f;}catch(Exception e){throw new RuntimeException(e);}}
 static Object get(Object o,String name){try{return field(o.getClass(),name).get(o);}catch(Exception e){throw new RuntimeException(e);}}
 static void set(Object o,String name,Object value){try{field(o.getClass(),name).set(o,value);}catch(Exception e){throw new RuntimeException(e);}}
 static void invoke(Object o,String name,Class<?>[] types,Object... args){try{Method m=o.getClass().getDeclaredMethod(name,types);m.setAccessible(true);m.invoke(o,args);}catch(Exception e){throw new RuntimeException(e);}}
 Button find(View v,String text){
  if(v instanceof Button&&((Button)v).getText().toString().contains(text))return(Button)v;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){Button b=find(g.getChildAt(i),text);if(b!=null)return b;}}return null;
 }
 interface Condition{boolean yes();}
 void waitFor(Condition c,int sec,String what)throws Exception{
  for(int i=0;i<sec*10;i++){final boolean[] ok={false};runOnMainSync(()->ok[0]=c.yes());if(ok[0])return;SystemClock.sleep(100);}
  throw new AssertionError("Timeout: "+what);
 }
}
