@echo off
setlocal
cd /d "%~dp0"
title BitTorrent Client Launcher

echo ==========================================
echo   BitTorrent Client - One-Click Start
echo ==========================================

:: 1. Environment Check
echo [1/3] Checking Java environment...
java -version >nul 2>&1
if errorlevel 1 goto NoJava

javac -version >nul 2>&1
if errorlevel 1 goto NoJavac

:: 2. Build
echo [2/3] Compiling source code...
if exist bin rd /s /q bin
mkdir bin

javac -d bin src\main\java\com\bittorrent\util\*.java src\main\java\com\bittorrent\torrent\*.java src\main\java\com\bittorrent\piece\*.java src\main\java\com\bittorrent\io\*.java src\main\java\com\bittorrent\peer\*.java src\main\java\com\bittorrent\state\*.java src\main\java\com\bittorrent\ui\*.java src\main\java\com\bittorrent\tracker\*.java src\main\java\com\bittorrent\client\Client.java src\main\java\com\bittorrent\Main.java
if errorlevel 1 goto CompileError

:: 3. Run
echo [3/3] Starting Graphical Interface...
java -cp bin com.bittorrent.Main %*
if errorlevel 1 goto RunError

goto End

:NoJava
echo [ERROR] Java not found. Please install JDK 17 or higher.
pause
exit /b 1

:NoJavac
echo [ERROR] JDK (javac) not found. You have JRE but need JDK.
pause
exit /b 1

:CompileError
echo.
echo [ERROR] Compilation failed.
pause
exit /b 1

:RunError
echo.
echo [INFO] Application exited with error.
pause
exit /b 1

:End
echo.
echo ==========================================
echo   Process finished.
echo ==========================================
pause
