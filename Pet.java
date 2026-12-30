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
 String hat,food="🌻";
 long fed,sulk,alert,happy,knock,eat,bath,exit;
 int origin,round;
 float scale;
 int dp(int n){return Math.round(scale*n);}
 int w(){return getResources().getDisplayMetrics().widthPixels;}
 int height(){return getResources().getDisplayMetrics().heightPixels;}
 long now(){return System.currentTimeMillis();}
 boolean hungry(){return now()-fed>=4*3600000L;}
 public IBinder onBind(Intent i){return null;}
 public void onCreate(){
  super.onCreate();
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("pet","Fındık",NotificationManager.IMPORTANCE_LOW));
  PendingIntent close=PendingIntent.getService(this,0,new Intent(this,Pet.class).setAction("quit"),PendingIntent.FLAG_IMMUTABLE);
  startForeground(7,new Notification.Builder(this,"pet").setSmallIcon(getApplicationInfo().icon)
    .setContentTitle("Fındık yanında").setContentText("Menü için Fındık’a basılı tut.")
    .setOngoing(true).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Çıkış yap",close).build());
  wm=getSystemService(WindowManager.class);
  scale=getResources().getDisplayMetrics().density;
  data=getSharedPreferences("pet",0);
  fed=data.getLong("fed",now());data.edit().putLong("fed",fed).apply();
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
   buddy=new Buddy();
   pos=new WindowManager.LayoutParams(dp(124),dp(152),TYPE_APPLICATION_OVERLAY,FLAG_NOT_FOCUSABLE|FLAG_LAYOUT_NO_LIMITS,PixelFormat.TRANSLUCENT);
   pos.gravity=Gravity.TOP|Gravity.LEFT;pos.x=w()-pos.width;pos.y=height()-pos.height-dp(100);
   try{wm.addView(buddy,pos);}catch(RuntimeException ex){stopSelf();return START_NOT_STICKY;}
   h.postDelayed(tick,2200);
  }else if(!leaving && now()>=sulk)menu();
  return START_STICKY;
 }
 void move(int x,int y){
  pos.x=Math.max(0,Math.min(w()-pos.width,x));
  pos.y=leaving?y:Math.max(dp(24),Math.min(height()-pos.height-dp(38),y));
  if(buddy.isAttachedToWindow())wm.updateViewLayout(buddy,pos);
 }
 public void onConfigurationChanged(android.content.res.Configuration c){
  super.onConfigurationChanged(c);
  if(buddy!=null){hide();pauseWalk();move(pos.x,pos.y);}
 }
 void leave(){
  if(buddy==null){stopSelf();return;}
  if(leaving)return;
  hide();pauseWalk();leaving=true;origin=pos.y;exit=now();
  if(voice!=null)voice.stop();
  h.removeCallbacks(tick);h.post(tick);
 }
 boolean walking, left;
 long nextWalk,walkStart,duration;
 int x0,y0,x1,y1,direction;
 void pauseWalk(){
  walking=false;nextWalk=now()+4500;
 }
 void roam(long t){
  if(!walking){
   if(t<nextWalk)return;
   x0=pos.x;y0=pos.y;
   x1=(int)(Math.random()*Math.max(0,w()-pos.width));
   y1=dp(24)+(int)(Math.random()*Math.max(0,height()-pos.height-dp(62)));
   int dx=x1-x0,dy=y1-y0;
   double distance=Math.hypot(dx,dy);
   if(distance<dp(40)){nextWalk=t+500;return;}
   direction=Math.abs(dy)<Math.abs(dx)*.55?0:dy<0?3:Math.abs(dx)<dy*.4?2:1;
   left=dx<0;walkStart=t;duration=(long)(distance*1000/dp(85));walking=true;
  }
  float f=Math.min(1f,(t-walkStart)/(float)duration);
  move(Math.round(x0+f*(x1-x0)),Math.round(y0+f*(y1-y0)));
  if(f>=1){walking=false;nextWalk=t+3500+(long)(Math.random()*7000);}
 }
 Runnable tick=new Runnable(){ public void run(){
  if(!Settings.canDrawOverlays(Pet.this)){stopSelf();return;}
  long t=now();
  if(leaving){
   float f=(t-exit)/2400f;
   if(f>=1){stopSelf();return;}
   move(pos.x,origin-Math.round(f*(origin+pos.height+dp(60))));
  }else if(getSystemService(PowerManager.class).isInteractive() && !getSystemService(KeyguardManager.class).isKeyguardLocked() && sheet==null && t>sulk && t>bath && hungry() && t>=alert){
   knock=t+5000;alert=t+30*60000;
   for(int d:new int[]{200,700,1200}) h.postDelayed(()->{if(!leaving && now()<knock && tone!=null)tone.startTone(ToneGenerator.TONE_PROP_BEEP,72);},d);
   h.postDelayed(()->{if(speak && !leaving && now()<knock)voice.speak("Ben acıktım!",TextToSpeech.QUEUE_FLUSH,null,"food");},1500);
  }
  if(!leaving){
   if(buddy.down||sheet!=null||t<sulk||t<eat||t<bath||t<happy||t<knock||
     !getSystemService(PowerManager.class).isInteractive()||getSystemService(KeyguardManager.class).isKeyguardLocked())pauseWalk();
   else roam(t);
  }
  buddy.invalidate();
  h.postDelayed(this,leaving?24:walking?33:t<Math.max(Math.max(happy,knock),Math.max(bath,eat))?45:180);
 }};
 public void onDestroy(){
  h.removeCallbacksAndMessages(null);hide();
  if(buddy!=null && buddy.isAttachedToWindow())wm.removeView(buddy);
  if(voice!=null){voice.shutdown();voice=null;}
  if(tone!=null)tone.release();
  stopForeground(true);super.onDestroy();
 }
 void hide(){round++;if(sheet!=null){wm.removeView(sheet);sheet=null;}}
 GradientDrawable bg(int color,int radius){
  GradientDrawable b=new GradientDrawable();b.setCornerRadius(dp(radius));b.setColor(color);return b;
 }
 void page(String title){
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
  pauseWalk();knock=0;
  page("Fındık  •  "+(hungry()?"Acıktım":"Tokum")+(dirty?"  •  Kirliyim":""));
  row("🎮  Oyun oyna",this::games);
  row("🎀  Süsle",()->{
   page("Bugün ne takayım?");
   String[] icons={"🎀","👑","🎩","🎄","🌸",""};
   String[] names={"Fiyonk","Taç","Şapka","Yılbaşı ağacı","Çiçek","Süsleri çıkar"};
   for(int n=0;n<icons.length;n++){String s=icons[n];row(s+"  "+names[n],()->{hat=s;data.edit().putString("hat",s).apply();hide();happy=now()+1800;});}
   row("Geri",this::menu);
  });
  row("🥕  Besle",()->{
   page("Ne yiyelim?");
   for(String item:new String[]{"🌻  Çekirdek","🥕  Havuç","🍎  Elma","🥦  Brokoli"})
    row(item,()->{food=item.split(" ")[0];fed=now();eat=fed+3100;alert=0;data.edit().putLong("fed",fed).apply();hide();});
   row("Vazgeç",()->{hide();sulk=now()+60000;data.edit().putLong("sulk",sulk).apply();});
  });
  row("🛁  Banyo yaptır",this::wash);
  row("Menüyü kapat",this::hide);
  row("Çıkış yap",this::leave);
 }
 void wash(){hide();dirty=false;data.edit().putBoolean("dirty",false).apply();bath=now()+4200;happy=bath+1500;}
 void games(){
  page("Oyun seç");
  row("🌰  Fındığı bul",()->find(0,0));
  row("⚡  Refleks testi",this::reaction);
  row("Geri",this::menu);
 }
 void played(){
  dirty=true;fed-=1800000;data.edit().putLong("fed",fed).putBoolean("dirty",true).apply();
 }
 void done(String score){
  played();page(score+"\nPatilerim kirlendi!");
  row("🛁  Banyo yaptır",this::wash);row("Daha sonra",this::hide);
 }
 void find(int turn,int score){
  page("Hangi kutuda?  "+(turn+1)+"/5\nYerini aklında tut");
  int token=round,target=(int)(Math.random()*3);
  Button[] choices=new Button[3];
  for(int j=0;j<3;j++){
   final int k=j;
   choices[j]=row(j==target?"🌰":"📦",()->{
    int result=score+(k==target?1:0);
    if(turn==4)done("Doğru seçim  "+result+"/5");else find(turn+1,result);
   });choices[j].setEnabled(false);
  }
  row("Geri",this::games);
  h.postDelayed(()->{if(token==round)for(Button b:choices){b.setText("📦");b.setEnabled(true);}},650-turn*90);
 }
 void reaction(){
  page("Yeşili görünce dokun!");
  int token=round;long[] start={0};
  Button b=row("🔴  Bekle",()->{if(start[0]==0)done("Biraz erken!");else done("Süren  "+(SystemClock.elapsedRealtime()-start[0])+" ms");});
  b.setMinHeight(dp(136));b.setBackground(bg(0xffffd6cc,20));row("Geri",this::games);
  h.postDelayed(()->{if(token==round){start[0]=SystemClock.elapsedRealtime();b.setBackground(bg(0xff78e796,20));b.setText("Şimdi!");}},1200+(int)(Math.random()*3200));
 }
 class Buddy extends View {
  Paint p=new Paint(3);
  Bitmap steps=BitmapFactory.decodeResource(getResources(),getResources().getIdentifier("steps","drawable",getPackageName()));
  Bitmap frames=BitmapFactory.decodeResource(getResources(),getResources().getIdentifier("frames","drawable",getPackageName()));
  float x,y;
  int px,py;
  boolean drag,moved,down;
  Runnable hold=()->{if(down&&!moved&&!leaving&&now()>sulk){down=false;performHapticFeedback(0);menu();}};
  Buddy(){super(Pet.this);setContentDescription("Fındık, menü için basılı tut");p.setTextAlign(Paint.Align.CENTER);}
  public boolean onTouchEvent(MotionEvent e){
   int action=e.getActionMasked();
   if(leaving||now()<sulk||sheet!=null)return true;
   if(action==0){
    pauseWalk();down=true;moved=false;x=e.getRawX();y=e.getRawY();px=pos.x;py=pos.y;drag=e.getY()>dp(114);
    h.postDelayed(hold,550);
   }else if(action==2 && down){
    int dx=(int)(e.getRawX()-x),dy=(int)(e.getRawY()-y);
    if(moved||Math.hypot(dx,dy)>dp(6)){
     moved=true;h.removeCallbacks(hold);
     if(drag)move(px+dx,py+dy);else{happy=now()+1700;knock=0;invalidate();}
    }
   }else if(action==1||action==3){
    h.removeCallbacks(hold);
    if(down&&!moved&&action==1){happy=now()+1200;invalidate();}
    down=false;
   }
   return true;
  }
  void label(Canvas c,String s,float x,float y,int size){
   p.setTextSize(size);p.setColor(0xff57392f);c.drawText(s,x,y,p);
  }
  protected void onDraw(Canvas c){
   c.scale(scale,scale);long t=now();
   boolean sad=t<sulk, joy=t<happy&&!sad;
   int phase=(int)((t-exit)/120%4);
   int index=leaving?new int[]{6,7,8,7}[phase]:sad?2:t<bath?1:t<eat?5:t<knock?(knock-t>3400?((knock-t)%500<330?4:3):4):joy?1:0;
   Bitmap sprite=frames;
   if(walking){
    phase=(int)((t-walkStart)/115%4);
    int stride=phase==3?1:phase;
    if(direction==3)index=6+stride;
    else{sprite=steps;index=3*direction+stride;}
   }
   int a=sprite.getWidth()/3,b=sprite.getHeight()/3;
   int l=index%3*a,u=index/3*b;
   float lift=leaving||walking?phase%2*4:joy?(float)Math.abs(5*Math.sin(t*.011)):0;
   float breath=(float)Math.sin(t*(index==5?.024:.003))*1.25f;
   c.save();c.translate(0,-lift);
   if(leaving)c.rotate(3*(phase-1.5f),62,90);
   if(walking&&left)c.scale(-1,1,62,90);
   c.drawBitmap(sprite,new Rect(l,u,l+a,u+b-(walking&&direction==1?3:0)),new RectF(2,31+breath,122,151),p);
   if(dirty){
    p.setColor(0x95593116);
    for(int j=0;j<8;j++)c.drawCircle((j%2==0?28:94)+(float)Math.sin(j*7)*5,103+j*4,j%3+2,p);
   }
   if(!leaving&&!hat.isEmpty()&&(walking||index!=4&&index!=3))label(c,hat,walking&&direction==0?84:63,(walking&&direction==0?72:52)+breath,37);
   if(!leaving && !sad){
    if(!walking&&index==5)label(c,food,62,114+breath,23);
    if(t<bath){
     for(int j=0;j<20;j++){
      float bx=9+j*31%106,by=143-(t/22+j*23)%65;
      p.setColor(0xa9a3e8ff);c.drawCircle(bx,by,5+j%6,p);p.setColor(-1);c.drawCircle(bx-2,by-3,2,p);
     }
    }else if(t<knock){
     p.setColor(0xfffff5db);c.drawRoundRect(2,1,122,28,13,13,p);label(c,"Ben acıktım!",62,20,15);
     if(index==4){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(0xbaffffff);c.drawCircle(38,95,12+(t%500)/32f,p);p.setStyle(Paint.Style.FILL);}
    }else if(joy){
     label(c,"💕",18,43-(t/45)%21,20);label(c,"💗",106,40-(t/60)%21,18);
    }
   }
   c.restore();
  }
 }
}
