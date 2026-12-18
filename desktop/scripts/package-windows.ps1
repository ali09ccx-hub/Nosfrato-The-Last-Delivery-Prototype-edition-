$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$DesktopDir = Split-Path -Parent $ScriptDir
$RootDir = Split-Path -Parent $DesktopDir

Set-Location $RootDir

if (Test-Path ".\gradlew.bat") {
    & .\gradlew.bat -p desktop installDist
} elseif (Get-Command gradle -ErrorAction SilentlyContinue) {
    & gradle -p desktop installDist
} elseif (Test-Path "gradle\wrapper\gradle-wrapper.jar") {
    & java -cp "gradle\wrapper\gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain -p desktop installDist
} else {
    throw "No Gradle runner found (checked .\gradlew.bat, 'gradle' on PATH, and gradle\wrapper\gradle-wrapper.jar)."
}
if ($LASTEXITCODE -ne 0) {
    throw "Gradle installDist failed with exit code $LASTEXITCODE"
}

$InstallRoot = Join-Path $DesktopDir "build\install"
$DistLibDir = Get-ChildItem -Path $InstallRoot -Directory -ErrorAction SilentlyContinue |
    ForEach-Object { Join-Path $_.FullName "lib" } |
    Where-Object { Test-Path $_ } |
    Select-Object -First 1

if (-not $DistLibDir -or -not (Test-Path $DistLibDir)) {
    throw "Could not find installed desktop lib directory under $InstallRoot"
}

$MainJarFile = Get-ChildItem -Path $DistLibDir -Filter "NosferatoDesktop*.jar" -File | Select-Object -First 1
if (-not $MainJarFile) {
    $MainJarFile = Get-ChildItem -Path $DistLibDir -Filter "*.jar" -File | Select-Object -First 1
}
if (-not $MainJarFile -or -not (Test-Path $MainJarFile.FullName)) {
    throw "Could not find packaged main JAR inside $DistLibDir"
}

$OutDir = Join-Path $DesktopDir "build\dist-windows"
if (Test-Path $OutDir) {
    Remove-Item -Recurse -Force $OutDir
}
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

Write-Host "Packaging Windows app from $DistLibDir (main JAR: $($MainJarFile.Name))..."
jpackage `
  --type app-image `
  --name "NosferatoLastDelivery" `
  --app-version "2.0.0" `
  --input $DistLibDir `
  --main-jar $MainJarFile.Name `
  --main-class "com.nosferato.desktop.NosferatoDesktopMain" `
  --dest $OutDir
if ($LASTEXITCODE -ne 0) {
    throw "jpackage failed with exit code $LASTEXITCODE"
}

$AppDir = Join-Path $OutDir "NosferatoLastDelivery"
$ExeFile = Join-Path $AppDir "NosferatoLastDelivery.exe"
if (-not (Test-Path $ExeFile)) {
    throw "Expected Windows executable missing: $ExeFile"
}

$ZipPath = Join-Path $OutDir "Nosferato-Last-Delivery-Windows.zip"
Compress-Archive -Path $AppDir -DestinationPath $ZipPath -Force
if (-not (Test-Path $ZipPath) -or ((Get-Item $ZipPath).Length -lt 1024)) {
    throw "Expected non-empty Windows archive missing: $ZipPath"
}

Write-Host "Windows export ready: $ZipPath ($((Get-Item $ZipPath).Length) bytes)"
