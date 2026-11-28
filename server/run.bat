@echo off
setlocal
cd /d "%~dp0"
set "JAVA=java"
if exist "%JAVA_HOME%\bin\java.exe" set "JAVA=%JAVA_HOME%\bin\java.exe"
"%JAVA%" -m jdk.compiler/com.sun.tools.javac.Main --release 17 -version >nul 2>&1
if errorlevel 1 (
    echo JDK 17 or newer required. Install a JDK ^(not just a JRE^) and set JAVA_HOME or add java to PATH.
    if "%~1"=="" pause
    exit /b 1
)
if not exist out mkdir out
(
    for %%F in (*.java) do echo "%%F"
) > "out\sources.txt"
"%JAVA%" -m jdk.compiler/com.sun.tools.javac.Main --release 17 -encoding UTF-8 -d out @out/sources.txt
if errorlevel 1 (
    if "%~1"=="" pause
    exit /b 1
)
"%JAVA%" -cp out LocalServer %*
if errorlevel 1 (
    if "%~1"=="" pause
    exit /b 1
)
