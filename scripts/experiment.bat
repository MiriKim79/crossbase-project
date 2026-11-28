@echo off
setlocal
rem Compile server/*.java + qa/Bench.java + scripts/*.java into scripts/out, then run Experiment from the repository root.
cd /d "%~dp0.."
set "JAVA=java"
if exist "%JAVA_HOME%\bin\java.exe" set "JAVA=%JAVA_HOME%\bin\java.exe"
"%JAVA%" -m jdk.compiler/com.sun.tools.javac.Main --release 17 -version >nul 2>&1
if errorlevel 1 (
    echo JDK 17 or newer required. Install a JDK ^(not just a JRE^) and set JAVA_HOME or add java to PATH.
    exit /b 1
)
if not exist scripts\out mkdir scripts\out
"%JAVA%" -m jdk.compiler/com.sun.tools.javac.Main --release 17 -encoding UTF-8 -d scripts\out server\*.java qa\Bench.java scripts\*.java
if errorlevel 1 exit /b 1
"%JAVA%" -cp scripts\out Experiment %*
exit /b %errorlevel%
