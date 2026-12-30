set -eu
javac -d out/test Rules.java tests/RulesTest.java
java -ea -cp out/test tr.findik.RulesTest
sdk="${ANDROID_HOME:?}"
export PATH="$sdk/build-tools/35.0.0:$PATH"
jar="$sdk/platforms/android-35/android.jar"
if ! test -f "$jar" || ! command -v aapt2; then
  "$sdk/cmdline-tools/latest/bin/sdkmanager" "platforms;android-35" "build-tools;35.0.0"
fi
mkdir -p out/classes out/dex
aapt2 compile --dir res -o out/res.zip
aapt2 link -I "$jar" --manifest AndroidManifest.xml -o out/base.apk out/res.zip
javac -encoding UTF-8 -source 8 -target 8 -classpath "$jar" -d out/classes *.java
d8 --min-api 26 --lib "$jar" --output out/dex out/classes/tr/findik/*.class
(cd out/dex && zip ../base.apk classes.dex)
zipalign -f 4 out/base.apk out/aligned.apk
if [ ! -f out/test.jks ]; then
keytool -genkeypair -keystore out/test.jks -storepass android -keypass android -alias findik -keyalg RSA -validity 10000 -dname CN=Findik
fi
apksigner sign --ks out/test.jks --ks-pass pass:android --out Findik.apk out/aligned.apk
apksigner verify --verbose Findik.apk
aapt dump badging Findik.apk | head -12
