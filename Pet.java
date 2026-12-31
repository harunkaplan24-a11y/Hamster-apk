package tr.findik;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.speech.tts.TextToSpeech;
import android.media.*;
import android.provider.Settings;
import java.util.*;
import static android.view.WindowManager.LayoutParams.*;

public class Pet extends Service {
 Handler h=new Handler(Looper.getMainLooper());
 WindowManager wm;
 WindowManager.LayoutParams pos;
 Buddy buddy;
 ScrollView sheet;
 LinearLayout list;
 SharedPreferences data;
 TextToSpeech voice;
 ToneGenerator tone;
 boolean speak,dirty,leaving;
 String hat;int food;
 long fed,sulk,alert,happy,knock,eat,exit;
 int origin,round;
 float scale;
 int dp(int n){return Math.round(scale*n);}
 int w(){return getResources().getDisplayMetrics().widthPixels;}
 int height(){return getResources().getDisplayMetrics().heightPixels;}
 long now(){return System.currentTimeMillis();}
 static Pet live;
 static final long HOUR=3600000L,DAY=24*HOUR;
 long born,sick,mealWindow,fullUntil,replyUntil;
 int portions,weight;
 boolean inGame;
 final Rules.Trust trust=new Rules.Trust();
 boolean peekWindow, shelterRight;
 int shelterY,fleeX,fleeY;
 long fleeBegan;
 Lure lure;
 WindowManager.LayoutParams lurePos;
 boolean lureDragging,lureReleased,lureMoved;
 float lureDownX,lureDownY;
 int lureStartX,lureStartY;
 long lureTouched,lureStep;
 int cry,cryStream,pant,pantStream;
 final Rules.CircleGesture circle=new Rules.CircleGesture();
 long dizzyUntil,pantUntil,roamMillis,lastRoamClock,nextExerciseAfter=Rules.FIRST_EXERCISE;
 Wheel wheel;
 WindowManager.LayoutParams wheelPos;
 long wheelApproachAt,wheelApproachDuration,wheelRunAt,wheelRunUntil;
 int approachX,approachY,wheelTargetX,wheelTargetY;


 float size;
 int age(){return (int)Math.max(0,(now()-born)/DAY);}
 float growth(){return .71f+Math.min(16,age()/7)*.02f;}
 boolean hungry(){return Rules.hungry(now(),fed,fullUntil);}
 void fullReply(){
  hide();pauseWalk();replyUntil=now()+2600;
  wakeTick();
 }
 void feed(int choice){
  long t=now();
  if(Rules.isFull(t,fullUntil)){fullReply();return;}
  if(t<eat)return;
  if(t-mealWindow>=HOUR){mealWindow=t;portions=0;}
  if(portions>=3){
    sick=t+Rules.RECOVERY;fullUntil=Rules.fullUntil(t);portions=0;mealWindow=t;
    happy=eat=0;
    data.edit().putLong("sick",sick).putLong("fullUntil",fullUntil).putLong("window",mealWindow).putInt("portions",0).apply();
   hide();wakeTick();return;
  }
  food=choice;fed=t;eat=fed+3100;happy=trust.wary?0:eat+3000;knock=0;alert=0;portions++;
  SharedPreferences.Editor e=data.edit().putLong("fed",fed).putLong("alert",0)
   .putLong("window",mealWindow).putInt("portions",portions);
  if(age()>data.getInt("gainDay",0)){
   weight=Math.min(125,weight+1);
   e.putInt("weight",weight).putInt("gainDay",age());
  }
  e.apply();hide();
  chewStream=sounds.play(nibble,.68f,.68f,1,0,1f);wakeTick();
 }
 void open(int mode){
  hide();
  startActivity(new Intent(this,Play.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("mode",mode));
 }
 void photo(){
  hide();
  startActivity(new Intent(this,Photo.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP));
 }
 void game(boolean active){
  if(!active&&!leaving)notifyPet();
  if(active){removeWheel(true);clearExerciseEffects();removeLure();stopCry();finishChewing();h.removeCallbacks(stepAside);}
  reveal();inGame=active;Follow.sync();pauseWalk();buddy.down=false;
  buddy.setVisibility(active?View.GONE:trust.hidden(now())&&!peekWindow?View.INVISIBLE:View.VISIBLE);
  dirty=data.getBoolean("dirty",false);
  if(active){knock=0;if(voice!=null)voice.stop();}
 }

 public IBinder onBind(Intent i){return null;}
 SoundPool sounds;
 int giggle,squeak,nibble,chewStream;
 void finishChewing(){
  if(chewStream!=0)sounds.stop(chewStream);
  chewStream=0;eat=0;
 }
 long lastGiggle;
 void petting(){
  if(trust.sheltering(now())||now()<dizzyUntil)return;
  if(now()<pantUntil)clearExerciseEffects();
  if(trust.wary||trust.strikes>0){trust.calm();saveTrust();stopCry();}
  fear=0;happy=Math.max(now()+1700,eat+1600);knock=0;
  if(now()-lastGiggle>1900&&now()>=sick&&now()>=eat){
   sounds.play(giggle,.46f,.46f,1,0,1.53f+(float)Math.random()*.08f);lastGiggle=now();
  }
 }
 String name(){return data.getString("name","Fındık");}
 String followStatus;
 String statusLine(){
  if(Build.VERSION.SDK_INT<33)return "Takip için Android 13 veya üzeri gerekir.";
  if(Follow.live==null)return "Takip kapalı • Erişilebilirlik → Fındık Takip";
  if(Follow.active())return "Takip açık • Menü için basılı tut.";
  return "Takip beklemede • Menü için basılı tut.";
 }
 void notifyPet(){
  followStatus=statusLine();
  PendingIntent close=PendingIntent.getService(this,0,new Intent(this,Pet.class).setAction("quit"),PendingIntent.FLAG_IMMUTABLE);
  startForeground(7,new Notification.Builder(this,"pet").setSmallIcon(getApplicationInfo().icon)
    .setContentTitle(name()+" yanında").setContentText(followStatus)
    .setOnlyAlertOnce(true).setOngoing(true).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Çıkış yap",close).build());
 }
 public void onCreate(){
  super.onCreate();
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("pet","Fındık",NotificationManager.IMPORTANCE_LOW));
  data=getSharedPreferences("pet",0);notifyPet();
  sounds=new SoundPool.Builder().setMaxStreams(1).build();
  nibble=sounds.load(this,getResources().getIdentifier("nibble","raw",getPackageName()),1);
  squeak=sounds.load(this,getResources().getIdentifier("scare","raw",getPackageName()),1);
  giggle=sounds.load(this,getResources().getIdentifier("giggle","raw",getPackageName()),1);
  cry=sounds.load(this,getResources().getIdentifier("cry","raw",getPackageName()),1);
  pant=sounds.load(this,getResources().getIdentifier("pant","raw",getPackageName()),1);
  wm=getSystemService(WindowManager.class);
  scale=getResources().getDisplayMetrics().density;
  data=getSharedPreferences("pet",0);
  born=data.getLong("born",now());size=growth();
  data.edit().putLong("born",born).apply();
  fullUntil=data.getLong("fullUntil",0);
  sick=Math.min(now()+Rules.RECOVERY,data.getLong("sick",0));weight=data.getInt("weight",35);
  alert=data.getLong("alert",0);portions=data.getInt("portions",0);
  mealWindow=data.getLong("window",0);
  fed=data.getLong("fed",now());data.edit().putLong("fed",fed).apply();
  trust.restore(now(),data.getLong("scareHideUntil",0),data.getBoolean("scareWary",false));
  shelterRight=data.getBoolean("shelterRight",false);shelterY=data.getInt("shelterY",dp(120));
  sulk=data.getLong("sulk",0);dirty=data.getBoolean("dirty",false);hat=data.getString("hat","");
  voice=new TextToSpeech(this,status->h.post(()->{
    if(status==0 && voice!=null){
     speak=voice.setLanguage(new Locale("tr","TR"))>=0;
     voice.setPitch(1.48f);voice.setSpeechRate(.94f);
    }
  }));
  try{tone=new ToneGenerator(AudioManager.STREAM_MUSIC,60);}catch(RuntimeException ignored){}
 }
 public int onStartCommand(Intent i,int flags,int id){
  if(i!=null && "quit".equals(i.getAction())){leave();return START_NOT_STICKY;}
  if(!Settings.canDrawOverlays(this)){stopSelf();return START_NOT_STICKY;}
  if(buddy==null){
   live=this;buddy=new Buddy();
   pos=new WindowManager.LayoutParams(Math.round(dp(124)*size),Math.round(dp(152)*size),TYPE_APPLICATION_OVERLAY,FLAG_NOT_FOCUSABLE|FLAG_NOT_TOUCH_MODAL|FLAG_LAYOUT_NO_LIMITS,PixelFormat.TRANSLUCENT);
   pos.gravity=Gravity.TOP|Gravity.LEFT;pos.x=w()-pos.width;pos.y=height()-pos.height-dp(100);
   try{wm.addView(buddy,pos);}catch(RuntimeException ex){stopSelf();return START_NOT_STICKY;}
   if(trust.hidden(now())){setPeekWindow(false);move(shelterRight?w()-pos.width:0,shelterY);buddy.setVisibility(View.INVISIBLE);}
   h.postDelayed(tick,200);
  }else if(!leaving && now()>=sulk)menu();
  return START_STICKY;
 }
 int maxY(){return Math.max(dp(24),Math.min(height()-dp(38),Follow.keyboardTop)-pos.height);}
 void move(int x,int y){
  pos.x=Math.max(0,Math.min(w()-pos.width,x));
  pos.y=leaving?y:Math.max(dp(24),Math.min(maxY(),y));
  if(buddy.isAttachedToWindow())wm.updateViewLayout(buddy,pos);
 }
 public void onConfigurationChanged(android.content.res.Configuration c){
  super.onConfigurationChanged(c);
  if(buddy!=null){removeWheel(true);clearExerciseEffects();hide();removeLure();pauseWalk();move(pos.x,pos.y);if(peekWindow)placePeek();}
 }
 void leave(){
  if(buddy==null){stopSelf();return;}
  if(leaving)return;
  removeWheel(true);clearExerciseEffects();reveal();removeLure();stopCry();hide();setPeekWindow(false);buddy.setVisibility(View.VISIBLE);finishChewing();pauseWalk();leaving=true;Follow.sync();origin=pos.y;exit=now();
  if(voice!=null)voice.stop();
  wakeTick();
 }
 boolean following, sicknessMenu;
 long nextSync;
 boolean readyToFollow(){
  return buddy!=null&&buddy.isAttachedToWindow()&&!leaving&&!inGame&&!trust.sheltering(now())&&!peekWindow&&lure==null
    &&getSystemService(PowerManager.class).isInteractive()&&!getSystemService(KeyguardManager.class).isKeyguardLocked();
 }
 void walkTo(float screenX,float screenY){
  if(trust.sheltering(now())||peekWindow||lure!=null||wheel!=null||now()<dizzyUntil||now()<pantUntil)return;
  boolean wasHidden=hiding;reveal();
  if(sheet!=null||buddy.down||now()<sulk)return;
  int[] origin=new int[2];buddy.getLocationOnScreen(origin);
  float x=screenX-origin[0],y=screenY-origin[1];
  if(!wasHidden&&x>=0&&x<pos.width&&y>=0&&y<pos.height)return;
  targetX=pos.x+Math.round(x-pos.width*.5f);
  targetY=pos.y+Math.round(y-pos.height*.6f);
  h.removeCallbacks(stepAside);finishChewing();
  walking=false;following=true;happy=fear=0;wakeTick();
 }
 long fear,lastTap;
 int targetX,targetY;
 Runnable stepAside=()->{
  if(leaving||inGame||sheet!=null||buddy==null||buddy.down||trust.sheltering(now())||lure!=null||wheel!=null||now()<dizzyUntil||now()<pantUntil)return;
  finishChewing();
  targetX=pos.x+pos.width/2<w()/2?w()-pos.width:0;
  targetY=pos.y;
  walking=false;following=true;happy=knock=fear=0;
  wakeTick();
 };
 void scare(){
  if(trust.sheltering(now())||lure!=null||leaving)return;
  removeWheel(true);clearExerciseEffects();finishChewing();h.removeCallbacks(stepAside);hide();reveal();
  long t=now();happy=knock=0;following=false;pauseWalk();
  shelterRight=pos.x+pos.width/2>=w()/2;
  int edge=shelterRight?w()-pos.width:0;
  long rush=Math.max(850,Math.min(2000,Math.round(Math.abs(edge-pos.x)*1000f/dp(385))));
  if(trust.scare(t,rush)){
   shelterY=pos.y;fleeX=pos.x;fleeY=pos.y;fleeBegan=t;
   saveTrust();
   fear=0;stopCry();cryStream=sounds.play(cry,.72f,.72f,1,0,1.24f);
   walking=true;walkStart=SystemClock.uptimeMillis();direction=0;left=!shelterRight;
   Follow.sync();wakeTick();
  }else{
   sounds.play(squeak,.68f,.68f,1,0,1.48f);
   fear=t+2200;wakeTick();
  }
  buddy.performHapticFeedback(0);
 }
 void stopCry(){if(cryStream!=0){sounds.stop(cryStream);cryStream=0;}}
 void saveTrust(){
  data.edit().putLong("scareHideUntil",trust.hideUntil).putBoolean("scareWary",trust.wary)
   .putBoolean("shelterRight",shelterRight).putInt("shelterY",shelterY).apply();
 }
 boolean interactive(){
  return getSystemService(PowerManager.class).isInteractive()&&!getSystemService(KeyguardManager.class).isKeyguardLocked();
 }
 void placePeek(){
  pos.x=shelterRight?w()-pos.width:0;
  pos.y=Math.max(dp(24),Math.min(maxY(),shelterY));
  if(buddy.isAttachedToWindow())wm.updateViewLayout(buddy,pos);
 }
 void setPeekWindow(boolean peek){
  if(buddy==null||peekWindow==peek)return;
  peekWindow=peek;
  pos.width=Math.round(dp(peek?53:124)*size);pos.height=Math.round(dp(peek?75:152)*size);
  placePeek();buddy.setContentDescription(peek?name()+", ürkekçe bakıyor. Yem için basılı tut.":name()+", menü için basılı tut");
  buddy.invalidate();
 }
 void emerge(boolean bait){
  trust.emerge();saveTrust();setPeekWindow(false);
  buddy.setVisibility(View.VISIBLE);placePeek();happy=fear=knock=0;following=false;walking=false;pauseWalk();
  nextHide=SystemClock.uptimeMillis()+90000;
  if(!bait){
   targetX=shelterRight?Math.max(0,w()-pos.width-dp(92)):Math.min(w()-pos.width,dp(92));
   targetY=pos.y;following=true;
  }
  Follow.sync();wakeTick();
 }
 /** Returns true while the hiding animation owns the pet; ordinary follow never wakes it. */
 boolean shelterTick(long t){
  if(trust.escaping(t)){
   if(!interactive()){buddy.setVisibility(View.INVISIBLE);h.postDelayed(tick,200);return true;}
   float f=Math.max(0,Math.min(1,(t-fleeBegan)/(float)Math.max(1,trust.escapeUntil-fleeBegan)));
   if(buddy.getVisibility()!=View.VISIBLE)buddy.setVisibility(View.VISIBLE);
   walking=true;left=!shelterRight;direction=0;
   move(Rules.coordinate(fleeX,shelterRight?w()-pos.width:0,f),fleeY);
   buddy.invalidate();h.postDelayed(tick,30);return true;
  }
  if(trust.hidden(t)){
   following=walking=false;
   if(lure!=null&&t-lureTouched>45000)removeLure();
   boolean visible=interactive()&&(trust.peek(t)||sheet!=null||buddy.down||lure!=null||t<replyUntil);
   if(visible){setPeekWindow(true);if(buddy.getVisibility()!=View.VISIBLE)buddy.setVisibility(View.VISIBLE);buddy.invalidate();h.postDelayed(tick,60);}
   else{buddy.setVisibility(View.INVISIBLE);h.postDelayed(tick,230);}
   return true;
  }
  if(trust.hideUntil!=0){
   if(!interactive()){buddy.setVisibility(View.INVISIBLE);h.postDelayed(tick,230);return true;}
   if(sheet!=null||buddy.down){h.postDelayed(tick,130);return true;}
   emerge(false);return true;
  }
  return false;
 }
 void timidMenu(){
  page(name()+" korkuyor");
  row("🌻  Yem ver",this::startLure);
  if(lure!=null)row("Yemi kaldır",()->{removeLure();hide();Follow.sync();wakeTick();});
  row("Menüyü kapat",this::hide);
  row("Çıkış yap",this::leave);
 }
 void startLure(){
  if(Rules.isFull(now(),fullUntil)){fullReply();return;}
  if(now()<eat){hide();return;}
  hide();removeLure();lure=new Lure();
  lurePos=new WindowManager.LayoutParams(dp(78),dp(78),TYPE_APPLICATION_OVERLAY,FLAG_NOT_FOCUSABLE|FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
  lurePos.gravity=Gravity.TOP|Gravity.LEFT;
  lurePos.x=shelterRight?Math.max(0,w()-dp(158)):Math.min(w()-lurePos.width,dp(80));
  lurePos.y=Math.max(dp(24),Math.min(height()-lurePos.height-dp(45),shelterY+dp(12)));
  lureDragging=lureReleased=lureMoved=false;lureTouched=now();lureStep=0;
  try{wm.addView(lure,lurePos);}catch(RuntimeException ex){lure=null;lurePos=null;return;}
  Follow.sync();wakeTick();
 }
 void removeLure(){
  Lure old=lure;lure=null;lurePos=null;lureDragging=lureReleased=lureMoved=false;
  if(old!=null&&old.isAttachedToWindow())try{wm.removeView(old);}catch(RuntimeException ignored){}
 }
 void lureTick(long t){
  if(lure==null)return;
  if(t-lureTouched>45000){removeLure();pauseWalk();Follow.sync();wakeTick();return;}
  if(!lureMoved||!interactive()||sheet!=null||buddy.down){walking=false;h.postDelayed(tick,150);return;}
  // Move toward the held seed itself, not ordinary phone touches. Always approach slowly.
  int gx=Math.max(0,Math.min(w()-pos.width,lurePos.x+lurePos.width/2-pos.width/2));
  int gy=Math.max(dp(24),Math.min(maxY(),lurePos.y+lurePos.height/2-Math.round(pos.height*.6f)));
  float dx=gx-pos.x,dy=gy-pos.y;double distance=Math.hypot(dx,dy);
  long clock=SystemClock.uptimeMillis();
  long dt=lureStep==0?32:Math.max(16,Math.min(80,clock-lureStep));lureStep=clock;
  if(distance<=dp(6)){
   walking=false;
   if(lureReleased){removeLure();pauseWalk();feed(0);Follow.sync();return;}
  }else{
   if(!walking)walkStart=clock;
   walking=true;following=false;direction=Math.abs(dy)<Math.abs(dx)*.65?0:dy<0?3:1;left=dx<0;
   float step=Math.min(1,dp(67)*dt/1000f/(float)distance);
   move(pos.x+Math.round(dx*step),pos.y+Math.round(dy*step));
  }
  buddy.invalidate();h.postDelayed(tick,32);
 }
 class Lure extends View {
  Paint paint=new Paint(3);
  Lure(){super(Pet.this);setContentDescription("Çekirdek, Fındık'a vermek için sürükle");}
  protected void onDraw(Canvas c){
   c.scale(getWidth()/78f,getHeight()/78f);
   paint.setStyle(Paint.Style.FILL);paint.setColor(0x55ffffff);c.drawCircle(39,34,29,paint);
   paint.setColor(0xfffcf4dc);c.drawCircle(39,34,26,paint);
   c.save();c.rotate(28,39,34);
   Path seed=new Path();seed.moveTo(39,10);seed.cubicTo(22,21,28,44,39,55);seed.cubicTo(50,44,56,21,39,10);seed.close();
   paint.setColor(0xff3b3430);c.drawPath(seed,paint);
   paint.setColor(0xffc6b8a3);paint.setStrokeWidth(2.4f);paint.setStyle(Paint.Style.STROKE);
   Path line=new Path();line.moveTo(39,15);line.quadTo(32,31,39,50);c.drawPath(line,paint);
   line.reset();line.moveTo(42,19);line.quadTo(47,32,41,46);c.drawPath(line,paint);c.restore();
   paint.setStyle(Paint.Style.FILL);paint.setColor(0xfffdf0d4);c.drawRoundRect(4,61,74,77,7,7,paint);
   paint.setColor(0xff583f28);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(11);paint.setTypeface(Typeface.DEFAULT_BOLD);c.drawText("Yemi sürükle",39,72,paint);
  }
  public boolean onTouchEvent(MotionEvent e){
   if(lure!=this)return false;
   int action=e.getActionMasked();lureTouched=now();
   if(action==MotionEvent.ACTION_DOWN){lureDragging=true;lureReleased=false;lureDownX=e.getRawX();lureDownY=e.getRawY();lureStartX=lurePos.x;lureStartY=lurePos.y;return true;}
   if(action==MotionEvent.ACTION_MOVE&&lureDragging){
    float dx=e.getRawX()-lureDownX,dy=e.getRawY()-lureDownY;
    if(!lureMoved&&Math.hypot(dx,dy)<dp(4))return true;
    lureMoved=true;
    lurePos.x=Math.max(0,Math.min(w()-lurePos.width,lureStartX+Math.round(dx)));
    lurePos.y=Math.max(dp(24),Math.min(height()-lurePos.height-dp(38),lureStartY+Math.round(dy)));
    if(isAttachedToWindow())wm.updateViewLayout(this,lurePos);
    if(trust.sheltering(now())||peekWindow)emerge(true);
    wakeTick();return true;
   }
   if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
    lureDragging=false;lureReleased=lureMoved&&action==MotionEvent.ACTION_UP;wakeTick();return true;
   }
   return true;
  }
 }
 long hideUntil, nextHide=SystemClock.uptimeMillis()+90000;
 boolean hiding;
 void reveal(){
  if(!hiding)return;
  hiding=false;hideUntil=0;nextHide=SystemClock.uptimeMillis()+90000+(long)(Math.random()*90000);
  buddy.setVisibility(View.VISIBLE);pauseWalk();
 }
 boolean exerciseReady(long t){
  return buddy!=null&&!leaving&&!inGame&&!hiding&&!peekWindow&&!trust.wary&&!trust.sheltering(t)&&lure==null
    &&sheet==null&&!buddy.down&&interactive()&&!hungry()&&t>=Math.max(Math.max(sick,eat),
      Math.max(Math.max(knock,sulk),Math.max(Math.max(fear,happy),Math.max(pantUntil,dizzyUntil))));
 }
 void trackExercise(long t,long clock){
  long dt=lastRoamClock==0?0:Math.max(0,Math.min(250,clock-lastRoamClock));lastRoamClock=clock;
  if(wheel==null&&exerciseReady(t)&&walking&&!following)roamMillis+=dt;
 }
 void clearExerciseEffects(){
  if(pantStream!=0){sounds.stop(pantStream);pantStream=0;}
  pantUntil=dizzyUntil=0;circle.reset();
 }
 void beginDizzy(){
  if(buddy==null||!buddy.down||wheel!=null||leaving||inGame||trust.wary||trust.sheltering(now())||lure!=null||sheet!=null||now()<Math.max(Math.max(sick,eat),Math.max(sulk,pantUntil)))return;
  if(now()<dizzyUntil)return;
  removeWheel(true);h.removeCallbacks(stepAside);h.removeCallbacks(buddy.hold);
  finishChewing();following=false;walking=false;buddy.down=false;buddy.moved=true;pauseWalk();circle.reset();
  happy=fear=knock=0;dizzyUntil=now()+Rules.DIZZY_TIME;
  android.util.Log.i("FindikGesture","DIZZY_CIRCLES_OK");
  wakeTick();
 }
 void beginExercise(long t){
  if(wheel!=null||!exerciseReady(t))return;
  wheel=new Wheel();int edge=Math.min(dp(138),w()-dp(24));
  if(edge<dp(88)){wheel=null;roamMillis=0;return;}
  wheelPos=new WindowManager.LayoutParams(edge,edge,TYPE_APPLICATION_OVERLAY,FLAG_NOT_FOCUSABLE|FLAG_NOT_TOUCHABLE|FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
  wheelPos.gravity=Gravity.TOP|Gravity.LEFT;
  wheelPos.x=Math.max(0,w()-edge-dp(9));wheelPos.y=dp(32);
  // A non-touchable, partly transparent overlay stays below Android's obscuring-opacity limit.
  // Unlike the pet's own small touch surface, the wheel does not consume app touches.
  wheelPos.alpha=.76f;
  try{wm.addView(wheel,wheelPos);}catch(RuntimeException e){wheel=null;wheelPos=null;roamMillis=0;return;}
  roamMillis=0;nextExerciseAfter=Rules.REPEAT_EXERCISE;circle.reset();
  h.removeCallbacks(stepAside);finishChewing();happy=fear=knock=0;
  approachX=pos.x;approachY=pos.y;
  wheelTargetX=Math.max(0,Math.min(w()-pos.width,wheelPos.x+(edge-pos.width)/2));
  wheelTargetY=Math.max(dp(24),Math.min(maxY(),wheelPos.y+edge-pos.height+dp(12)));
  int dx=wheelTargetX-approachX,dy=wheelTargetY-approachY;
  double distance=Math.hypot(dx,dy);
  wheelApproachAt=SystemClock.uptimeMillis();
  wheelApproachDuration=Math.max(450,Math.round(distance*1000/dp(150)));
  direction=Math.abs(dy)<Math.abs(dx)*.55?0:dy<0?3:Math.abs(dx)<dy*.4?2:1;
  left=dx<0;following=false;walking=true;walkStart=wheelApproachAt;wheelRunAt=wheelRunUntil=0;
  wakeTick();
 }
 void removeWheel(boolean restore){
  Wheel old=wheel;wheel=null;wheelRunUntil=wheelRunAt=0;wheelPos=null;
  if(old!=null){
   if(old.isAttachedToWindow())try{wm.removeView(old);}catch(RuntimeException ignored){}
   following=walking=false;pauseWalk();
   if(restore&&buddy!=null&&!inGame&&!trust.hidden(now()))buddy.setVisibility(View.VISIBLE);
  }
 }
 void finishExercise(long t){
  if(wheel==null)return;
  int x=wheelTargetX,y=wheelPos.y+wheelPos.height-dp(28);
  removeWheel(true);move(x,y);pauseWalk();
  pantUntil=t+Rules.PANT_TIME;happy=knock=fear=0;
  pantStream=sounds.play(pant,.34f,.34f,1,0,1.24f);
  nextHide=SystemClock.uptimeMillis()+90000;
  wakeTick();
 }
 boolean exerciseTick(long t){
  if(wheel!=null){
   if(!interactive()||inGame||leaving||trust.sheltering(t)||sheet!=null||buddy.down||hungry()||t<sick||Follow.keyboardTop!=Integer.MAX_VALUE&&Follow.keyboardTop<wheelPos.y+wheelPos.height){
    removeWheel(true);h.postDelayed(tick,150);return true;
   }
   if(wheelRunUntil==0){
    float f=Math.min(1f,(SystemClock.uptimeMillis()-wheelApproachAt)/(float)wheelApproachDuration);
    move(Rules.coordinate(approachX,wheelTargetX,f),Rules.coordinate(approachY,wheelTargetY,f));
    buddy.invalidate();
    if(f>=1){walking=false;buddy.setVisibility(View.INVISIBLE);wheelRunAt=t;wheelRunUntil=t+Rules.WHEEL_RUN;}
   }else if(t>=wheelRunUntil){finishExercise(t);return true;}
   wheel.invalidate();h.postDelayed(tick,32);return true;
  }
  if(pantUntil!=0&&(!interactive()||t>=pantUntil)){
   if(pantStream!=0){sounds.stop(pantStream);pantStream=0;}
   pantUntil=0;pauseWalk();
  }
  if(dizzyUntil!=0&&(!interactive()||t>=dizzyUntil)){dizzyUntil=0;pauseWalk();}
  if(t<pantUntil||t<dizzyUntil){following=walking=false;buddy.invalidate();h.postDelayed(tick,40);return true;}
  return false;
 }
 /** Passive wheel, drawn with shaded frame and rotating running surface; no touch listener. */
 class Wheel extends View {
  final Paint q=new Paint(3);
  Wheel(){super(Pet.this);setContentDescription("Fındık'ın egzersiz çarkı");setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
  void fill(int color){q.setShader(null);q.setStyle(Paint.Style.FILL);q.setColor(color);}
  void ring(Canvas c,float radius,int color,float stroke){
   q.setShader(null);q.setStyle(Paint.Style.STROKE);q.setStrokeWidth(stroke);q.setColor(color);c.drawCircle(69,66,radius,q);q.setStyle(Paint.Style.FILL);
  }
  protected void onDraw(Canvas c){
   c.scale(getWidth()/138f,getHeight()/138f);long t=now();boolean running=wheelRunUntil>0;
   float spin=running?(t-wheelRunAt)*.34f%360:0;
   fill(0x44312e2a);c.drawOval(17,126,121,137,q);
   q.setShader(new LinearGradient(0,112,0,132,0xffd6ba89,0xff99764c,Shader.TileMode.CLAMP));q.setStyle(Paint.Style.FILL);
   c.drawRoundRect(17,123,121,132,4,4,q);q.setShader(null);
   fill(0xff527c79);c.drawRoundRect(25,90,35,124,4,4,q);c.drawRoundRect(103,90,113,124,4,4,q);
   // Rear rim and axle, with enough depth to look like a little physical running wheel.
   fill(0xff3f6565);c.drawCircle(72,64,59,q);
   q.setShader(new RadialGradient(57,45,76,new int[]{0xffdae9df,0xff9dbfba,0xff557d7b},null,Shader.TileMode.CLAMP));c.drawCircle(69,66,55,q);q.setShader(null);
   c.save();Path inside=new Path();inside.addCircle(69,66,51,Path.Direction.CW);c.clipPath(inside);
   c.rotate(spin,69,66);
   for(int i=0;i<16;i++){
    c.save();c.rotate(i*22.5f,69,66);
    fill(i%2==0?0x55608f8b:0x38604740);c.drawRoundRect(66,15,72,38,3,3,q);
    c.restore();
   }
   q.setStyle(Paint.Style.STROKE);q.setStrokeWidth(3);q.setColor(0x44729a93);
   for(int i=0;i<6;i++){double a=i*Math.PI/3;c.drawLine(69,66,69+(float)Math.cos(a)*49,66+(float)Math.sin(a)*49,q);}
   c.restore();fill(0xff7d9f97);c.drawCircle(69,66,8,q);fill(0xffc5d9ce);c.drawCircle(69,66,4,q);
   if(running){
    c.save();c.clipPath(inside);
    Bitmap b=Look.tint(buddy.steps,data.getInt("fur",0));int a=b.getWidth()/3,h=b.getHeight()/3;
    int frame=(int)((t-wheelRunAt)/76%4);if(frame==3)frame=1;
    float bob=(float)Math.sin((t-wheelRunAt)*.028)*.95f;
    RectF animal=new RectF(29,42+bob,112,125+bob);
    fill(0x382d3633);c.drawOval(43,111,102,121,q);
    fill(0xffffffff);c.drawBitmap(b,new Rect(frame*a,0,frame*a+a,h),animal,q);
    Look.accessories(c,animal,Look.head(data),data.getInt("faceStyle",0),data.getInt("bodyStyle",0),true,false);
    c.restore();
   }
   ring(c,55,0xff4b7776,9);ring(c,55,0xff83b1a6,5);ring(c,58,0xffd1e2d7,1.4f);
   q.setStyle(Paint.Style.STROKE);q.setStrokeCap(Paint.Cap.ROUND);q.setStrokeWidth(2.4f);
   for(int i=0;i<12;i++){float a=spin+i*30;q.setColor(i%2==0?0xffdae7d9:0xff597f78);c.drawArc(new RectF(14,11,124,121),a,10,false,q);}
   q.setStyle(Paint.Style.FILL);
  }
 }
 boolean walking,left;
 long nextWalk,walkStart,duration;
 int x0,y0,x1,y1,direction;
 void pauseWalk(){
  walking=false;nextWalk=SystemClock.uptimeMillis()+3000;
 }
 void roam(){
  long t=SystemClock.uptimeMillis();
  if(!walking){
   if(!following&&t<nextWalk)return;
   x0=pos.x;y0=pos.y;
   int maxX=Math.max(0,w()-pos.width),minY=dp(24),maxY=maxY();
   x1=following?Math.max(0,Math.min(maxX,targetX)):(int)(Math.random()*maxX);
   y1=following?Math.max(minY,Math.min(maxY,targetY)):minY+(int)(Math.random()*(maxY-minY));
   int dx=x1-x0,dy=y1-y0;
   double distance=Math.hypot(dx,dy);
   if(!following&&distance<dp(40)){nextWalk=t+50;return;}
   if(distance<1){following=false;pauseWalk();return;}
   direction=Math.abs(dy)<Math.abs(dx)*.55?0:dy<0?3:Math.abs(dx)<dy*.4?2:1;
   left=dx<0;walkStart=t;duration=Math.max(1,Math.round(distance*1000/dp(trust.wary?(following?75:48):following?215:85)));walking=true;
  }
  float f=Math.min(1f,(t-walkStart)/(float)duration);
  move(Rules.coordinate(x0,x1,f),Rules.coordinate(y0,y1,f));
  if(f>=1){following=false;pauseWalk();}
 }
 void wakeTick(){
  buddy.removeCallbacks(tick);h.removeCallbacks(tick);h.post(tick);
 }
 Runnable tick=new Runnable(){ public void run(){
  if(!Settings.canDrawOverlays(Pet.this)){stopSelf();return;}
  long t=now();long clock=SystemClock.uptimeMillis();trackExercise(t,clock);
  if(chewStream!=0&&(t>=eat||!getSystemService(PowerManager.class).isInteractive()))finishChewing();
  if(sick!=0&&t>=sick){
   sick=0;data.edit().remove("sick").apply();
   if(!leaving&&!inGame&&sheet==null)happy=t+1200;
   if(sheet!=null&&sicknessMenu)menu();
  }
  if(SystemClock.uptimeMillis()>=nextSync){nextSync=SystemClock.uptimeMillis()+1000;Follow.sync();if(!leaving&&!statusLine().equals(followStatus))notifyPet();}
  if(!leaving&&inGame){h.postDelayed(this,500);return;}
  if(!leaving&&shelterTick(t))return;
  if(!leaving&&lure!=null){lureTick(t);return;}
  if(!leaving&&exerciseTick(t))return;
  if(!leaving&&roamMillis>=nextExerciseAfter&&exerciseReady(t)){beginExercise(t);if(wheel!=null)return;}

  if(hiding){
   if(clock>=hideUntil||hungry()&&t>=alert||sheet!=null){reveal();move(Math.random()<.5?0:w()-pos.width,dp(24)+(int)(Math.random()*Math.max(1,height()-pos.height-dp(62))));}
   else {h.postDelayed(this,180);return;}
  }
  if(!leaving&&!inGame&&!trust.wary&&!following&&sheet==null&&!buddy.down&&t>=Math.max(Math.max(eat,sick),Math.max(knock,Math.max(sulk,Math.max(fear,happy))))&&clock>=nextHide&&getSystemService(PowerManager.class).isInteractive()&&!getSystemService(KeyguardManager.class).isKeyguardLocked()){
   if(pos.x>dp(8)&&pos.x<w()-pos.width-dp(8)){targetX=pos.x<w()/2?0:w()-pos.width;targetY=pos.y;walking=false;following=true;}
   else {hiding=true;hideUntil=clock+10000+(long)(Math.random()*20000);pauseWalk();buddy.setVisibility(View.INVISIBLE);h.postDelayed(this,180);return;}
  }
  if(size!=growth()){
   size=growth();pos.width=Math.round(dp(124)*size);pos.height=Math.round(dp(152)*size);move(pos.x,pos.y);
  }
  if(leaving){
   float f=(t-exit)/2400f;
   if(f>=1){stopSelf();return;}
   move(pos.x,origin-Math.round(f*(origin+pos.height+dp(60))));
  }else if(getSystemService(PowerManager.class).isInteractive() && !getSystemService(KeyguardManager.class).isKeyguardLocked() && sheet==null && !buddy.down && t>sulk && hungry() && t>=alert){
   if(!trust.wary){following=false;happy=fear=0;h.removeCallbacks(stepAside);pauseWalk();move((w()-pos.width)/2,(height()-pos.height)/2);knock=t+5000;}
   alert=t+Rules.HUNGER_INTERVAL;data.edit().putLong("alert",alert).apply();
  }
  if(!leaving){
   if(buddy.down||sheet!=null||(!following&&(t<replyUntil||t<fear||t<sulk||t<eat||Rules.resting(t,sick)||t<happy||t<knock))||
     !getSystemService(PowerManager.class).isInteractive()||getSystemService(KeyguardManager.class).isKeyguardLocked())pauseWalk();
   else roam();
  }
  buddy.invalidate();
  if((walking||leaving)&&buddy.getVisibility()==View.VISIBLE)buddy.postOnAnimation(this);
  else h.postDelayed(this,t<fear?33:t<Math.max(Math.max(happy,knock),eat)?45:180);
 }};
 public void onDestroy(){
  if(buddy!=null)buddy.removeCallbacks(tick);
  live=null;Follow.sync();h.removeCallbacksAndMessages(null);hide();removeWheel(false);clearExerciseEffects();removeLure();stopCry();
  if(buddy!=null && buddy.isAttachedToWindow())wm.removeView(buddy);
  if(voice!=null){voice.shutdown();voice=null;}
  sounds.release();if(tone!=null)tone.release();
  stopForeground(true);super.onDestroy();
 }
 void hide(){following=false;round++;if(sheet!=null){wm.removeView(sheet);sheet=null;}}
 GradientDrawable bg(int color,int radius){
  GradientDrawable b=new GradientDrawable();b.setCornerRadius(dp(radius));b.setColor(color);return b;
 }
 void page(String title){
  sicknessMenu=false;
  round++;
  if(sheet==null){
   sheet=new ScrollView(this);sheet.setBackground(bg(0xfffff8ed,26));
   list=new LinearLayout(this);list.setOrientation(1);list.setPadding(dp(16),dp(14),dp(16),dp(16));sheet.addView(list);
   WindowManager.LayoutParams p=new WindowManager.LayoutParams(Math.min(w()-dp(32),dp(326)),-2,TYPE_APPLICATION_OVERLAY,FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
   p.gravity=Gravity.CENTER;wm.addView(sheet,p);
  }
  list.removeAllViews();sheet.scrollTo(0,0);
  TextView t=new TextView(this);t.setText(title);t.setGravity(17);t.setTextSize(19);t.setTextColor(0xff603e30);t.setTypeface(Typeface.DEFAULT_BOLD);t.setPadding(0,dp(6),0,dp(10));list.addView(t);
 }
 Button row(String label,Runnable action){
  Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(17);
  boolean red=label.contains("Çıkış");
  b.setTextColor(red?0xff9a302c:0xff174f45);b.setBackground(bg(red?0xffffded9:0xffdff2e8,16));
  b.setOnClickListener(v->action.run());
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(6);list.addView(b,lp);return b;
 }
 void menu(){
  removeWheel(true);clearExerciseEffects();h.removeCallbacks(stepAside);pauseWalk();knock=0;
  if(trust.sheltering(now())||peekWindow){if(!trust.escaping(now()))timidMenu();return;}
  if(lure!=null){page("Yem hazır");row("Yemi kaldır",()->{removeLure();hide();Follow.sync();wakeTick();});row("Menüyü kapat",this::hide);row("Çıkış yap",this::leave);return;}
  page((age()<28?"Bebek ":"")+name()+"  •  "+(age()+1)+". gün  •  "+weight+" g\n"+(now()<sick?"Midem bulanıyor":now()<fullUntil?"Tokum • "+((fullUntil-now()+59999)/60000)+" dk":hungry()?"Acıktım":"Tokum")+(dirty?"  •  Kirliyim":""));
  sicknessMenu=now()<sick;
  row("🎮  Oyun oyna",this::games);
  row("🎀  Süsle",this::decorations);
  row("🥕  Besle",()->{
   if(Rules.isFull(now(),fullUntil)){fullReply();return;}
   if(now()<eat){hide();return;}
   page("Ne yiyelim?");
   row("🌻  Çekirdek",()->feed(0));
   row("🥕  Havuç",()->feed(1));
   row("🍎  Elma",()->feed(2));
   row("🥦  Brokoli",()->feed(3));
   row("Vazgeç",()->{hide();sulk=now()+60000;data.edit().putLong("sulk",sulk).apply();});
  });
  row("🛁  Banyo yaptır",this::wash);
  row("📷  Fotoğraf çek",this::photo);
  row("✏️  İsim değiştir",()->open(7));
  row("Menüyü kapat",this::hide);
  row("Çıkış yap",this::leave);
 }
 void decorations(){
  page("Fındık'ın görünümü");
  row("🐹  Tüy rengi · "+Look.COLORS[Math.min(Look.COLORS.length-1,Math.max(0,data.getInt("fur",0)))],this::colors);
  row("🎩  Şapkalar ve taçlar",()->accessory("headStyle","Baş süsü",Look.HEAD,Look.head(data)));
  row("👓  Gözlük ve bıyık",()->accessory("faceStyle","Yüz süsü",Look.FACE,data.getInt("faceStyle",0)));
  row("🧣  Atkı ve papyon",()->accessory("bodyStyle","Boyun süsü",Look.BODY,data.getInt("bodyStyle",0)));
  row("Tüm süsleri çıkar",()->{data.edit().putInt("headStyle",0).putInt("faceStyle",0).putInt("bodyStyle",0).remove("hat").apply();hat="";hide();buddy.invalidate();});
  row("Geri",this::menu);
 }
 void colors(){
  page("Tüy rengini seç");int selected=data.getInt("fur",0);
  for(int i=0;i<Look.COLORS.length;i++){final int v=i;row((selected==i?"✓  ":"")+Look.COLORS[i],()->{data.edit().putInt("fur",v).apply();hide();happy=now()+1500;buddy.invalidate();});}
  row("Geri",this::decorations);
 }
 void accessory(String key,String label,String[] options,int current){
  page(label);
  for(int i=0;i<options.length;i++){final int v=i;row((current==i?"✓  ":"")+options[i],()->{data.edit().putInt(key,v).apply();hide();happy=now()+1500;buddy.invalidate();});}
  row("Geri",this::decorations);
 }
 void wash(){open(6);}
 void games(){open(0);}
 class Buddy extends View {
  Paint p=new Paint(3);
  Bitmap soil=BitmapFactory.decodeResource(getResources(),getResources().getIdentifier("soil","drawable",getPackageName()));
  Bitmap baby=BitmapFactory.decodeResource(getResources(),getResources().getIdentifier("baby","drawable",getPackageName()));
  Bitmap steps=BitmapFactory.decodeResource(getResources(),getResources().getIdentifier("steps","drawable",getPackageName()));
  Bitmap frames=BitmapFactory.decodeResource(getResources(),getResources().getIdentifier("frames","drawable",getPackageName()));
  Bitmap pleading=BitmapFactory.decodeResource(getResources(),getResources().getIdentifier("pleading","drawable",getPackageName()));
  Bitmap startled=BitmapFactory.decodeResource(getResources(),getResources().getIdentifier("startled","drawable",getPackageName()));
  float x,y,strokeX,strokeY,circleX,circleY;
  long stroked,lastStroke;
  boolean moved,down;
  Runnable hold=()->{if(down&&!moved&&!leaving&&now()>sulk){down=false;performHapticFeedback(0);menu();}};
  Buddy(){super(Pet.this);setContentDescription("Fındık, menü için basılı tut");p.setTextAlign(Paint.Align.CENTER);}
  public boolean onTouchEvent(MotionEvent e){
   int action=e.getActionMasked();
   if(leaving||sheet!=null||trust.escaping(now())||now()<dizzyUntil)return true;
   if(action==MotionEvent.ACTION_DOWN&&wheel!=null)removeWheel(true);
   if(trust.hidden(now())||peekWindow){
    if(!peekWindow)return false;
    if(action==MotionEvent.ACTION_DOWN){down=true;moved=false;x=e.getRawX();y=e.getRawY();h.postDelayed(hold,550);}
    else if(action==MotionEvent.ACTION_MOVE&&down&&Math.hypot(e.getRawX()-x,e.getRawY()-y)>dp(6)){moved=true;h.removeCallbacks(hold);}
    else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){h.removeCallbacks(hold);down=false;}
    return true;
   }
   if(now()<sulk){
    long t=now();
    if(action==0){pauseWalk();following=false;strokeX=e.getX();strokeY=e.getY();lastStroke=t;stroked=0;}
    if(action==2&&Math.hypot(e.getX()-strokeX,e.getY()-strokeY)>dp(2)){
     long gap=t-lastStroke;
     stroked=gap>550?0:stroked+gap;lastStroke=t;strokeX=e.getX();strokeY=e.getY();
     if(stroked>=5000){sulk=0;data.edit().putLong("sulk",0).apply();petting();stroked=0;}
     invalidate();
    }
    if(action==1&&stroked==0&&e.getEventTime()-e.getDownTime()<300)stepAside.run();
    if(action==1||action==3)stroked=0;
    return true;
   }
   if(action==0){
    h.removeCallbacks(stepAside);following=false;pauseWalk();down=true;moved=false;x=e.getRawX();y=e.getRawY();
    // Use window-local coordinates, including batched historical samples, so a window inset
    // or a smaller circle around the hamster's head cannot discard the entire gesture.
    circleX=getWidth()*.5f;circleY=getHeight()*.60f;
    circle.begin(e.getEventTime(),e.getX(),e.getY());
    h.postDelayed(hold,550);
   }else if(action==2 && down){
    int dx=(int)(e.getRawX()-x),dy=(int)(e.getRawY()-y);
    if(moved||Math.hypot(dx,dy)>dp(3)){
     moved=true;h.removeCallbacks(hold);
     boolean canCircle=wheel==null&&!trust.wary&&lure==null&&now()>=Math.max(Math.max(eat,sick),Math.max(Math.max(sulk,fear),pantUntil));
     // Android keeps delivering this single gesture to the hamster after it leaves the small window.
     // Normal outside taps still use Follow and never enter the circle recognizer.
     if(canCircle){
      float step=Math.max(1,dp(2)),span=Math.max(6,dp(10)),reach=dp(280);
      for(int i=0;i<e.getHistorySize();i++){
       if(circle.point(e.getHistoricalEventTime(i),e.getHistoricalX(i),e.getHistoricalY(i),circleX,circleY,step,span,reach)){beginDizzy();return true;}
      }
      if(circle.point(e.getEventTime(),e.getX(),e.getY(),circleX,circleY,step,span,reach)){beginDizzy();return true;}
     }
     petting();invalidate();
    }
   }else if(action==1||action==3){
    h.removeCallbacks(hold);circle.end(e.getEventTime());
    if(down&&!moved&&action==1){
     h.removeCallbacks(stepAside);
     if(now()-lastTap<350){scare();lastTap=0;}
     else{lastTap=now();h.postDelayed(stepAside,350);}
     invalidate();
    }
    down=false;
   }
   return true;
  }
  void label(Canvas c,String s,float x,float y,int size){
   p.setTextSize(size);p.setColor(0xff57392f);c.drawText(s,x,y,p);
  }
  void tears(Canvas c,long t,boolean side){
   int[] eyes=side?new int[]{79}:new int[]{43,81};
   for(int j=0;j<eyes.length;j++)for(int k=0;k<2;k++){
    float u=((t/14+j*21+k*32)%65)/65f;
    float tx=eyes[j]+(side?-u*17:(j==0?-1:1)*u*12),ty=79+u*35;
    p.setColor(Color.argb((int)(215*(1-u*.65)),112,202,248));
    Path drop=new Path();drop.moveTo(tx,ty-5);drop.cubicTo(tx-3,ty,tx-4,ty+5,tx,ty+5);drop.cubicTo(tx+4,ty+5,tx+3,ty,tx,ty-5);drop.close();c.drawPath(drop,p);
    p.setColor(0xbaffffff);c.drawCircle(tx-1,ty+1,1.1f,p);
   }
  }
  void drawPeek(Canvas c,long t){
   c.save();
   c.clipRect(0,0,53,75);
   float opened=1;
   if(sheet==null&&!down&&lure==null&&t>=replyUntil){
    opened=Math.max(0,Math.min(1,Math.min((t-(trust.peekUntil-Rules.PEEK_TIME))/330f,(trust.peekUntil-t)/330f)));
   }
   float shift=(float)Math.sin(t*.004)*2+(shelterRight?1:-1)*(1-opened)*53;
   float x=shelterRight?0:-67;
   // Crop only the upper face, as if its body remains behind the edge of the display.
   c.clipRect(0,0,53,68);
   int fur=data.getInt("fur",0);
   c.drawBitmap(Look.tint(startled,fur),null,new RectF(x+shift,4,x+shift+120,124),p);
   Look.accessories(c,new RectF(x+shift,4,x+shift+120,124),Look.head(data),data.getInt("faceStyle",0),0,false,false);
   c.restore();
   if(t<replyUntil){p.setColor(0xfffff5db);c.drawRoundRect(0,51,53,75,7,7,p);label(c,"Tokum",26,66,11);}
  }
  void spiral(Canvas c,float x,float y,long t){
   Paint a=new Paint(3);a.setColor(0xfff9eeda);c.drawCircle(x,y,9.6f,a);
   a.setColor(0xff523738);a.setStyle(Paint.Style.STROKE);a.setStrokeWidth(1.9f);a.setStrokeCap(Paint.Cap.ROUND);
   Path line=new Path();double spin=t*.013;
   for(int i=0;i<=82;i++){float r=.6f+i*.103f;double angle=spin+i*.22;float xx=x+r*(float)Math.cos(angle),yy=y+r*(float)Math.sin(angle);if(i==0)line.moveTo(xx,yy);else line.lineTo(xx,yy);}
   c.drawPath(line,a);
  }
  void star(Canvas c,float x,float y,float radius){
   Paint a=new Paint(3);a.setColor(0xffffd56a);Path s=new Path();
   for(int i=0;i<10;i++){double angle=i*Math.PI/5-Math.PI/2;float r=i%2==0?radius:radius*.42f;float px=x+r*(float)Math.cos(angle),py=y+r*(float)Math.sin(angle);if(i==0)s.moveTo(px,py);else s.lineTo(px,py);}s.close();c.drawPath(s,a);
   a.setColor(0xff9e7032);a.setStyle(Paint.Style.STROKE);a.setStrokeWidth(.8f);c.drawPath(s,a);
  }
  void drawAfterExercise(Canvas c,long t,boolean dizzy){
   int fur=data.getInt("fur",0);c.save();
   p.setColor(0xffffffff);p.setStyle(Paint.Style.FILL);
   RectF area=new RectF(2,31,122,151);
   if(dizzy){
    c.rotate((float)(Math.sin(t*.010)*6),62,110);
    c.drawBitmap(Look.tint(startled,fur),null,area,p);
   }else{
    float pulse=(float)Math.sin(t*.018);float stretch=1+.035f*pulse;
    c.scale(1-.011f*pulse,stretch,62,148);
    Bitmap b=Look.tint(baby,fur);int a=b.getWidth()/3,h=b.getHeight()/3,n=pulse>-.25?7:5;
    c.drawBitmap(b,new Rect(n%3*a,n/3*h,(n%3+1)*a,(n/3+1)*h),area,p);
   }
   if(dirty)c.drawBitmap(soil,null,area,p);
   Look.accessories(c,area,Look.head(data),data.getInt("faceStyle",0),data.getInt("bodyStyle",0),false,false);
   if(dizzy){spiral(c,47,63,t);spiral(c,77,63,t);}
   c.restore();
   Paint a=new Paint(3);a.setStyle(Paint.Style.STROKE);a.setStrokeWidth(2);a.setStrokeCap(Paint.Cap.ROUND);
   if(dizzy){
    a.setColor(0xffe7a949);float phase=t*.24f%360;
    c.drawArc(new RectF(26,8,98,29),phase,145,false,a);c.drawArc(new RectF(26,8,98,29),phase+180,145,false,a);
    for(int k=0;k<3;k++){double angle=(phase+120*k)*Math.PI/180;star(c,62+34*(float)Math.cos(angle),18+12*(float)Math.sin(angle),5.3f);}
   }else{
    for(int k=0;k<3;k++){float f=((t/10+k*24)%70)/70f;a.setColor(Color.argb((int)(155*(1-f)),152,207,222));float x=82+22*f,y=81-3*k-6*f;c.drawArc(new RectF(x,y,x+8+4*f,y+7),-68,135,false,a);}
   }
  }
  protected void onDraw(Canvas c){
   c.scale(scale*size,scale*size);long t=now();
   if(peekWindow){drawPeek(c,t);return;}
   if(!leaving&&(t<dizzyUntil||t<pantUntil)){drawAfterExercise(c,t,t<dizzyUntil);return;}
   boolean sad=t<sulk||hungry(), joy=t<happy&&!sad&&!trust.wary;
   boolean fleeing=trust.escaping(t)&&!leaving;
   int phase=(int)((t-exit)/120%4);
   int index=leaving?new int[]{6,7,8,7}[phase]:sad?2:t<eat?5:t<knock?(knock-t>3400?((knock-t)%500<330?4:3):4):joy?1:0;
   Bitmap sprite=frames;
   if(walking){
    phase=(int)((SystemClock.uptimeMillis()-walkStart)/(following?95:130)%4);
    int stride=phase==3?1:phase;
    if(direction==3)index=6+stride;
    else{sprite=steps;index=3*direction+stride;}
   }
   if(!walking&&!leaving&&t>=knock){
    if(t<sick&&(Rules.resting(t,sick)||t%4000<900)){sprite=baby;index=4;}
    else if(t<eat){sprite=baby;index=food;}
    else if(sad||age()<28){sprite=baby;index=sad?8:joy?6:5;}
   }
   int fur=data.getInt("fur",0);sprite=Look.tint(sprite,fur);
   int a=sprite.getWidth()/3,b=sprite.getHeight()/3;
   int l=index%3*a,u=index/3*b;
   float lift=leaving||walking?0:joy?(float)Math.abs(5*Math.sin(t*.011)):0;
   float breath=walking?0:(float)Math.sin(t*(t<eat?.024:.003))*1.25f;
   c.save();c.translate(0,-lift);
   
   if(walking&&left)c.scale(-1,1,62,90);
   if(fleeing&&t-fleeBegan<250){
    c.drawBitmap(Look.tint(startled,fur),null,new RectF(2,31,122,151),p);
   }else if(t<knock&&!leaving&&!walking){
    float reach=knock-t>3450?(float)Math.sin((knock-t)*Math.PI/500):0;
    c.drawBitmap(Look.tint(pleading,fur),null,new RectF(2,31+breath-3*reach*reach,122,151),p);
   }else if((t<fear||trust.wary&&!walking&&t>=eat)&&!leaving&&!fleeing){
    c.translate((float)Math.sin(t*.065)*2,-3);
    c.drawBitmap(Look.tint(startled,fur),null,new RectF(2,31,122,151),p);
    if(t<fear)label(c,"!",102,30,26);
   }else c.drawBitmap(sprite,new Rect(l,u,l+a,u+b-(walking&&direction==1?3:0)),new RectF(2,31+breath,122,151),p);
   if(fleeing)tears(c,t,direction==0);
   if(dirty){
    boolean side=walking&&direction==0;
    p.setAlpha(245);
    c.drawBitmap(soil,null,side?new RectF(2,24,118,135):new RectF(2,31,122,151),p);
    p.setAlpha(255);
   }
   if(!leaving)Look.accessories(c,new RectF(2,31+breath,122,151),Look.head(data),data.getInt("faceStyle",0),data.getInt("bodyStyle",0),walking&&direction==0,walking&&direction==3);
   if(sad&&stroked>0)label(c,"❤ "+Math.min(5,stroked/1000+1)+"/5",62,26,16);
   if(down&&moved&&circle.turns>0&&!leaving&&t>=fear&&t>=sick&&!trust.wary){
    // A tiny progress arc is visible only while actually tracing completed circles.
    p.setColor(0xc8fff5da);p.setStyle(Paint.Style.FILL);c.drawRoundRect(38,1,86,25,11,11,p);
    label(c,circle.turns+"/10",62,17,12);
    p.setColor(0xffc28d42);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);
    c.drawArc(new RectF(40,3,84,23),-90,circle.turns*36,false,p);p.setStyle(Paint.Style.FILL);
   }
   if(!leaving){
    if(t<replyUntil){
     p.setColor(0xfffff5db);c.drawRoundRect(2,1,122,28,13,13,p);label(c,"Ben tokum",62,20,16);
    }else if(fleeing){label(c,"• • •",62,25,16);}
    else if(t<sick)label(c,"🤢 "+((sick-t+999)/1000)+" sn",62,25,16);
    else if(hungry()){
     p.setColor(0xfffff5db);c.drawRoundRect(2,1,122,28,13,13,p);label(c,"Ben acıktım!",62,20,15);
     if(knock-t>3450){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(0xbaffffff);c.drawCircle(96,94,12+(t%500)/32f,p);p.setStyle(Paint.Style.FILL);}
    }else if(joy){
     label(c,"💕",18,43-(t/45)%21,20);label(c,"💗",106,40-(t/60)%21,18);
    }
   }
   c.restore();
  }
 }
}




