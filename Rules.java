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
 /** A continuous orbit gesture around the pet. Taps, back-and-forth strokes and ordinary swipes do not count. */
 static final class CircleGesture {
  static final double REQUIRED=Math.PI*20;
  double angle,sweep;long last;boolean tracking;
  void reset(){tracking=false;sweep=0;last=0;}
  boolean point(long t,float x,float y,float cx,float cy,float minRadius,float maxRadius){
   double dx=x-cx,dy=y-cy,r=Math.hypot(dx,dy);
   if(r<minRadius||r>maxRadius){tracking=false;sweep=0;last=0;return false;}
   double a=Math.atan2(dy,dx);
   if(!tracking||t-last>1200||t<last){tracking=true;sweep=0;angle=a;last=t;return false;}
   double delta=a-angle;
   while(delta>Math.PI)delta-=2*Math.PI;
   while(delta< -Math.PI)delta+=2*Math.PI;
   // Reject discontinuous jumps. Opposite movement subtracts from the winding.
   if(Math.abs(delta)>Math.PI*.65){sweep=0;}else sweep+=delta;
   angle=a;last=t;
   if(Math.abs(sweep)>=REQUIRED-.02){reset();return true;}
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


