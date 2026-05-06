$ErrorActionPreference = "Stop"

$project = Split-Path -Parent $MyInvocation.MyCommand.Path
$sdk = "D:\apps\android-sdk"
$buildTools = Join-Path $sdk "build-tools\35.0.0"
$androidJar = Join-Path $sdk "platforms\android-35\android.jar"
$manual = Join-Path $project "app\build\manual"
$outDir = Join-Path $project "app\build\outputs\apk\debug"
$apk = Join-Path $outDir "forest-checklist-debug.apk"

if (!(Test-Path $androidJar)) {
    throw "Android platform jar not found: $androidJar"
}

New-Item -ItemType Directory -Force `
    "$manual\compiled", "$manual\gen", "$manual\classes", "$manual\dex", $outDir | Out-Null

& "$buildTools\aapt2.exe" compile --dir "$project\app\src\main\res" -o "$manual\compiled\resources.zip"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& "$buildTools\aapt2.exe" link `
    -o "$manual\unsigned.apk" `
    -I $androidJar `
    --manifest "$project\app\src\main\AndroidManifest.xml" `
    --java "$manual\gen" `
    "$manual\compiled\resources.zip" `
    --auto-add-overlay
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$sources = Get-ChildItem -Path "$manual\gen", "$project\app\src\main\java" -Recurse -Filter *.java |
    ForEach-Object { $_.FullName }
& javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $androidJar -d "$manual\classes" $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$classes = Get-ChildItem -Path "$manual\classes" -Recurse -Filter *.class | ForEach-Object { $_.FullName }
& "$buildTools\d8.bat" --lib $androidJar --output "$manual\dex" $classes
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Copy-Item "$manual\unsigned.apk" "$manual\unsigned-with-dex.apk" -Force
Push-Location "$manual\dex"
& jar uf "..\unsigned-with-dex.apk" classes.dex
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Pop-Location

& "$buildTools\zipalign.exe" -f -p 4 "$manual\unsigned-with-dex.apk" "$manual\unsigned-aligned.apk"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$key = Join-Path $manual "debug.keystore"
if (!(Test-Path $key)) {
    & keytool -genkeypair -v `
        -keystore $key `
        -storepass android `
        -keypass android `
        -alias androiddebugkey `
        -keyalg RSA `
        -keysize 2048 `
        -validity 10000 `
        -dname "CN=Android Debug,O=Android,C=US"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

& "$buildTools\apksigner.bat" sign `
    --ks $key `
    --ks-pass pass:android `
    --key-pass pass:android `
    --out $apk `
    "$manual\unsigned-aligned.apk"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& "$buildTools\apksigner.bat" verify --verbose $apk
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Built $apk"
