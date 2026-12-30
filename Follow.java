package tr.findik;
import android.accessibilityservice.*;
import android.content.Intent;
import android.os.Build;
import android.graphics.Rect;
import android.view.*;
import android.view.accessibility.*;

public final class Follow extends AccessibilityService {
 static Follow live;
 static void trace(String s){
  if(android.util.Log.isLoggable("PetTest",android.util.Log.VERBOSE))android.util.Log.v("PetTest",s);
 }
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
  // Event content and text are never used.
  if(session!=null && e.getEventType()!=AccessibilityEvent.TYPE_TOUCH_INTERACTION_START){
   trace("Interaction cancelled by UI event");
   session.cancelTarget();
  }
 }
 public void onInterrupt(){if(session!=null)session.cancelTarget();}
 private static final class Session implements TouchInteractionController.Callback {
  private final Follow service;
  private TouchInteractionController controller;
  private final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
  // Inspect only screen geometry and available actions. No text or view IDs.
  boolean blankAt(int x,int y){
   try{
    AccessibilityNodeInfo root=service.getRootInActiveWindow(0);
    if(root==null){trace("No active window");return false;}
    Rect area=new Rect();root.getBoundsInScreen(area);
    if(!area.contains(x,y)){trace("Outside active window");return false;}
    return !control(root,x,y,0,new int[]{120});
   }catch(RuntimeException unavailable){trace("Window unavailable");return false;}
  }
  boolean control(AccessibilityNodeInfo node,int x,int y,int depth,int[] budget){
   if(depth>18||--budget[0]<0)return true;
   Rect bounds=new Rect();node.getBoundsInScreen(bounds);
   if(!bounds.contains(x,y))return false;
   boolean container=node.getChildCount()>0 && bounds.width()>=service.getResources().getDisplayMetrics().widthPixels*.90f
     && bounds.height()>=service.getResources().getDisplayMetrics().heightPixels*.75f;
   if(!container&&(node.isClickable()||node.isLongClickable()||node.isEditable()
      ||node.isCheckable()||node.isContextClickable())){trace("Control detected");return true;}
   for(int i=0;i<node.getChildCount();i++){
    AccessibilityNodeInfo child=node.getChild(i,0);
    if(child!=null&&control(child,x,y,depth+1,budget))return true;
   }
   return false;
  }
  float x,y;
  boolean pending;
  final Runnable dispatch=()->{
   Pet pet=Pet.live;
   if(pending&&pet!=null&&pet.readyToFollow()&&blankAt((int)x,(int)y)){
    trace("Blank area accepted");pet.walkTo(x,y);
   }
   cancelTarget();
  };
  void cancelTarget(){
   timer.removeCallbacks(dispatch);pending=false;x=y=0;
  }
  Session(Follow s){service=s;}
  void start(){
   controller=service.getTouchInteractionController(Display.DEFAULT_DISPLAY);

   AccessibilityServiceInfo info=service.getServiceInfo();
   info.flags|=AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE|AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
   service.setServiceInfo(info);
   controller.registerCallback(null,this);
  }
  void close(){
   cancelTarget();
   try{
    AccessibilityServiceInfo info=service.getServiceInfo();
    if(info!=null){
     info.flags&=~(AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE|AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS);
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
    float sx=event.getRawX(),sy=event.getRawY();
    trace("Gesture delegated");
    x=sx;y=sy;pending=true;
    timer.postDelayed(dispatch,550);
   }
  }
 }
}
