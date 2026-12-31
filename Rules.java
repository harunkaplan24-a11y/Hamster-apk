package tr.findik;

final class Rules {
 static final long SCARE_CHAIN=12000L, SHELTER_TIME=5*60000L, PEEK_INTERVAL=18000L, PEEK_TIME=4200L;
 /** Time-driven fear state. All timestamps use wall-clock milliseconds so hiding survives restarts. */
 static final class Trust {
  int strikes;long lastScare,escapeUntil,hideUntil,nextPeek,peekUntil;
  boolean wary;
  boolean escaping(long t){return escapeUntil>t;}
  boolean hidden(long t){return hideUntil>t&&!escaping(t);}
  boolean sheltering(long t){return hideUntil>t;}
  boolean scare(long t,long escapeDuration){
   if(sheltering(t))return false;
   if(lastScare==0||t-lastScare>SCARE_CHAIN||t<lastScare)strikes=0;
   lastScare=t;
   if(++strikes<3)return false;
   strikes=0;lastScare=0;wary=true;
   escapeUntil=t+escapeDuration;hideUntil=escapeUntil+SHELTER_TIME;
   nextPeek=escapeUntil+12000;peekUntil=0;
   return true;
  }
  boolean peek(long t){
   if(!hidden(t))return false;
   if(t>=nextPeek){peekUntil=t+PEEK_TIME;nextPeek=t+PEEK_INTERVAL;}
   return t<peekUntil;
  }
  void restore(long t,long until,boolean wasWary){
   wary=wasWary||until!=0;hideUntil=Math.min(t+SHELTER_TIME,until);
   escapeUntil=0;nextPeek=t+6000;peekUntil=0;
  }
  void emerge(){hideUntil=escapeUntil=nextPeek=peekUntil=0;wary=true;}
  void calm(){strikes=0;lastScare=0;wary=false;hideUntil=escapeUntil=nextPeek=peekUntil=0;}
 }
 static final long FIRST_EXERCISE=45000L, REPEAT_EXERCISE=105000L, WHEEL_RUN=12500L, PANT_TIME=5200L, DIZZY_TIME=6200L;
 /** Recognizes closed, curving finger paths, even small or off-center ones.
  * Each closed revolution counts once; short lifts preserve completed turns. */
 static final class CircleGesture {
  static final int REQUIRED_TURNS=10;
  static final long KEEP_PROGRESS=5000L;
  int turns;long last;boolean tracking,hasHeading;
  float x0,y0,px,py,minX,maxX,minY,maxY;
  double heading,bend,length;
  void reset(){turns=0;last=0;tracking=hasHeading=false;bend=length=0;}
  void segment(long t,float x,float y){
   tracking=true;hasHeading=false;last=t;x0=px=minX=maxX=x;y0=py=minY=maxY=y;bend=length=0;
  }
  void begin(long t,float x,float y){
   if(last!=0&&(t<last||t-last>KEEP_PROGRESS))reset();
   segment(t,x,y);
  }
  void end(long t){tracking=hasHeading=false;last=t;}
  boolean point(long t,float x,float y,float cx,float cy,float step,float minSpan,float maxRadius){
   if(last!=0&&t<last)return false; // ignore stale batched samples without erasing progress
   if(last!=0&&t-last>KEEP_PROGRESS)reset();
   if(Math.hypot(x-cx,y-cy)>maxRadius){tracking=false;last=t;return false;}
   if(!tracking||t-last>1800){begin(t,x,y);return false;}
   last=t;
   float dx=x-px,dy=y-py;double d=Math.hypot(dx,dy);
   if(d<step)return false;
   double a=Math.atan2(dy,dx);
   if(hasHeading){
    double delta=a-heading;
    while(delta>Math.PI)delta-=2*Math.PI;
    while(delta< -Math.PI)delta+=2*Math.PI;
    // A straight back-and-forth stroke has a near 180-degree reversal.
    if(Math.abs(delta)>Math.PI*.80){segment(t,px,py);}
    else bend+=delta;
   }
   hasHeading=true;heading=a;length+=d;
   minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);
   px=x;py=y;
   float wide=Math.max(maxX-minX,maxY-minY),narrow=Math.min(maxX-minX,maxY-minY);
   double close=Math.hypot(x-x0,y-y0);
   // Winding of the moving finger rather than angle about a fixed screen center.
   // Closing the path and requiring two-dimensional coverage filters linear petting.
   if(narrow>=minSpan&&narrow>=wide*.22f&&length>=wide*1.65&&Math.abs(bend)>=5.55
      &&close<=Math.max(step*2.7,wide*.31f)){
    turns++;segment(t,x,y);
    if(turns>=REQUIRED_TURNS){reset();return true;}
   }else if(wide>=minSpan&&(length>wide*10||Math.abs(bend)>10.5)){
    // A drifting path can start a fresh candidate without losing completed circles.
    segment(t,x,y);
   }
   return false;
  }
 }
 static final long HUNGER_INTERVAL=6*3600000L;
 static boolean hungry(long now,long fed,long fullUntil){
  return now>=fullUntil&&now-fed>=HUNGER_INTERVAL;
 }
 static final long RECOVERY=30000;
 static long fullUntil(long onset){return onset+2*3600000L;}
 static boolean isFull(long now,long until){return now<until;}
 static boolean resting(long t,long until){return until-t>RECOVERY-5000;}
 static int nextObstacle(java.util.Random random,int older,int last){
  if(last>=0&&last==older)return (last+1+random.nextInt(2))%3;
  return random.nextInt(3);
 }
 static float obstacleHeight(int kind){return kind==0?28:kind==1?42:44;}
 static float obstacleWidth(int kind){return kind==0?51:kind==1?44:44;}
 static boolean hits(float x,float jump,int kind){
  return Math.abs(x-63)<19+obstacleWidth(kind)*.4f && jump<obstacleHeight(kind)-5;
 }
 static float speed(int turn){return 155+turn*3;}
 static float leap(float seconds,boolean longer){
  float duration=longer?1.18f:.82f;
  float u=Math.max(0,Math.min(1,seconds/duration));
  return (longer?128:71)*4*u*(1-u);
 }
 static boolean canExtend(long elapsed){return elapsed>0&&elapsed<=310;}

 static float keeperSpeed(int goals){return 1.8f+goals*.24f;}
 static float ballSpeed(int goals){return 1.65f+goals*.075f;}
 static int coordinate(int from,int to,float progress){
  return from+Math.round(progress*(to-from));
 }
}



