$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$DesktopDir = Split-Path -Parent $ScriptDir
$RootDir = Split-Path -Parent $DesktopDir

Set-Location $RootDir
& .\gradlew.bat -p desktop installDist

$DistLib = Join-Path $DesktopDir "build\install\desktop\lib"
$OutDir = Join-Path $DesktopDir "build\dist-windows"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

jpackage `
  --type app-image `
  --name "NosferatoLastDelivery" `
  --app-version "2.0.0" `
  --input $DistLib `
  --main-jar "desktop-2.0.0.jar" `
  --main-class "com.nosferato.desktop.NosferatoDesktopMain" `
  --dest $OutDir

Compress-Archive -Path (Join-Path $OutDir "NosferatoLastDelivery") -DestinationPath (Join-Path $OutDir "Nosferato-Last-Delivery-Windows.zip") -Force
Write-Host "Windows export ready in $OutDir"
