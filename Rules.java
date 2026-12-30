package tr.findik;

final class Rules {
 static boolean collision(float x,float jump,float height){
  return Math.abs(x-63)<24+height*.36f && jump<height-6;
 }
 static float keeperSpeed(int goals){return 1.8f+goals*.24f;}
 static float ballSpeed(int goals){return 1.65f+goals*.075f;}
 static int coordinate(int from,int to,float progress){
  return from+Math.round(progress*(to-from));
 }
}
