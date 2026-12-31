set -eux
export PATH="$ANDROID_HOME/build-tools/35.0.0:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
jar="$ANDROID_HOME/platforms/android-35/android.jar"
mkdir -p out/probe
javac -source 8 -target 8 -classpath "$jar" -d out/probe tests/screen/Probe.java tests/screen/PhotoTest.java tests/screen/FearTest.java tests/screen/WheelTest.java
d8 --min-api 26 --lib "$jar" --output out/probe out/probe/tr/probe/*.class
aapt2 link -I "$jar" --manifest tests/screen/AndroidManifest.xml -o out/probe.apk
(cd out/probe && zip ../probe.apk classes.dex)
apksigner sign --ks out/test.jks --ks-pass pass:android out/probe.apk
export ANDROID_USER_HOME="$HOME/.android" ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"
image='system-images;android-34;default;x86_64'
timeout 230 sdkmanager "$image" >out/sdk.log || { tail out/sdk.log; exit 1; }
echo no | avdmanager create avd --force -n smoke -k "$image" -d pixel_4 -p "$ANDROID_AVD_HOME/smoke.avd"
if ! test -f "$ANDROID_AVD_HOME/smoke.ini"; then printf "avd.ini.encoding=UTF-8\npath=%s\ntarget=android-34\n" "$ANDROID_AVD_HOME/smoke.avd" > "$ANDROID_AVD_HOME/smoke.ini"; fi
ls -al "$ANDROID_AVD_HOME"
emulator -list-avds
config="$ANDROID_AVD_HOME/smoke.avd/config.ini"
sed -i -E '/^(hw.lcd.width|hw.lcd.height|hw.lcd.density|skin.name|skin.path) *=/d' "$config"
printf '\nhw.lcd.width=720\nhw.lcd.height=1280\nhw.lcd.density=320\nskin.name=720x1280\nhw.camera.front=emulated\nhw.camera.back=emulated\n' >> "$config"
echo "Emulator starting"; emulator -avd smoke -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -cores 2 >out/emu.log 2>&1 &
trap 'adb emu kill || true' EXIT
timeout 80 adb wait-for-device || { tail -40 out/emu.log; exit 1; }
for i in {1..75}; do
 if adb shell getprop sys.boot_completed | grep -q 1; then break; fi
 sleep 2
done
adb shell getprop sys.boot_completed | grep -q 1 || { tail -30 out/emu.log; exit 1; }
adb shell wm size 720x1280
adb shell wm density 320
adb shell input keyevent 82
adb install -g Findik.apk
adb install out/probe.apk
adb shell appops set tr.findik SYSTEM_ALERT_WINDOW allow
adb shell am start -W -n tr.findik/.Main
sleep 2
timeout 15 adb shell uiautomator dump /sdcard/main.xml
adb exec-out cat /sdcard/main.xml >out/main.xml
python3 - <<'PY'
import re,subprocess,xml.etree.ElementTree as e
for n in e.parse("out/main.xml").iter("node"):
 if n.get("text")=="Başlat":
  a,b,c,d=map(int,re.findall(r'\d+',n.get("bounds")))
  subprocess.run(["adb","shell","input","tap",str((a+c)//2),str((b+d)//2)],check=True)
  break
else: raise Exception(open("out/main.xml").read())
PY
sleep 2
adb shell am start -W -n tr.probe/.Probe
adb shell settings put secure enabled_accessibility_services tr.findik/.Follow
adb shell settings put secure accessibility_enabled 1
sleep 4
adb shell settings get secure touch_exploration_enabled
adb shell dumpsys accessibility | grep -Ei 'tr.findik|mServiceDetectsGestures|TouchExplorationEnabled' | head -20

adb logcat -c
adb shell wm size
screen_tap(){
 adb emu event mouse "$1" "$2" 0 1
 sleep .10
 adb emu event mouse "$1" "$2" 0 0
}
# Start away from the button. A tap directly on the pet belongs to the pet.
screen_tap 495 610
sleep .45
screen_tap 495 925
sleep 2.8
adb exec-out screencap -p >out/before.png
python3 - <<'CHECK'
from PIL import Image
im=Image.open("out/before.png").convert("RGB")
assert any(im.getpixel((x,230))[0]<150 for x in range(185,195)), "Probe button covered"
CHECK
screen_tap 190 230
sleep 2.85
adb exec-out screencap -p >out/button.png
screen_tap 495 820
sleep 2.65
adb exec-out screencap -p >out/blank.png
screen_tap 130 950
sleep .25
screen_tap 220 250
sleep 2.75
adb exec-out screencap -p >out/redirect.png
adb logcat -d -s Probe:I AndroidRuntime:E TouchExplorer:V | tail -40
test "$(adb logcat -d -s Probe:I | grep -c BUTTON_OK)" -ge 2 || { echo "Button did not receive tap"; exit 1; }
python3 - <<'PY'
from PIL import Image
results=[]
for f,x,y in [('button',190,230),('blank',495,820),('redirect',220,250)]:
 im=Image.open('out/'+f+'.png').convert("RGB")
 points=[(i,j) for j in range(50,1200,3) for i in range(0,720,3) if im.getpixel((i,j))[0]>165 and im.getpixel((i,j))[1]>78 and im.getpixel((i,j))[2]<159]
 assert len(points)>50,len(points)
 a,b=[sum(z)/len(z) for z in zip(*points)]
 print(f,"hamster",a,b,"target",x,y)
 results.append(abs(a-x)<65 and abs(b-y)<80)
assert results==[True,True,True],results
PY

# Real touchscreen gesture with Fındık Takip still enabled. This goes through the
# emulator input pipeline (not a directly dispatched View test).
screen_tap 360 720
sleep 2.35
adb exec-out screencap -p >out/circle-start.png
python3 - <<'CIRCLE'
from PIL import Image
import math,subprocess,time
im=Image.open("out/circle-start.png").convert("RGB")
points=[(x,y) for y in range(50,1200,3) for x in range(0,720,3) if im.getpixel((x,y))[0]>165 and im.getpixel((x,y))[1]>78 and im.getpixel((x,y))[2]<159]
assert len(points)>50
cx,cy=[sum(z)/len(z) for z in zip(*points)]
assert abs(cx-360)<65 and abs(cy-720)<80,(cx,cy)
# Small circles, slightly offset toward the hamster's face, as on a real phone.
cy-=12
rx,ry=39,31
def touch(k,down):
 a=2*math.pi*k/24
 x=round(cx+rx*math.cos(a));y=round(cy+ry*math.sin(a))
 subprocess.run(["adb","emu","event","mouse",str(x),str(y),"0",str(down)],check=True,stdout=subprocess.DEVNULL)
touch(0,1)
try:
 for k in range(1,12*24+1):
  touch(k,1);time.sleep(.018)
finally:touch(0,0)
CIRCLE
adb logcat -d -s FindikGesture:I | tail -15
adb logcat -d -s FindikGesture:I | grep -q DIZZY_CIRCLES_OK
echo REAL_CIRCLE_INPUT_OK

# Exercise hiding, peeking and feeding, then both camera directions.
adb shell settings put secure accessibility_enabled 0
adb shell settings delete secure enabled_accessibility_services
adb shell am instrument -w tr.probe/.FearTest | tee out/fear.log
grep -q FEAR_SMOKE_OK out/fear.log
adb shell am instrument -w tr.probe/.WheelTest | tee out/wheel.log
grep -q WHEEL_SMOKE_OK out/wheel.log
adb shell am instrument -w tr.probe/.PhotoTest | tee out/photo.log
grep -q PHOTO_SMOKE_OK out/photo.log



