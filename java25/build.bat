@echo off
rem Needs a Java 25 JDK. Set JAVA_HOME to it, or have javac 25 on your PATH.
cd /d "%~dp0"
set "J="
if defined JAVA_HOME set "J=%JAVA_HOME%\bin\"
if not exist out mkdir out
"%J%javac" -nowarn -XDignore.symbol.file -d out src\com\openclient\nofreeze\*.java src\javax\annotation\*.java || exit /b 1
"%J%jar" cfm openclient-java25.jar manifest.txt -C out . || exit /b 1
echo Done: openclient-java25.jar
