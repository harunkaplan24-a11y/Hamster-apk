package tr.findik;

import android.content.SharedPreferences;
import android.graphics.*;
import java.util.WeakHashMap;

/** Fur-only color variants retain eyes, nose, whiskers and the original texture. */
final class Look {
 static final String[] COLORS={"Doğal altın","Krem","Tarçın","Çikolata","Gümüş gri","Kar beyazı"};
 static final String[] HEAD={"Yok","Fiyonk","Taç","Silindir şapka","Yılbaşı şapkası","Çiçek","Parti şapkası","Bere"};
 static final String[] FACE={"Yok","Yuvarlak gözlük","Güneş gözlüğü","Komik bıyık"};
 static final String[] BODY={"Yok","Papyon","Kırmızı atkı","Mavi atkı","Madalyon","Boyun fuları"};
 private static final WeakHashMap<Bitmap,Bitmap> cache=new WeakHashMap<>();
 private static int cachedColor=-1;
 static int head(SharedPreferences d){
  int v=d.getInt("headStyle",-1);if(v>=0)return v;
  switch(d.getString("hat","")){case "🎀":return 1;case "👑":return 2;case "🎩":return 3;case "🎄":return 4;case "🌸":return 5;default:return 0;}
 }
 static synchronized Bitmap tint(Bitmap original,int color){
  if(original==null||color<=0||color>=COLORS.length)return original;
  if(cachedColor!=color){cache.clear();cachedColor=color;}
  Bitmap result=cache.get(original);if(result!=null)return result;
  int w=original.getWidth(),h=original.getHeight();int[] pixels=new int[w*h];original.getPixels(pixels,0,w,0,0,w,h);
  for(int i=0;i<pixels.length;i++){
   int value=pixels[i],alpha=value>>>24;if(alpha==0)continue;
   int r=value>>16&255,g=value>>8&255,b=value&255;
   // Warm yellow/orange fur only: leave rosy pink and nearly neutral dark facial details alone.
   float warm=Math.min(r-g,(g-b)*1.35f);
   float f=Math.max(0,Math.min(1,(warm-3)/34f));
   if(f==0)continue;
   float lum=.299f*r+.587f*g+.114f*b,rr=r,gg=g,bb=b;
   switch(color){
    case 1:rr=lum*.68f+85;gg=lum*.68f+75;bb=lum*.68f+56;break;
    case 2:rr=lum*.94f+24;gg=lum*.60f+22;bb=lum*.43f+17;break;
    case 3:rr=lum*.66f+23;gg=lum*.45f+16;bb=lum*.34f+13;break;
    case 4:rr=lum*.86f+18;gg=lum*.87f+20;bb=lum*.94f+21;break;
    case 5:rr=lum*.43f+145;gg=lum*.43f+142;bb=lum*.43f+137;break;
   }
   pixels[i]=(alpha<<24)|(channel(r+(rr-r)*f)<<16)|(channel(g+(gg-g)*f)<<8)|channel(b+(bb-b)*f);
  }
  result=Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);cache.put(original,result);return result;
 }
 private static int channel(float a){return Math.round(Math.min(255,Math.max(0,a)));}
 private static void oval(Canvas c,Paint p,int color,float l,float t,float r,float b){
  p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawOval(l,t,r,b,p);
 }
 private static void round(Canvas c,Paint p,int color,float l,float t,float r,float b,float radius){
  p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRoundRect(l,t,r,b,radius,radius,p);
 }
 private static void path(Canvas c,Paint p,int color,float... xy){
  Path path=new Path();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);path.close();p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawPath(path,p);
 }
 private static void bow(Canvas c,Paint p,int color,float x,float y,float s){
  c.save();c.translate(x,y);c.scale(s,s);
  oval(c,p,0x443a2220,-18,-7,18,11);
  path(c,p,color,-17,-10,-3,-5,-3,5,-17,10,-20,7,-20,-7);
  path(c,p,color,17,-10,3,-5,3,5,17,10,20,7,20,-7);
  round(c,p,0xfff4cbd4,-5,-7,5,7,3);round(c,p,color,-4,-6,4,6,3);c.restore();
 }
 /** Draw chosen ornaments on an existing 120-unit sprite, using front or side alignment. */
 static void accessories(Canvas c,RectF bounds,int head,int face,int body,boolean profile,boolean back){
  c.save();c.translate(bounds.left,bounds.top);c.scale(bounds.width()/120,bounds.height()/120);
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStrokeCap(Paint.Cap.ROUND);
  if(profile)c.translate(15,4);
  if(!back){
   switch(body){
    case 1:bow(c,p,0xffc84060,60,79,.67f);break;
    case 2:case 3:{
     int col=body==2?0xffc23d3f:0xff326dad,shade=body==2?0xff832a31:0xff234b88;
     round(c,p,shade,32,70,88,84,8);round(c,p,col,32,70,88,80,7);
     round(c,p,col,68,77,84,105,5);for(int i=70;i<84;i+=4){p.setColor(shade);p.setStrokeWidth(1.4f);c.drawLine(i,104,i,109,p);}break;}
    case 4:
     p.setStyle(Paint.Style.STROKE);p.setColor(0xffb5873d);p.setStrokeWidth(3);c.drawLine(42,71,60,94,p);c.drawLine(78,71,60,94,p);p.setStyle(Paint.Style.FILL);
     oval(c,p,0xffb37626,51,86,69,104);oval(c,p,0xfff9cb64,53,88,67,102);oval(c,p,0xffe3a83e,57,92,63,98);break;
    case 5:
     path(c,p,0xff448d78,35,69,85,69,60,97);path(c,p,0xff9bdbbc,38,71,82,71,60,90);break;
   }
   if(!profile){
    switch(face){
     case 1:case 2:{
      if(face==2){oval(c,p,0xdd29343e,31,32,55,56);oval(c,p,0xdd29343e,65,32,89,56);}
      p.setColor(0xff523c36);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.6f);
      c.drawOval(31,32,55,56,p);c.drawOval(65,32,89,56,p);c.drawLine(55,42,65,42,p);c.drawLine(31,41,24,38,p);c.drawLine(89,41,96,38,p);
      p.setStyle(Paint.Style.FILL);if(face==2){oval(c,p,0x99ffffff,35,35,40,43);oval(c,p,0x99ffffff,69,35,74,43);}break;}
     case 3:
      oval(c,p,0xff574137,43,57,60,64);oval(c,p,0xff574137,60,57,77,64);oval(c,p,0xff574137,44,55,50,61);oval(c,p,0xff574137,70,55,76,61);break;
    }
   }
  }
  switch(head){
   case 1:bow(c,p,0xffed799b,42,15,.72f);break;
   case 2:
    path(c,p,0xffbe8732,34,8,44,17,60,2,75,17,86,8,80,28,40,28);
    path(c,p,0xffffd26b,35,8,44,15,60,1,75,15,85,8,78,24,42,24);
    oval(c,p,0xffee7a85,56,13,64,21);round(c,p,0xffeab751,40,23,80,28,2);break;
   case 3:
    round(c,p,0xff323b45,41,1,79,23,5);round(c,p,0xff795747,41,15,79,22,2);oval(c,p,0xff23292e,32,21,88,29);break;
   case 4:
    path(c,p,0xffb52b37,35,23,46,7,61,0,78,7,88,22,74,14,76,24);
    path(c,p,0xffe34b59,37,23,47,7,60,1,76,7,80,22);round(c,p,0xfff8f6ed,34,20,84,29,7);oval(c,p,0xfffaf6ee,79,15,92,28);break;
   case 5:
    for(int i=0;i<5;i++){double a=2*Math.PI*i/5;float x=40+8*(float)Math.cos(a),y=16+8*(float)Math.sin(a);oval(c,p,0xfff394b6,x-6,y-6,x+6,y+6);}
    oval(c,p,0xffffd76f,35,11,45,21);break;
   case 6:
    path(c,p,0xff6e8ad0,42,27,60,1,78,27);path(c,p,0xff96b5f3,50,17,64,14,69,21,46,23);oval(c,p,0xffffc767,55,0,65,10);break;
   case 7:
    oval(c,p,0xff427e95,35,3,85,30);round(c,p,0xff28647d,34,21,86,29,4);oval(c,p,0xff75b2bf,54,0,66,10);break;
  }
  c.restore();
 }
 private Look(){}
}
