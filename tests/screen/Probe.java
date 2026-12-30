package tr.probe;
import android.app.Activity;
import android.os.Bundle;
import android.widget.*;
public class Probe extends Activity {
 public void onCreate(Bundle b){
  super.onCreate(b);
  FrameLayout root=new FrameLayout(this);
  root.setBackgroundColor(0xff123456);
  Button tap=new Button(this);
  tap.setText("Tap");
  tap.setBackgroundColor(0xff223344);
  tap.setOnClickListener(v->{root.setBackgroundColor(0xff114477);android.util.Log.i("Probe","BUTTON_OK");});
  FrameLayout.LayoutParams params=new FrameLayout.LayoutParams(300,200);
  params.leftMargin=60;params.topMargin=140;
  root.addView(tap,params);setContentView(root);
 }
}
