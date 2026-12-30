package tr.findik;

final class Rules {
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
