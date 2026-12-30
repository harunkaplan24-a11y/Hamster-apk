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
 static float speed(int turn){return 155+turn*3;}
 static float leap(float seconds,boolean longer){
  float duration=longer?1.18f:.82f;
  float u=Math.max(0,Math.min(1,seconds/duration));
  return (longer?128:71)*4*u*(1-u);
 }
 static boolean canExtend(long elapsed){return elapsed>0&&elapsed<=310;}

 static boolean collision(float x,float jump,float height){
  return Math.abs(x-63)<24+height*.36f && jump<height-6;
 }
 static float keeperSpeed(int goals){return 1.8f+goals*.24f;}
 static float ballSpeed(int goals){return 1.65f+goals*.075f;}
 static int coordinate(int from,int to,float progress){
  return from+Math.round(progress*(to-from));
 }
}
