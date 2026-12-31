package tr.findik;
import android.app.*;
import android.os.*;
import android.view.*;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.widget.*;
import java.io.File;
import java.util.*;

public class Play extends Activity {
 SharedPreferences prefs;
 Board board;
 SoundPool effects;
 int hop,finishSound;
 void jumpSound(boolean longer){
  effects.play(hop,.73f,.73f,1,0,longer?1.36f:1f);
 }
 protected void onDestroy(){
  if(effects!=null)effects.release();
  super.onDestroy();
 }
 MediaRecorder recorder;
 MediaPlayer player;
 File clip;
 Handler handler=new Handler(Looper.getMainLooper());
 long since,lastVoice;
 String status="Dinlemek için dokun";
 public void onCreate(Bundle state){
  super.onCreate(state);prefs=getSharedPreferences("pet",0);
  getWindow().setStatusBarColor(0xff163c41);
  getWindow().setNavigationBarColor(0xff163c41);
  clip=new File(getCacheDir(),"voice.m4a");clip.delete();
  effects=new SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
      .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
  finishSound=effects.load(this,getResources().getIdentifier("endgame","raw",getPackageName()),1);
  hop=effects.load(this,getResources().getIdentifier("jump","raw",getPackageName()),1);
  board=new Board();setContentView(board);
  int mode=getIntent().getIntExtra("mode",0);
  if(mode==7){
   EditText field=new EditText(this);field.setSingleLine(true);field.setText(prefs.getString("name","Fındık"));field.selectAll();
   field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(14)});
   new AlertDialog.Builder(this).setTitle("Yeni adım ne olsun?").setView(field)
    .setPositiveButton("Kaydet",(d,i)->{String n=field.getText().toString().trim();if(!n.isEmpty())prefs.edit().putString("name",n).apply();finish();})
    .setNegativeButton("Vazgeç",(d,i)->finish()).setOnCancelListener(d->finish()).show();
  }else board.start(mode);
 }
 protected void onResume(){super.onResume();if(Pet.live!=null)Pet.live.game(true);board.last=0;board.invalidate();}
 protected void onPause(){resetAudio();if(Pet.live!=null)Pet.live.game(false);super.onPause();}
 public void onBackPressed(){if(board.mode==0||board.mode==6)finish();else board.start(0);}
 void resetAudio(){
  handler.removeCallbacksAndMessages(null);
  if(recorder!=null){recorder.release();recorder=null;}
  if(player!=null){player.release();player=null;}
  clip.delete();status="Dinlemek için dokun";
 }
 void listen(){
  if(player!=null){resetAudio();return;}
  if(recorder!=null){repeat();return;}
  if(checkSelfPermission("android.permission.RECORD_AUDIO")!=0){requestPermissions(new String[]{"android.permission.RECORD_AUDIO"},8);return;}
  try{
   recorder=new MediaRecorder();recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
   recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
   recorder.setAudioSamplingRate(44100);recorder.setOutputFile(clip.getPath());recorder.prepare();recorder.start();
   since=SystemClock.elapsedRealtime();lastVoice=0;status="Dinliyorum…";handler.postDelayed(check,120);
  }catch(Exception ex){resetAudio();status="Mikrofon açılamadı";}
 }
 public void onRequestPermissionsResult(int request,String[] names,int[] result){
  super.onRequestPermissionsResult(request,names,result);
  if(request==8)status=result.length>0&&result[0]==0?"Başlamak için dokun":"Mikrofon izni gerekli";
 }
 Runnable check=new Runnable(){public void run(){
  if(recorder==null)return;
  long t=SystemClock.elapsedRealtime();
  try{if(recorder.getMaxAmplitude()>1100)lastVoice=t;}catch(Exception e){resetAudio();return;}
  if(t-since>=12000||lastVoice>0&&t-lastVoice>950)repeat();else handler.postDelayed(this,100);
 }};
 void repeat(){
  handler.removeCallbacks(check);
  try{
   recorder.stop();recorder.release();recorder=null;
   player=new MediaPlayer();player.setDataSource(clip.getPath());player.prepare();
   player.setOnCompletionListener(p->resetAudio());player.setOnErrorListener((p,a,b)->{resetAudio();return true;});
   player.setPlaybackParams(new PlaybackParams().setPitch(1.8f).setSpeed(1.09f));player.start();status="Şimdi sıra bende!";
  }catch(Exception e){resetAudio();status="Bir daha deneyelim";}
 }
 class Board extends View {
  Board(){super(Play.this);p.setTypeface(Typeface.create("sans-serif-medium",0));}
  Bitmap load(String s){return BitmapFactory.decodeResource(getResources(),getResources().getIdentifier(s,"drawable",getPackageName()));}
  Bitmap soil=load("soil"),scene=load("scenes"),baby=load("baby"),steps=load("steps");
  Paint p=new Paint(3);
  int ink=0xff163c41,cream=0xfffffaf0,mint=0xffa5f6d0;
  String[] titles={"Oyun bahçesi","Orman koşusu","Penaltı kupası","Meyve sepeti","Hafıza kartları","Ses taklidi","Banyo"};
  String[] hints={"","Tek dokunuş kısa • Çift dokunuş uzun","Topu kaleye doğru sürükleyip bırak","Sepeti parmağınla yönet","Aynı kartları bul","Sesin yalnızca bu turda kullanılır",""};
  String[] fruit={"🍎","🍓","🍋","🍇","🥝","🍒","🍑","🍉","🍊","🍐"};
  int mode,score,turn,stage,first,second,pairs,moves;
  boolean ended,aim,hit,started;
  long last;
  long tapTime;
  float air,scroll;
  boolean jumping,longJump;
  float keeperPhase,time,wait,jump,velocity,obstacle,ballX,ballY,goalX,goalY,flight,basket,toolX,toolY;
  float[] fx=new float[4],fy=new float[4];
  int[] type=new int[4];
  boolean[] matched;
  ArrayList<Integer> cards=new ArrayList<>();
  String message="";
  int random(int n){return (int)(Math.random()*n);}
  void drop(int i){fx[i]=24+random(312);type[i]=random(5)==0?-1:random(10);}
  void deal(){
   cards.clear();for(int i=0;i<4+stage*2;i++){cards.add(i);cards.add(i);}
   Collections.shuffle(cards);matched=new boolean[cards.size()];first=second=-1;pairs=0;wait=1.7f;
  }
  void start(int m){
   resetAudio();mode=m;keeperPhase=time=wait=jump=velocity=flight=0;started=ended=aim=hit=false;
   jumping=longJump=false;air=scroll=0;tapTime=0;
   if(m==1){started=true;olderType=obstacleType=-1;pickObstacle();dirty();}
   stage=turn=score=moves=0;message="";last=0;obstacle=390;basket=180;toolX=180;toolY=525;

   for(int i=0;i<4;i++){drop(i);fy[i]=80-i*148;}
   if(m==6)initBath();if(m==4)deal();invalidate();
  }
  void dirty(){if(mode==1||mode==2)prefs.edit().putBoolean("dirty",true).apply();}
  void end(){
   if(ended)return;
   ended=true;
   if(mode==1)effects.play(finishSound,.94f,.94f,1,0,hit?1f:1.28f);
   dirty();if(mode==6)prefs.edit().putBoolean("dirty",false).apply();
   else prefs.edit().putInt("best"+mode,Math.max(score,prefs.getInt("best"+mode,0))).apply();}
  void box(Canvas c,float x,float y,float w,float h,int color){
   p.setColor(color);c.drawRoundRect(x,y,x+w,y+h,16,16,p);
  }
  void txt(Canvas c,String s,float x,float y,float size,int col){
   p.setTextSize(size);p.setColor(col);p.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y,p);
  }
  void button(Canvas c,float y,String s,int col){box(c,25,y,310,51,col);txt(c,s,180,y+33,17,ink);}
  void pet(Canvas c,Bitmap b,int n,float x,float y,float d){
   int a=b.getWidth()/3,k=n%3*a,l=n/3*a;
   RectF area=new RectF(x-d/2,y-d/2,x+d/2,y+d/2);
   c.drawBitmap(Look.tint(b,prefs.getInt("fur",0)),new Rect(k,l,k+a,l+a),area,p);
   if(mode!=6)Look.accessories(c,area,Look.head(prefs),prefs.getInt("faceStyle",0),prefs.getInt("bodyStyle",0),b==steps,false);
  }
  float keeper(){return 180+108*(float)Math.sin(keeperPhase);}
  void update(float dt){
   if(ended)return;
   if(mode==2)keeperPhase+=dt*Rules.keeperSpeed(score);
   time+=dt;wait=Math.max(0,wait-dt);
   if(mode==1){
    if(jumping){
     air+=dt;jump=Rules.leap(air,longJump);
     if(jump<=0)jumping=false;
    }
    float travel=dt*Rules.speed(turn);
    scroll=(scroll+travel)%1440;
    obstacle-=travel;
    if(Rules.hits(obstacle,jump,obstacleType)){hit=true;end();return;}
    if(obstacle< -28){
     score++;
     if(++turn==30){end();return;}
     obstacle=390+random(80);pickObstacle();hit=false;
    }
   }else if(mode==2&&flight>0){
    flight+=dt*Rules.ballSpeed(score);
    if(flight>=1){
     flight=0;turn++;wait=1.15f;
     if(goalX<37||goalX>323||goalY<164||goalY>304)message="Dışarı!";
     else if(Math.abs(goalX-keeper())<39&&goalY>182)message="Kurtardı!";
     else{score++;message="Gooool!";}
    }
   }else if(mode==2&&turn==15&&wait==0)end();
   else if(mode==3&&started){
    for(int i=0;i<4;i++){
     fy[i]+=dt*(158+turn*2.3f);
     if(fy[i]>524){
      if(Math.abs(fx[i]-basket)<43){score=Math.max(0,score+(type[i]<0?-2:1));message=type[i]<0?"Çürük!  −2":"+1";wait=.42f;}
      turn++;if(turn>=60){end();break;}fy[i]-=592;drop(i);
     }
    }
   }else if(mode==4&&second>=0&&wait==0){
    if(cards.get(first).equals(cards.get(second))){matched[first]=matched[second]=true;pairs++;score+=10;}
    else score=Math.max(0,score-1);
    first=second=-1;
    if(pairs*2==cards.size()){if(stage==3)end();else{stage++;deal();}}
   }
  }
  Bitmap wildlife,obstacles;
  final Random obstacleRandom=new Random();
  int obstacleType,olderType;
  void pickObstacle(){
   int next=Rules.nextObstacle(obstacleRandom,olderType,obstacleType);
   olderType=obstacleType;obstacleType=next;
  }
  final Rect[] obstacleFrames={
   new Rect(33,113,361,292),new Rect(423,47,727,336),
   new Rect(45,415,351,720),new Rect(40,444,343,720)
  };
  void drawObstacle(Canvas c){
   if(obstacles==null)obstacles=load("obstacles");
   int frame=obstacleType;
   float width=Rules.obstacleWidth(frame),height=Rules.obstacleHeight(frame);
   if(frame==2 && time%1.4f<.22f){frame=3;height*=.91f;}
   float ground=498;
   p.setColor(0x55492a16);
   c.drawOval(obstacle-width*.46f,ground-4,obstacle+width*.46f,ground+2,p);
   p.setColor(-1);
   c.drawBitmap(obstacles,obstacleFrames[frame],
     new RectF(obstacle-width/2,ground-height,obstacle+width/2,ground),p);
  }
  void animal(Canvas c,int frame,float x,float y,float d,boolean left){
   int edge=wildlife.getWidth()/2,l=(frame%2)*edge,t=(frame/2)*edge;
   c.save();c.translate(x,y);
   if(left)c.scale(-1,1);
   c.drawBitmap(wildlife,new Rect(l+2,t+3,l+edge-2,t+edge-6),new RectF(-d/2,-d/2,d/2,d/2),p);
   c.restore();
  }
  void woodland(Canvas c){
   if(wildlife==null)wildlife=load("wildlife");
   for(int i=0;i<3;i++){
    float t=time+i*.48f;
    float x=(time*(80+i*12)+110+i*148)%615-100;
    float y=194+i*33+13*(float)Math.sin(t*3.8)+10*(float)Math.sin(t);
    animal(c,2+((int)(t*8)%2),x,y,43-i*4,false);
   }
  }
  void forest(Canvas c,int a){
   // Alternate mirrored tiles to avoid a visible join at the wrap point.
   Rect source=new Rect(3,0,a-4,scene.getHeight());
   for(int k=0;k<3;k++){
    float x=k*720-scroll;
    if(x>360||x+720<0)continue;
    c.save();c.translate(x,0);
    if(k%2==1)c.scale(-1,1,360,360);
    c.drawBitmap(scene,source,new RectF(0,0,721,720),p);
    c.restore();
   }
  }
  protected void onDraw(Canvas c){
   long t=SystemClock.uptimeMillis();float dt=last==0?0:Math.min(.05f,(t-last)/1000f);last=t;
   c.scale(getWidth()/360f,getHeight()/720f);
   int a=scene.getWidth()/3,mid=a*(mode==6?2:mode==2?1:0)+a/2;
   update(dt);
   if(mode==1)forest(c,a);else c.drawBitmap(scene,new Rect(mid-a/4,0,mid+a/4,scene.getHeight()),new RectF(0,0,360,720),p);
   if(mode==4)c.drawColor(0x88412665);
   if(mode==5)c.drawColor(0x99622549);
   box(c,12,34,336,61,0xf2163c41);
   txt(c,mode==0?prefs.getString("name","Fındık")+"  •  Oyunlar":titles[mode],180,72,20,cream);
   if(mode==0){
    pet(c,baby,6,180,169+(float)Math.sin(time*3)*4,136);
    String[] icons={"","🌲","⚽","🧺","🃏","🎙️"};
    for(int i=1;i<=5;i++)button(c,249+(i-1)*66,icons[i]+"   "+titles[i],cream);
    button(c,604,"Ekrana dön",mint);
   }else if(ended){
    box(c,16,132,328,450,0xf7163c41);
    pet(c,baby,hit?8:6,180,225,142);
    txt(c,hit?"Takıldın!  "+score+" puan":mode==6?"Mis gibi oldum!":mode==2?score+" / 15 gol":score+" puan",180,333,26,cream);
    if(mode!=6){
     txt(c,"Rekor  "+prefs.getInt("best"+mode,0),180,365,16,mint);
     button(c,389,"Tekrar oyna",cream);
     if(mode==1||mode==2)button(c,450,"Patilerim kirlendi • Banyo",mint);
    }
    button(c,514,"Ekrana dön",cream);
   }else{
    String subtitle=hints[mode];
    if(mode==1){
     woodland(c);
     int step=jumping?2:((int)(time*9))%4;
     pet(c,steps,step==3?1:step,63,470-jump,79);
     drawObstacle(c);
     info(c,"Engel  "+(turn+1)+"/30     •     Puan  "+score);

    }else if(mode==2){
     box(c,24,152,312,163,cream);box(c,31,159,298,156,0xcc295864);
     p.setColor(0x55ffffff);p.setStrokeWidth(1);
     for(int j=0;j<15;j++)c.drawLine(40+j*20,159,40+j*20,313,p);
     for(int j=0;j<8;j++)c.drawLine(31,167+j*20,329,167+j*20,p);
     pet(c,baby,5,keeper(),250,93);
     info(c,"Şut  "+Math.min(15,turn+1)+"/15     •     Gol  "+score);
     if(aim){p.setColor(cream);p.setStrokeWidth(3);c.drawLine(180,535,goalX,goalY,p);txt(c,"◎",goalX,goalY+10,30,cream);}
     txt(c,"⚽",180+(goalX-180)*flight,535+(goalY-535)*flight+16-60*(float)Math.sin(flight*Math.PI),54-27*flight,cream);
     if(wait>0){box(c,78,350,204,58,ink);txt(c,message,180,388,25,cream);}
    }else if(mode==3){
     for(int i=0;i<4;i++)if(fy[i]>95)txt(c,type[i]<0?"🤢":fruit[type[i]],fx[i],fy[i],34,cream);
     pet(c,baby,5,basket,509,68);txt(c,"🧺",basket,564,62,cream);
     info(c,"Meyve  "+turn+"/60     •     Puan  "+score);
     if(wait>0)txt(c,message,basket,465,18,ink);
     subtitle="Sürükle  •  🤢 yakalarsan 2 puan gider";
    }else if(mode==4){
     info(c,"Tur  "+(stage+1)+"/4     •     Hamle  "+moves+"     •     "+score+" puan");
     for(int i=0;i<cards.size();i++){
      float x=18+82*(i%4),y=169+81*(i/4);
      boolean show=matched[i]||i==first||i==second||wait>0&&second<0;
      box(c,x,y,76,75,matched[i]?0x9979e6bc:show?cream:ink);
      txt(c,show?fruit[cards.get(i)]:"✦",x+38,y+50,32,mint);
     }
    }else if(mode==5){
     pet(c,baby,player!=null&&((int)(time*9))%2==0?7:5,180,300,232);
     info(c,status);
     button(c,482,recorder!=null?"Dinlemeyi bitir":player!=null?"Durdur":"🎙  Konuş",mint);
     box(c,10,560,340,61,ink);txt(c,"En fazla 12 saniye dinler.",180,584,14,cream);
     txt(c,"Susunca ince sesle tekrarlar.",180,605,14,cream);
    }else if(mode==6)drawBath(c);
    if(mode!=5&&mode!=6){box(c,8,577,344,43,0xef163c41);txt(c,subtitle,180,604,15,cream);}
   }
   if(mode!=0)button(c,632,mode==6?"Ekrana dön":"Oyunlara dön",cream);
   postInvalidateOnAnimation();
  }
  Bitmap bathTools,layer;
  Canvas surface;
  boolean washing,used;
  final Paint wipe=new Paint(3);
  final String[] titlesBath={"Köpürt","Durula","Kurula"};
  final String[] nextBath={"Suya geç","Havluyla kurula","Banyoyu bitir"};
  void initBath(){
   if(bathTools==null)bathTools=load("bathtools");
   if(layer==null){
    layer=Bitmap.createBitmap(720,1000,Bitmap.Config.ARGB_8888);
    surface=new Canvas(layer);surface.scale(2,2);
    wipe.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
   }
   layer.eraseColor(0);
   if(prefs.getBoolean("dirty",false))surface.drawBitmap(soil,null,new RectF(53,214,307,469),p);
   toolX=180;toolY=486;washing=used=false;
  }
  void tool(Canvas c,int n,float x,float y,float width){
   int a=bathTools.getWidth()/2,b=bathTools.getHeight()/2;
   int l=n%2*a,t=n/2*b;float r=width/2;
   c.drawBitmap(bathTools,new Rect(l+3,t+3,l+a-3,t+b-3),new RectF(x-r,y-r,x+r,y+r),p);
  }
  void rub(float x,float y){
   if(Math.hypot((x-180)/110,(y-342)/119)>1.04)return;
   if(washing&&used&&Math.hypot(toolX-x,toolY-y)<6)return;
   used=true;toolX=x;toolY=y;
   if(stage==0){
    tool(surface,0,x,y,60+random(27));
   }else{
    surface.drawCircle(x,y,stage==1?38:49,wipe);
    if(stage==1){
     for(int j=0;j<6;j++){
      float dx=x+random(48)-24,dy=y+random(40)-20;
      p.setColor(0x9993daf5);surface.drawOval(dx-2,dy-3,dx+2,dy+4,p);
      p.setColor(0xddffffff);surface.drawCircle(dx-1,dy-1,1,p);
     }
     p.setColor(-1);
    }
   }
  }
  void drawBath(Canvas c){
   pet(c,baby,stage==0?5:6,180,342,255);
   c.drawBitmap(layer,null,new RectF(0,0,360,500),p);
   info(c,(stage+1)+" / 3     •     "+titlesBath[stage]);
   if(stage==1&&washing){
    float hx=toolX+34,hy=toolY-76;
    p.setStrokeWidth(2);
    for(int j=0;j<17;j++){
     float f=(time*2.7f+j*.176f)%1;
     float dx=hx-20-f*14+(j%7-3)*(2+f*5),dy=hy+15+f*68;
     p.setColor(j%2==0?0xd6ffffff:0xd680d5ff);c.drawLine(dx,dy,dx-2,dy+8,p);
    }
    p.setColor(-1);tool(c,2,hx,hy,100);
   }else tool(c,stage+1,washing?toolX:180,washing?toolY:482,washing?99:78);
   box(c,11,524,338,39,0xef163c41);
   txt(c,new String[]{"Süngeri tüylerimde gezdir","Duşu köpüklerin üzerinde gezdir","Havluyla su damlalarını sil"}[stage],180,549,15,cream);
   button(c,571,nextBath[stage],used?mint:0xffc5cece);
  }
  void washTouch(float x,float y,boolean down,int event){
   if(down&&y>=571&&y<=622&&x>=25&&x<=335){
    if(!used)return;
    washing=false;used=false;
    if(stage==2){end();return;}
    stage++;
    if(stage==2){
     layer.eraseColor(0);
     for(int i=0;i<68;i++){
      double angle=i*2.4;float r=12*(float)Math.sqrt(i);
      float px=180+r*(float)Math.cos(angle),py=351+r*(float)Math.sin(angle);
      p.setColor(0xb969bddf);surface.drawOval(px-3,py-5,px+3,py+5,p);
      p.setColor(-1);surface.drawCircle(px-1,py-2,1.3f,p);
     }
    }
    return;
   }
   if(down){washing=y>=168&&y<524;toolX=180;toolY=500;}
   if(washing&&(down||event==2))rub(x,y);
   if(event==1||event==3)washing=false;
  }
  void info(Canvas c,String s){box(c,25,101,310,40,cream);txt(c,s,180,127,16,ink);}
  public boolean onTouchEvent(MotionEvent e){
   float x=e.getX()*360/getWidth(),y=e.getY()*720/getHeight();
   int event=e.getActionMasked();boolean down=event==0;
   if(event==MotionEvent.ACTION_CANCEL){washing=false;aim=false;return true;}
   if(mode==0){
    if(down&&x>25&&x<335){
     if(y>=249&&y<579&&(y-249)%66<51)start(1+(int)((y-249)/66));
     else if(y>=604&&y<=655)finish();
    }return true;
   }
   if(down&&y>=632&&y<=683){if(mode==6)finish();else start(0);return true;}
   if(ended){
    if(down&&mode!=6&&y>=389&&y<440)start(mode);
    else if(down&&(mode==1||mode==2)&&y>=450&&y<501)start(6);
    else if(down&&y>=514&&y<565)finish();
    return true;
   }
   if(mode==1&&down){
    if(!jumping){
     jumping=true;longJump=false;air=0;tapTime=e.getEventTime();jumpSound(false);
    }else if(!longJump&&Rules.canExtend(e.getEventTime()-tapTime)){
     // Keep the current height when transitioning into the longer arc.
     air=.59f*(1-(float)Math.sqrt(1-jump/128f));
     longJump=true;jumpSound(true);
    }
   }else if(mode==2&&flight==0&&wait==0){
    if(down&&Math.hypot(x-180,y-535)<60)aim=true;
    if(aim){
     goalX=x;goalY=y;
     if(event==1){aim=false;if(y<430){flight=.001f;dirty();}}
    }
   }else if(mode==3){started=true;basket=Math.max(34,Math.min(326,x));}
   else if(mode==4&&down&&wait==0&&x>=18&&x<346&&y>=169){
    int i=(int)((x-18)/82)+(int)((y-169)/81)*4;
    if(i<cards.size()&&!matched[i]&&first!=i){
     if(first<0)first=i;else{second=i;moves++;wait=.7f;}
    }
   }else if(mode==5&&down&&y>=482&&y<=533)listen();
   else if(mode==6)washTouch(x,y,down,event);
   return true;
  }
 }
}

