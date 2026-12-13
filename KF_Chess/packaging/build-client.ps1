# Builds the downloadable game client: a folder with KF_Chess.exe and its own bundled Java,
# zipped into target\dist\KF_Chess-windows.zip. Friends unzip it and double-click KF_Chess.exe.
#
# Usage (from the project folder):   powershell -ExecutionPolicy Bypass -File packaging\build-client.ps1
$ErrorActionPreference = "Stop"

$projectDir = Split-Path -Parent $PSScriptRoot
$jdkBin     = "C:\Program Files\Java\jdk-22\bin"
$mvn        = "C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2025.2.6.2\plugins\maven\lib\maven3\bin\mvn.cmd"
$appVersion = "1.0.3"

$work    = Join-Path $projectDir "target\client"
$libDir  = Join-Path $work "lib"
$distDir = Join-Path $projectDir "target\dist"
$zipPath = Join-Path $distDir "KF_Chess-windows.zip"

Set-Location $projectDir
if (Test-Path $work)    { Remove-Item -Recurse -Force $work }
if (Test-Path $distDir) { Remove-Item -Recurse -Force $distDir }
New-Item -ItemType Directory -Force $libDir, $distDir | Out-Null

Write-Host "1/4 Compiling and collecting libraries..."
& $mvn -q -DskipTests compile dependency:copy-dependencies -DincludeScope=runtime "-DoutputDirectory=$libDir"
if ($LASTEXITCODE -ne 0) { throw "Maven build failed" }

Write-Host "2/4 Creating the game jar..."
& "$jdkBin\jar.exe" --create --file "$libDir\kfchess-client.jar" -C target\classes .
if ($LASTEXITCODE -ne 0) { throw "jar failed" }

Write-Host "3/4 Building KF_Chess.exe with a bundled Java runtime..."
# Java modules the client needs (UI, sound, WebSocket, TLS, settings, logging).
$modules = "java.base,java.desktop,java.net.http,java.logging,java.prefs,java.sql,java.naming,java.management,java.xml,jdk.crypto.ec,jdk.crypto.mscapi,jdk.unsupported,jdk.charsets"
& "$jdkBin\jpackage.exe" `
    --type app-image `
    --name KF_Chess `
    --app-version $appVersion `
    --input $libDir `
    --main-jar kfchess-client.jar `
    --main-class org.example.app.MainGUI `
    --add-modules $modules `
    --java-options "-Djavax.net.ssl.trustStoreType=Windows-ROOT" `
    --dest $work
if ($LASTEXITCODE -ne 0) { throw "jpackage failed" }

Write-Host "4/4 Zipping..."
Compress-Archive -Path (Join-Path $work "KF_Chess") -DestinationPath $zipPath
$sizeMb = [Math]::Round((Get-Item $zipPath).Length / 1MB, 1)
Write-Host "Done: $zipPath ($sizeMb MB)"
