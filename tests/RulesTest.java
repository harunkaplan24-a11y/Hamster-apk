package tr.findik;

public class RulesTest {
 public static void main(String[] args){
  Rules.Trust trust=new Rules.Trust();
  long moment=1700000000000L;
  assert !trust.scare(moment,1000);
  assert !trust.scare(moment+1000,1000);
  assert !trust.scare(moment+14000,1000); // consecutive chain expired
  assert !trust.scare(moment+15000,1000);
  assert trust.scare(moment+16000,1000);
  assert trust.escaping(moment+16500)&&trust.wary;
  assert trust.hidden(moment+17000)&&!trust.peek(moment+17000);
  assert trust.hideUntil==moment+17000+300000;
  assert trust.peek(moment+29000);
  assert !trust.peek(moment+29000+Rules.PEEK_TIME);
  assert trust.peek(moment+29000+Rules.PEEK_INTERVAL);
  assert trust.hidden(trust.hideUntil-1);
  assert !trust.hidden(trust.hideUntil);
  Rules.Trust restored=new Rules.Trust();restored.restore(moment+18000,trust.hideUntil,true);
  assert restored.hidden(moment+18000)&&restored.wary;
  restored.emerge();assert !restored.sheltering(moment+18000)&&restored.wary;
  restored.calm();assert !restored.wary&&restored.strikes==0;
  trust.calm();
  assert !trust.scare(moment+320000,1000);trust.calm();
  assert !trust.scare(moment+321000,1000)&&trust.strikes==1;
  Rules.CircleGesture circles=new Rules.CircleGesture();
  long circleTime=1800000000000L;
  for(int k=0;k<=9*32;k++){
   double a=k*Math.PI*2/32;
   assert !circles.point(circleTime+k*21,100+50*(float)Math.cos(a),100+50*(float)Math.sin(a),100,100,2,10,180);
  }
  boolean dizzy=false;
  for(int k=9*32+1;k<=10*32;k++){
   double a=k*Math.PI*2/32;
   dizzy|=circles.point(circleTime+k*21,100+50*(float)Math.cos(a),100+50*(float)Math.sin(a),100,100,2,10,180);
  }
  assert dizzy;
  circles.reset();
  for(int k=0;k<500;k++){
   double a=Math.sin(k*.1)*.7;
   assert !circles.point(circleTime+k*21,100+50*(float)Math.cos(a),100+50*(float)Math.sin(a),100,100,2,10,180);
  }
  circles.reset();dizzy=false;
  for(int k=0;k<=10*32;k++){
   double a=-k*Math.PI*2/32;
   dizzy|=circles.point(circleTime+k*21,100+50*(float)Math.cos(a),100+50*(float)Math.sin(a),100,100,2,10,180);
  }
  assert dizzy;
  circles.reset();
  for(int k=0;k<100;k++)assert !circles.point(circleTime+k*100,150,100,100,100,2,10,180);
  circles.reset();long clock=circleTime;boolean flexible=false;
  for(int turn=0;turn<11&&!flexible;turn++){
   // These little ellipses are off center, and the finger lifts in between.
   float bx=84+turn*.7f,by=74-turn*.4f;
   circles.begin(clock,bx+16,by);
   for(int k=1;k<=24;k++){
    double a=k*Math.PI*2/24;
    flexible|=circles.point(clock+k*27,bx+16*(float)Math.cos(a),by+11*(float)Math.sin(a),100,100,1,8,180);
   }
   clock+=850;circles.end(clock);clock+=350;
  }
  assert flexible;
  java.util.Random rng=new java.util.Random(572);
  int older=-1,last=-1;
  int[] count=new int[3];
  for(int k=0;k<10000;k++){
   int kind=Rules.nextObstacle(rng,older,last);
   assert kind!=last||kind!=older;
   count[kind]++;older=last;last=kind;
  }
  for(int kind=0;kind<3;kind++){
   assert count[kind]>3000&&count[kind]<3700;
   assert Rules.hits(63,0,kind);
   assert !Rules.hits(63,Rules.obstacleHeight(kind),kind);
   assert !Rules.hits(150,0,kind);
  }
  for(int goals=1;goals<=15;goals++){
   assert Rules.keeperSpeed(goals)>Rules.keeperSpeed(goals-1);
   assert Rules.ballSpeed(goals)>Rules.ballSpeed(goals-1);
  }
  for(int target:new int[]{0,350,2000}){
   int previous=350;
   for(int i=0;i<=240;i++){
    int current=Rules.coordinate(350,target,i/240f);
    assert Math.abs(target-current)<=Math.abs(target-previous);
    previous=current;
   }
   assert previous==target;
  }
  long onset=1700000000000L;
  assert !Rules.hungry(onset+21599999L,onset,0);
  assert Rules.hungry(onset+21600000L,onset,0);
  assert !Rules.hungry(onset+21600000L,onset+1,0);
  assert !Rules.hungry(onset+21600000L,onset,onset+21601000L);
  long until=Rules.fullUntil(onset);
  assert Rules.isFull(onset,until);
  assert Rules.isFull(onset+Rules.RECOVERY,until);
  assert Rules.isFull(onset+7199999,until);
  assert !Rules.isFull(onset+7200000,until);
  assert !Rules.isFull(onset+7200001,until);
  assert Rules.resting(0,Rules.RECOVERY);
  assert !Rules.resting(5000,Rules.RECOVERY);
  assert Rules.RECOVERY==30000;
  assert Rules.canExtend(250)&&!Rules.canExtend(320);
  assert Rules.leap(.41f,false)==71;
  assert Rules.leap(.59f,true)==128;
  assert Rules.leap(.85f,false)==0 && Rules.leap(.85f,true)>0;
  assert Rules.leap(1.2f,true)==0;
  for(int fps:new int[]{30,60,90,120}){
   for(int obstacle=0;obstacle<3;obstacle++)for(int kind=0;kind<3;kind++){
    boolean crashed=false;
    for(int i=0;i<fps*3;i++){
     float t=i/(float)fps;
     float x=390-Rules.speed(0)*t;
     float height=kind==0?0:Rules.leap(t-327f/155+(kind==1?.41f:.59f),kind==2);
     if(Rules.hits(x,height,obstacle))crashed=true;
    }
    assert crashed==(kind==0);
   }
  }
  System.out.println("Six-hour hunger, two-hour feeding lock, recovery, random log/cactus/rabbit, jumps, speed and movement tests passed");
 }
}



