package tr.findik;

public class RulesTest {
 public static void main(String[] args){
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
