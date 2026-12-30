package tr.findik;
import android.app.*;
import android.os.*;
import android.content.*;
import android.provider.Settings;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;

public class Main extends Activity {
 Button start;
 public void onCreate(Bundle state){
  super.onCreate(state);
  LinearLayout box=new LinearLayout(this);
  box.setOrientation(1); box.setGravity(Gravity.CENTER); box.setBackgroundColor(0xfffff7ec);
  box.setPadding(56,64,56,64);
  ImageView image=new ImageView(this);
  image.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
  int size=(int)(150*getResources().getDisplayMetrics().density);
  box.addView(image,size,size);
  TextView info=new TextView(this);
  info.setText("Merhaba, ben "+getSharedPreferences("pet",0).getString("name","Fındık")+"!\n\nBeni okşa ya da menüm için basılı tut. Dokunduğun yere yürürüm. Takip açıkken dokunuşları ben alırım. Diğer uygulamaları kullanmak için bana bir kez dokun. Yeniden dokunursan takibe dönerim.\n\nDiğer uygulamaların üzerinde görünebilmem için izin verip buraya dön.\n");
  info.setTextSize(18); info.setGravity(17); info.setTextColor(0xff533228);
  box.addView(info);
  start=new Button(this);
  GradientDrawable bg=new GradientDrawable(); bg.setColor(0xff176657);bg.setCornerRadius(80);
  start.setBackground(bg);start.setTextColor(-1);start.setAllCaps(false);start.setTextSize(18);
  start.setOnClickListener(v->{
   if(!Settings.canDrawOverlays(this)){
    try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}
    catch(ActivityNotFoundException e){startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));}
   }else{
    startForegroundService(new Intent(this,Pet.class));finishAndRemoveTask();
   }
  });
  box.addView(start,-1,(int)(58*getResources().getDisplayMetrics().density));
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(box);setContentView(scroll);
  if(state==null && Build.VERSION.SDK_INT>=33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)
    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
 }
 protected void onResume(){super.onResume();start.setText(Settings.canDrawOverlays(this)?"Başlat":"Görüntüleme izni ver");}
}
