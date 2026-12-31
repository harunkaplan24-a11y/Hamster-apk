package tr.findik;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.hardware.Camera;
import android.media.ExifInterface;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.List;

/** A private, foreground-only camera for taking pictures together with the pet. */
@SuppressWarnings("deprecation")
public final class Photo extends Activity {
 private final Handler handler = new Handler(Looper.getMainLooper());
 private TextureView preview;
 private FrameLayout viewport;
 private Portrait hamster;
 private TextView note, countdown, title;
 private Button shutter, flip, poseButton;
 private SeekBar sizeBar;
 private Camera camera;
 private int cameraId=-1, facing=Camera.CameraInfo.CAMERA_FACING_FRONT, rotation, displayAngle;
 private Camera.Size previewSize;
 private boolean resumed, fresh=true, busy=false, frontAvailable, rearAvailable;
 private boolean firstFrame=false, saving=false;
 private int captureGeneration;
 private int seconds, pose;
 private float px=.72f, py=.77f, fraction=.31f;
 private Bitmap baby, adult;
 private boolean young;
 private int fur,headStyle,faceStyle,bodyStyle;
 private String petName;
 private final int dark=0xff202c2a, ivory=0xfffff7e8;
 private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}

 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  petName=getSharedPreferences("pet",0).getString("name","Fındık");
  android.content.SharedPreferences prefs=getSharedPreferences("pet",0);fur=prefs.getInt("fur",0);headStyle=Look.head(prefs);faceStyle=prefs.getInt("faceStyle",0);bodyStyle=prefs.getInt("bodyStyle",0);
  young=System.currentTimeMillis()-getSharedPreferences("pet",0).getLong("born",System.currentTimeMillis())<28L*86400000L;
  baby=BitmapFactory.decodeResource(getResources(),getResources().getIdentifier("baby","drawable",getPackageName()));
  adult=BitmapFactory.decodeResource(getResources(),getResources().getIdentifier("frames","drawable",getPackageName()));
  frontAvailable=findCamera(Camera.CameraInfo.CAMERA_FACING_FRONT)>=0;
  rearAvailable=findCamera(Camera.CameraInfo.CAMERA_FACING_BACK)>=0;
  if(!frontAvailable)facing=Camera.CameraInfo.CAMERA_FACING_BACK;
  if(state!=null){
   facing=state.getInt("facing",facing);pose=state.getInt("pose");px=state.getFloat("px",px);
   py=state.getFloat("py",py);fraction=state.getFloat("fraction",fraction);
  }
  getWindow().setStatusBarColor(dark);getWindow().setNavigationBarColor(dark);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(dark);
  root.setPadding(dp(12),dp(4),dp(12),dp(8));
  if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,insets)->{
   android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
   v.setPadding(dp(12)+i.left,dp(4)+i.top,dp(12)+i.right,dp(8)+i.bottom);return insets;
  });
  LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
  Button back=button("‹ Geri");back.setOnClickListener(v->finish());top.addView(back);
  title=new TextView(this);title.setText(petName+" ile fotoğraf");title.setTextColor(ivory);title.setTextSize(20);
  title.setGravity(Gravity.CENTER);top.addView(title,new LinearLayout.LayoutParams(0,dp(54),1));
  root.addView(top);
  viewport=new FrameLayout(this);viewport.setBackgroundColor(0xff111513);viewport.setClipChildren(true);
  preview=new TextureView(this);viewport.addView(preview,new FrameLayout.LayoutParams(-1,-1));
  hamster=new Portrait();viewport.addView(hamster,new FrameLayout.LayoutParams(-1,-1));
  countdown=new TextView(this);countdown.setTextColor(0xffffffff);countdown.setTextSize(68);
  countdown.setTypeface(Typeface.DEFAULT_BOLD);countdown.setGravity(Gravity.CENTER);
  countdown.setShadowLayer(dp(5),0,dp(2),0xff222222);countdown.setVisibility(View.GONE);
  viewport.addView(countdown,new FrameLayout.LayoutParams(-1,-1));
  root.addView(viewport,new LinearLayout.LayoutParams(-1,0,1));
  note=new TextView(this);note.setTextColor(ivory);note.setTextSize(13);note.setGravity(Gravity.CENTER);
  note.setPadding(0,dp(7),0,dp(3));root.addView(note);
  LinearLayout actions=new LinearLayout(this);actions.setGravity(Gravity.CENTER);
  flip=button(facingLabel());flip.setOnClickListener(v->switchCamera());
  poseButton=button(poseLabel());poseButton.setOnClickListener(v->{pose=(pose+1)%3;poseButton.setText(poseLabel());hamster.invalidate();});
  actions.addView(flip,new LinearLayout.LayoutParams(0,dp(50),1));actions.addView(poseButton,new LinearLayout.LayoutParams(0,dp(50),1));
  root.addView(actions);
  LinearLayout sizes=new LinearLayout(this);sizes.setGravity(Gravity.CENTER_VERTICAL);
  TextView label=new TextView(this);label.setText("Boyut");label.setTextColor(ivory);sizes.addView(label);
  sizeBar=new SeekBar(this);sizeBar.setMax(100);sizeBar.setProgress(Math.round((fraction-.15f)/.43f*100));
  sizeBar.setContentDescription("Fındığın boyutu");sizes.addView(sizeBar,new LinearLayout.LayoutParams(0,dp(42),1));root.addView(sizes);
  sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar s,int p,boolean user){fraction=.15f+.43f*p/100f;hamster.clamp();hamster.invalidate();}
   public void onStartTrackingTouch(SeekBar s){}
   public void onStopTrackingTouch(SeekBar s){}
  });
  shutter=button("Fotoğraf çek · 3 sn");shutter.setTextSize(18);
  shutter.setOnClickListener(v->startCountdown());root.addView(shutter,new LinearLayout.LayoutParams(-1,dp(56)));
  setContentView(root);controls();note.setText("Kamera hazırlanıyor…");
  preview.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
   public void onSurfaceTextureAvailable(SurfaceTexture s,int w,int h){openCamera();}
   public void onSurfaceTextureSizeChanged(SurfaceTexture s,int w,int h){fitPreview();}
   public boolean onSurfaceTextureDestroyed(SurfaceTexture s){cancelCountdown();closeCamera();return true;}
   public void onSurfaceTextureUpdated(SurfaceTexture s){
    if(camera!=null&&!firstFrame){firstFrame=true;controls();note.setText(petName+"’ı istediğin yere sürükle.");}
   }
  });
 }
 private Button button(String t){Button b=new Button(this);b.setText(t);b.setAllCaps(false);return b;}
 private String facingLabel(){return facing==Camera.CameraInfo.CAMERA_FACING_FRONT?"Ön kamera ↻":"Arka kamera ↻";}
 private String poseLabel(){return new String[]{"Poz: Gülümse","Poz: Kahkaha","Poz: El salla"}[pose];}
 private int findCamera(int face){
  try{for(int i=0;i<Camera.getNumberOfCameras();i++){Camera.CameraInfo info=new Camera.CameraInfo();Camera.getCameraInfo(i,info);if(info.facing==face)return i;}}catch(RuntimeException ignored){}
  return -1;
 }
 @Override protected void onSaveInstanceState(Bundle state){
  state.putInt("facing",facing);state.putInt("pose",pose);state.putFloat("px",px);state.putFloat("py",py);state.putFloat("fraction",fraction);super.onSaveInstanceState(state);
 }
 @Override protected void onStart(){super.onStart();if(Pet.live!=null)Pet.live.game(true);}
 @Override protected void onResume(){
  super.onResume();resumed=true;
  if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
   note.setText("Fotoğraf çekmek için kamera izni gerekli.");controls();
   if(fresh){fresh=false;requestPermissions(new String[]{Manifest.permission.CAMERA},41);}
  }else{fresh=false;openCamera();}
 }
 @Override protected void onPause(){
  resumed=false;cancelCountdown();closeCamera();
  if(busy&&!saving){captureGeneration++;busy=false;}
  super.onPause();
 }
 @Override protected void onStop(){if(Pet.live!=null)Pet.live.game(false);super.onStop();}
 @Override public void onRequestPermissionsResult(int req,String[] names,int[] grant){
  super.onRequestPermissionsResult(req,names,grant);
  if(req==41){if(grant.length>0&&grant[0]==PackageManager.PERMISSION_GRANTED)openCamera();
   else note.setText("Kamera izni verilmedi. İzin vermek için tekrar dokun.");}
  if(req==42)note.setText(grant.length>0&&grant[0]==PackageManager.PERMISSION_GRANTED?"Fotoğraf çekmeye hazır.":"Galeriye kaydetmek için depolama izni gerekli.");
  controls();
 }
 private void controls(){
  if(shutter==null)return;
  boolean permitted=checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED;
  shutter.setEnabled(!busy&&seconds==0&&(!permitted||camera==null||firstFrame));
  shutter.setText(!permitted?"Kameraya izin ver":camera==null&&!busy?"Kamerayı tekrar aç":busy?"Kaydediliyor…":"Fotoğraf çek · 3 sn");
  flip.setEnabled(!busy&&seconds==0&&frontAvailable&&rearAvailable);
  poseButton.setEnabled(!busy&&seconds==0);
  sizeBar.setEnabled(!busy&&seconds==0);
 }
 private void switchCamera(){
  if(busy||seconds!=0)return;
  closeCamera();facing=facing==Camera.CameraInfo.CAMERA_FACING_FRONT?Camera.CameraInfo.CAMERA_FACING_BACK:Camera.CameraInfo.CAMERA_FACING_FRONT;
  flip.setText(facingLabel());openCamera();
 }
 private void openCamera(){
  if(!resumed||camera!=null||busy||!preview.isAvailable()||checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)return;
  cameraId=findCamera(facing);
  if(cameraId<0){note.setText("Bu kamerayı bulamadım.");controls();return;}
  try{
   Camera.CameraInfo info=new Camera.CameraInfo();Camera.getCameraInfo(cameraId,info);
   int degrees=getWindowManager().getDefaultDisplay().getRotation()*90;
   boolean front=info.facing==Camera.CameraInfo.CAMERA_FACING_FRONT;
   displayAngle=front?(360-(info.orientation+degrees)%360)%360:(info.orientation-degrees+360)%360;
   rotation=front?(info.orientation-degrees+360)%360:(info.orientation+degrees)%360;
   camera=Camera.open(cameraId);
   Camera.Parameters p=camera.getParameters();
   previewSize=choosePreview(p.getSupportedPreviewSizes());
   if(previewSize!=null){
    p.setPreviewSize(previewSize.width,previewSize.height);
    Camera.Size picture=choosePicture(p.getSupportedPictureSizes(),previewSize);
    if(picture!=null)p.setPictureSize(picture.width,picture.height);
   }
   List<String> modes=p.getSupportedFocusModes();
   if(modes!=null&&modes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
   p.setRotation(rotation);p.setJpegQuality(94);camera.setParameters(p);
   previewSize=camera.getParameters().getPreviewSize();
   camera.setDisplayOrientation(displayAngle);
   camera.setPreviewTexture(preview.getSurfaceTexture());firstFrame=false;fitPreview();camera.startPreview();
   note.setText("Kamera hazırlanıyor…");
  }catch(Exception e){closeCamera();note.setText("Kamera açılamadı. Tekrar deneyebilir veya diğer kameraya geçebilirsin.");}
  controls();
 }
 private Camera.Size choosePreview(List<Camera.Size> list){
  if(list==null||list.isEmpty())return null;
  float target=(displayAngle%180==0)?(float)viewport.getWidth()/Math.max(1,viewport.getHeight()):(float)viewport.getHeight()/Math.max(1,viewport.getWidth());
  Camera.Size best=null;double score=Double.MAX_VALUE;
  for(Camera.Size s:list){
   double pixels=(long)s.width*s.height;double q=Math.abs(Math.log((s.width/(double)s.height)/Math.max(.1f,target)))*4+Math.abs(Math.log(pixels/1800000d))*.25;
   if(q<score){score=q;best=s;}
  }
  return best;
 }
 private Camera.Size choosePicture(List<Camera.Size> list,Camera.Size display){
  if(list==null||list.isEmpty())return null;
  Camera.Size best=null;double score=Double.MAX_VALUE;
  for(Camera.Size s:list){
   double pixels=(long)s.width*s.height;double ratio=Math.abs(Math.log((s.width/(double)s.height)/(display.width/(double)display.height)));
   double q=ratio*15+Math.abs(Math.log(pixels/8000000d))*.12;
   if(q<score){score=q;best=s;}
  }
  return best;
 }
 private void fitPreview(){
  if(previewSize==null||preview.getWidth()==0||preview.getHeight()==0)return;
  float w=preview.getWidth(),h=preview.getHeight();
  float sw=displayAngle%180==0?previewSize.width:previewSize.height;
  float sh=displayAngle%180==0?previewSize.height:previewSize.width;
  float factor=Math.max(w/sw,h/sh);
  Matrix m=new Matrix();m.setScale(sw*factor/w,sh*factor/h,w/2,h/2);preview.setTransform(m);
 }
 private void closeCamera(){
  Camera c=camera;camera=null;firstFrame=false;
  if(c!=null){try{c.stopPreview();}catch(RuntimeException ignored){}try{c.release();}catch(RuntimeException ignored){}}
 }
 private void startCountdown(){
  if(busy||seconds!=0)return;
  if(checkSelfPermission(Manifest.permission.CAMERA)!=0){requestPermissions(new String[]{Manifest.permission.CAMERA},41);return;}
  if(camera==null){openCamera();return;}
  if(!firstFrame)return;
  if(Build.VERSION.SDK_INT<29&&checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)!=0){
   requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},42);return;
  }
  seconds=3;countdown.setText("3");countdown.setVisibility(View.VISIBLE);controls();handler.postDelayed(tick,1000);
 }
 private final Runnable tick=new Runnable(){public void run(){
  if(!resumed||camera==null){cancelCountdown();return;}
  if(--seconds>0){countdown.setText(""+seconds);handler.postDelayed(this,1000);}
  else{countdown.setVisibility(View.GONE);capture();}
 }};
 private void cancelCountdown(){handler.removeCallbacks(tick);seconds=0;if(countdown!=null)countdown.setVisibility(View.GONE);controls();}
 private void capture(){
  if(camera==null||busy)return;
  final float aspect=viewport.getWidth()/(float)Math.max(1,viewport.getHeight());
  final float x=px,y=py,size=fraction;final int p=pose,angle=rotation;
  final boolean front=facing==Camera.CameraInfo.CAMERA_FACING_FRONT;
  final int capture=++captureGeneration;busy=true;saving=false;controls();note.setText("Fotoğraf çekiliyor…");
  try{
   camera.takePicture(null,null,(data,source)->{
    if(capture!=captureGeneration)return;
    if(data==null||data.length==0){finishSave(false);return;}
    saving=true;
    new Thread(()->{
     boolean ok=false;
     try{Bitmap photo=compose(data,aspect,x,y,size,p,angle,front);save(photo);photo.recycle();ok=true;}
     catch(Exception|OutOfMemoryError e){android.util.Log.e("FindikPhoto","Photo save failed",e);}
     final boolean success=ok;handler.post(()->finishSave(success));
    },"findik-photo").start();
   });
  }catch(RuntimeException ex){finishSave(false);}
 }
 private void finishSave(boolean ok){
  busy=false;saving=false;closeCamera();
  if(resumed&&!isFinishing()){
   openCamera();note.setText(ok?"Fotoğraf galeriye kaydedildi!":"Fotoğraf kaydedilemedi. Tekrar deneyebilirsin.");
   Toast.makeText(this,ok?"Galeriye kaydedildi · Pictures/Findik":"Fotoğraf kaydedilemedi",Toast.LENGTH_LONG).show();
  }
  controls();
 }
 private Bitmap compose(byte[] jpeg,float aspect,float x,float y,float size,int p,int angle,boolean front)throws IOException{
  BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,bounds);
  BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=1;
  while(Math.max(bounds.outWidth,bounds.outHeight)/opts.inSampleSize>4800)opts.inSampleSize*=2;
  Bitmap source=BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,opts);
  if(source==null)throw new IOException("Camera returned invalid JPEG");
  ExifInterface exif=new ExifInterface(new ByteArrayInputStream(jpeg));
  int orientation=exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_UNDEFINED);
  Matrix rotate=new Matrix();
  switch(orientation){
   case ExifInterface.ORIENTATION_ROTATE_90:rotate.setRotate(90);break;
   case ExifInterface.ORIENTATION_ROTATE_180:rotate.setRotate(180);break;
   case ExifInterface.ORIENTATION_ROTATE_270:rotate.setRotate(270);break;
   case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:rotate.setScale(-1,1);break;
   case ExifInterface.ORIENTATION_FLIP_VERTICAL:rotate.setScale(1,-1);break;
   case ExifInterface.ORIENTATION_TRANSPOSE:rotate.setRotate(90);rotate.postScale(-1,1);break;
   case ExifInterface.ORIENTATION_TRANSVERSE:rotate.setRotate(270);rotate.postScale(-1,1);break;
   default:if(angle%180!=0&&source.getWidth()>source.getHeight())rotate.setRotate(angle);break;
  }
  if(front)rotate.postScale(-1,1);
  Bitmap upright=Bitmap.createBitmap(source,0,0,source.getWidth(),source.getHeight(),rotate,true);
  if(source!=upright)source.recycle();
  int w=upright.getWidth(),h=upright.getHeight();
  float cropW=Math.min(w,h*aspect),cropH=cropW/aspect;
  int ow=Math.max(1,Math.round(cropW)),oh=Math.max(1,Math.round(cropH));
  Bitmap result=Bitmap.createBitmap(ow,oh,Bitmap.Config.ARGB_8888);
  Canvas c=new Canvas(result);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  c.drawBitmap(upright,new Rect(Math.round((w-cropW)/2),Math.round((h-cropH)/2),Math.round((w+cropW)/2),Math.round((h+cropH)/2)),new RectF(0,0,ow,oh),paint);
  upright.recycle();drawHamster(c,ow,oh,x,y,size,p);return result;
 }
 private void save(Bitmap picture)throws IOException{
  String filename="Findik_"+System.currentTimeMillis()+".jpg";
  if(Build.VERSION.SDK_INT>=29){
   ContentValues values=new ContentValues();values.put(MediaStore.Images.Media.DISPLAY_NAME,filename);
   values.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");values.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/Findik");values.put(MediaStore.Images.Media.IS_PENDING,1);
   Uri uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
   if(uri==null)throw new IOException("Cannot create gallery entry");
   try{
    try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null||!picture.compress(Bitmap.CompressFormat.JPEG,95,out))throw new IOException("JPEG write failed");}
    values.clear();values.put(MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(uri,values,null,null);
   }catch(Exception e){getContentResolver().delete(uri,null,null);throw new IOException(e);}
  }else{
   File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),"Findik");
   if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create directory");
   File file=new File(dir,filename);
   try(FileOutputStream out=new FileOutputStream(file)){if(!picture.compress(Bitmap.CompressFormat.JPEG,95,out))throw new IOException("JPEG write failed");}
   catch(IOException e){file.delete();throw e;}
   MediaScannerConnection.scanFile(this,new String[]{file.getAbsolutePath()},new String[]{"image/jpeg"},null);
  }
 }
 private RectF hamsterBounds(int w,int h,float x,float y,float size){
  float side=Math.min(w,h)*size;return new RectF(x*w-side/2,y*h-side/2,x*w+side/2,y*h+side/2);
 }
 private void drawHamster(Canvas c,int w,int h,float x,float y,float size,int p){
  Bitmap atlas=Look.tint(young&&p!=2?baby:adult,fur);
  if(atlas==null)return;
  int index=p==2?4:young?(p==1?6:5):(p==1?1:0);
  int a=atlas.getWidth()/3,b=atlas.getHeight()/3,l=index%3*a,t=index/3*b;
  Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  RectF area=hamsterBounds(w,h,x,y,size);
  c.drawBitmap(atlas,new Rect(l,t,l+a,t+b),area,paint);
  Look.accessories(c,area,headStyle,faceStyle,bodyStyle,false,false);
 }
 private final class Portrait extends View{
  private float dx,dy;
  Portrait(){super(Photo.this);setContentDescription(petName+" fotoğraf pozu");}
  void clamp(){if(getWidth()==0||getHeight()==0)return;float r=Math.min(getWidth(),getHeight())*fraction/2;
   px=Math.max(r/getWidth(),Math.min(1-r/getWidth(),px));py=Math.max(r/getHeight(),Math.min(1-r/getHeight(),py));}
  @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){clamp();}
  @Override protected void onDraw(Canvas canvas){drawHamster(canvas,getWidth(),getHeight(),px,py,fraction,pose);}
  @Override public boolean onTouchEvent(android.view.MotionEvent e){
   if(busy||seconds!=0)return false;
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:
     if(!hamsterBounds(getWidth(),getHeight(),px,py,fraction).contains(e.getX(),e.getY()))return false;
     dx=e.getX()-px*getWidth();dy=e.getY()-py*getHeight();return true;
    case MotionEvent.ACTION_MOVE:px=(e.getX()-dx)/getWidth();py=(e.getY()-dy)/getHeight();clamp();invalidate();return true;
    case MotionEvent.ACTION_UP:performClick();return true;
    case MotionEvent.ACTION_CANCEL:return true;
    default:return true;
   }
  }
  @Override public boolean performClick(){super.performClick();return true;}
 }
}
