@echo off
setlocal
cd /d "%~dp0"
set "HERE=%~dp0"
title Building OpenClient

echo ==========================================
echo   Building OpenClient 3.0 (Minecraft 1.8.9)
echo   The first time can take 10 to 20 minutes.
echo   Just leave this window open.
echo ==========================================
echo.

rem ---------- find Java 17 and Gradle ----------
set "TOOLS=%HERE%.buildtools"
if exist "%TOOLS%\jdk\bin\javac.exe" goto havetools
if not exist "%TOOLS%" mkdir "%TOOLS%"
echo Step 1: downloading Java...
powershell -NoProfile -Command "[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; $ProgressPreference='SilentlyContinue'; Invoke-WebRequest -UseBasicParsing 'https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse' -OutFile '%TOOLS%\jdk.zip'"
if errorlevel 1 goto fail
powershell -NoProfile -Command "Expand-Archive -Force '%TOOLS%\jdk.zip' '%TOOLS%\jdk_tmp'"
if errorlevel 1 goto fail
for /d %%D in ("%TOOLS%\jdk_tmp\*") do move "%%D" "%TOOLS%\jdk" >nul
rd /s /q "%TOOLS%\jdk_tmp"
del "%TOOLS%\jdk.zip"
:havetools
if exist "%TOOLS%\gradle-7.6.4\bin\gradle.bat" goto havegradle
echo Step 2: downloading Gradle...
powershell -NoProfile -Command "[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; $ProgressPreference='SilentlyContinue'; Invoke-WebRequest -UseBasicParsing 'https://services.gradle.org/distributions/gradle-7.6.4-bin.zip' -OutFile '%TOOLS%\gradle.zip'"
if errorlevel 1 goto fail
powershell -NoProfile -Command "Expand-Archive -Force '%TOOLS%\gradle.zip' '%TOOLS%'"
if errorlevel 1 goto fail
del "%TOOLS%\gradle.zip"
:havegradle

set "JAVA_HOME=%TOOLS%\jdk"
set "PATH=%JAVA_HOME%\bin;%PATH%"

echo Step 3: building the mod. This is the long part...
call "%TOOLS%\gradle-7.6.4\bin\gradle.bat" build --no-daemon
if errorlevel 1 goto fail

if not exist "%HERE%build\libs\openclient-3.0.jar" goto nojar
copy /Y "%HERE%build\libs\openclient-3.0.jar" "%HERE%openclient-3.0.jar" >nul

echo.
echo ==========================================
echo   DONE! Your mod file is:
echo   %HERE%openclient-3.0.jar
echo   Put it in your instance's mods folder.
echo ==========================================
explorer /select,"%HERE%openclient-3.0.jar"
pause
exit /b 0

:nojar
echo The build finished but the mod file was not where I expected.
echo Look inside build\libs and tell me what files are there.
pause
exit /b 1

:fail
echo.
echo Something went wrong. Copy ALL the text in this window and send it to me.
pause
exit /b 1
