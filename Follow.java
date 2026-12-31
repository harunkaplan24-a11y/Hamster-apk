package tr.findik;
import android.accessibilityservice.*;
import android.content.Intent;
import android.os.Build;

import android.view.*;
import android.graphics.Rect;
import android.graphics.Region;
import android.view.accessibility.*;

public final class Follow extends AccessibilityService {
 static Follow live;
 static int keyboardTop=Integer.MAX_VALUE;
 void keyboard(){
  Rect area=new Rect();
  try{for(AccessibilityWindowInfo win:getWindows()){if(win.getType()==AccessibilityWindowInfo.TYPE_INPUT_METHOD){win.getBoundsInScreen(area);break;}}}catch(RuntimeException ignored){}
  keyboardTop=area.isEmpty()?Integer.MAX_VALUE:area.top;
  if(Build.VERSION.SDK_INT>=30){try{setTouchExplorationPassthroughRegion(Display.DEFAULT_DISPLAY,new Region(area));setGestureDetectionPassthroughRegion(Display.DEFAULT_DISPLAY,new Region(area));}catch(RuntimeException ignored){}}
  Pet p=Pet.live;if(p!=null&&p.pos!=null&&!p.leaving&&p.pos.y>p.maxY())p.move(p.pos.x,p.maxY());
 }
 static boolean active(){return live!=null&&live.session!=null;}
 private Session session;
 protected void onServiceConnected(){
  live=this;
  sync();
 }
 static void sync(){
  if(Build.VERSION.SDK_INT<33||live==null)return;
  live.keyboard();
  Pet pet=Pet.live;
  boolean needed=pet!=null&&pet.readyToFollow()&&keyboardTop==Integer.MAX_VALUE;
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
 public void onAccessibilityEvent(AccessibilityEvent e){sync();}
 public void onInterrupt(){}
 private static final class Session implements TouchInteractionController.Callback {
  private final Follow service;
  private TouchInteractionController controller;
  Session(Follow s){service=s;}
  void start(){
   controller=service.getTouchInteractionController(Display.DEFAULT_DISPLAY);

   AccessibilityServiceInfo info=service.getServiceInfo();
   info.flags|=AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE|AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
   service.setServiceInfo(info);
   controller.registerCallback(null,this);
  }
  void close(){
   try{
    AccessibilityServiceInfo info=service.getServiceInfo();
    if(info!=null){
     info.flags&=~(AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE);
     service.setServiceInfo(info);
    }
   }catch(RuntimeException ignored){}
   try{if(controller!=null)controller.unregisterCallback(this);}catch(RuntimeException ignored){}
  }
  public void onStateChanged(int state){}
  public void onMotionEvent(MotionEvent event){
   if(event.getActionMasked()!=MotionEvent.ACTION_DOWN||service.session!=this)return;
   float x=event.getRawX(),y=event.getRawY();
   // Delegate before moving the overlay. Do not intercept or replay the tap.
   try{controller.requestDelegating();}catch(RuntimeException e){service.stopFollowing();return;}
   Pet pet=Pet.live;
   if(pet!=null&&pet.readyToFollow()&&y<keyboardTop)pet.walkTo(x,y);
  }
 }
}
