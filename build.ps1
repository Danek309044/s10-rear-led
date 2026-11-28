$ErrorActionPreference = "Stop"
$env:JAVA_HOME = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { "C:\Program Files\Android\Android Studio\jbr" }
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

$proj = $PSScriptRoot
$build = "$proj\build"
$bt = "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.1.0"
$androidJar = "$env:LOCALAPPDATA\Android\Sdk\platforms\android-34\android.jar"
$jdk = "$env:JAVA_HOME\bin"

New-Item -ItemType Directory -Force -Path "$build\res_compiled", "$build\gen", "$build\classes", "$build\dex" | Out-Null
Remove-Item -Recurse -Force "$build\classes\*", "$build\dex\*", "$build\res_compiled\*", "$build\gen\*" -ErrorAction SilentlyContinue

& "$bt\aapt2.exe" compile --dir "$proj\res" -o "$build\res_compiled\res.zip"
& "$bt\aapt2.exe" link -o "$build\unsigned.apk" -I $androidJar --manifest "$proj\AndroidManifest.xml" "$build\res_compiled\res.zip" --java "$build\gen" --min-sdk-version 28 --target-sdk-version 34

$javaFiles = @(Get-ChildItem "$proj\src" -Recurse -Filter "*.java" | Select-Object -ExpandProperty FullName) +
             @(Get-ChildItem "$build\gen" -Recurse -Filter "*.java" | Select-Object -ExpandProperty FullName)
& "$jdk\javac.exe" -source 8 -target 8 -classpath $androidJar -d "$build\classes" $javaFiles
& "$bt\d8.bat" --lib $androidJar --min-api 28 --output "$build\dex" (Get-ChildItem "$build\classes" -Recurse -Filter "*.class" | Select-Object -ExpandProperty FullName)

Push-Location "$build\dex"
& "$jdk\jar.exe" uf "$build\unsigned.apk" classes.dex
Pop-Location

& "$bt\zipalign.exe" -f -p 4 "$build\unsigned.apk" "$build\aligned.apk"

$ks = "$build\debug.keystore"
if (-not (Test-Path $ks)) {
  & "$jdk\keytool.exe" -genkey -v -keystore $ks -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=S10RearLED,O=Dev,C=US" 2>&1 | Out-Null
}
& "$bt\apksigner.bat" sign --ks $ks --ks-pass pass:android --key-pass pass:android --out "$build\s10-rear-led.apk" "$build\aligned.apk"
Write-Host "Built: $build\s10-rear-led.apk"
