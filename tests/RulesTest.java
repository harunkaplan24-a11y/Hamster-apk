package tr.findik;

public class RulesTest {
 public static void main(String[] args){
  for(int h=31;h<=54;h++){
   assert Rules.collision(63,0,h);
   assert !Rules.collision(63,h,h);
   assert !Rules.collision(150,0,h);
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
  System.out.println("Collision, speed and movement tests passed");
 }
}
