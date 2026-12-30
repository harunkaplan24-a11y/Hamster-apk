package tr.findik;
import android.accessibilityservice.*;
import android.content.Intent;
import android.os.Build;
import android.view.*;
import android.view.accessibility.*;

public final class Follow extends AccessibilityService {
 static Follow live;
 private Session session;
 protected void onServiceConnected(){
  live=this;
  sync();
 }
 static void sync(){
  if(Build.VERSION.SDK_INT<33||live==null)return;
  Pet pet=Pet.live;
  boolean needed=pet!=null&&pet.readyToFollow();
  if(needed && live.session==null){
   if(live.getSystemService(AccessibilityManager.class).isTouchExplorationEnabled())return;
   live.session=new Session(live);
   try{live.session.start();}catch(RuntimeException e){live.stopFollowing();}
  }else if(!needed)live.stopFollowing();
 }
 void stopFollowing(){
  Session s=session;session=null;
  if(s!=null)s.close();
 }
 public boolean onUnbind(Intent i){live=null;stopFollowing();return super.onUnbind(i);}
 public void onDestroy(){live=null;stopFollowing();super.onDestroy();}
 public void onAccessibilityEvent(AccessibilityEvent e){
  // Only use the event type. Never read the source, package or text.
  if(session!=null && e.getEventType()!=AccessibilityEvent.TYPE_TOUCH_INTERACTION_START)session.cancelTarget();
 }
 public void onInterrupt(){if(session!=null)session.cancelTarget();}
 private static final class Session implements TouchInteractionController.Callback {
  private final Follow service;
  private TouchInteractionController controller;
  private final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
  float x,y;
  boolean pending;
  final Runnable dispatch=()->{
   Pet pet=Pet.live;
   if(pending&&pet!=null&&pet.readyToFollow())pet.walkTo(x,y);
   cancelTarget();
  };
  void cancelTarget(){
   timer.removeCallbacks(dispatch);pending=false;x=y=0;
  }
  Session(Follow s){service=s;}
  void start(){
   controller=service.getTouchInteractionController(Display.DEFAULT_DISPLAY);

   AccessibilityServiceInfo info=service.getServiceInfo();
   info.flags|=AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE;
   service.setServiceInfo(info);
   controller.registerCallback(null,this);
  }
  void close(){
   cancelTarget();
   try{
    AccessibilityServiceInfo info=service.getServiceInfo();
    if(info!=null){
     info.flags&=~AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE;
     service.setServiceInfo(info);
    }
   }catch(RuntimeException ignored){}
   try{if(controller!=null)controller.unregisterCallback(this);}catch(RuntimeException ignored){}
  }
  public void onStateChanged(int state){
   if(state==TouchInteractionController.STATE_CLEAR&&pending){
    timer.removeCallbacks(dispatch);
    timer.postDelayed(dispatch,275);
   }
  }
  public void onMotionEvent(MotionEvent event){
   if(event.getActionMasked()!=MotionEvent.ACTION_DOWN||service.session!=this)return;
   try{controller.requestDelegating();}catch(RuntimeException e){service.stopFollowing();return;}
   cancelTarget();
   Pet pet=Pet.live;
   if(pet!=null&&pet.readyToFollow()){
    x=event.getRawX();y=event.getRawY();pending=true;
    timer.postDelayed(dispatch,550);
   }
  }
 }
}
