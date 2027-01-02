param($sdk,$api,$key)
$ErrorActionPreference="Stop"
$bt="$sdk/build-tools/37.0.0"
$jar="$sdk/platforms/android-35/android.jar"
function Test-BuildStep { if($LASTEXITCODE){throw "Build failed $LASTEXITCODE"} }
New-Item -ItemType Directory bin,dex,outputs -Force | Out-Null
if(!(Test-Path dex/lib/arm64-v8a/libsherpa-onnx-jni.so) -or !(Test-Path dex/lib/arm64-v8a/libonnxruntime.so)){throw "Missing wake libraries"}
javac --release 8 -encoding UTF-8 -cp "$jar;$api;classes.jar;kotlin.jar" -d bin src/GestureSync.java src/TapBridge.java src/Links.java src/Tap.java src/ListenMode.java src/SoftCue.java src/Journal.java src/Report.java src/Events.java src/Main.java src/Entry.java src/Listen.java src/Reply.java src/Answer.java src/PageText.java src/AlarmHook.java src/AlarmReply.java src/AlarmCheck.java
Test-BuildStep
$files=(Get-ChildItem bin -Recurse -Filter *.class).FullName
java -cp "$bt/lib/d8.jar" com.android.tools.r8.D8 --lib $jar --classpath $api --min-api 31 --output dex $files classes.jar kotlin.jar
Test-BuildStep
& "$bt/aapt.exe" package -f -M src/AndroidManifest.xml -A src/assets -I $jar -F raw.apk dex
Test-BuildStep
& "$bt/zipalign.exe" -f 4 raw.apk aligned.apk
Test-BuildStep
& "$bt/apksigner.bat" sign --ks $key --ks-pass env:FREECLIP_PASS --out outputs/FreeClip-0.11.5.apk aligned.apk
Test-BuildStep
& "$bt/apksigner.bat" verify outputs/FreeClip-0.11.5.apk
Test-BuildStep
