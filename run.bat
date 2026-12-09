@echo off
REM Windows launcher for the Aurora MP3 player.
REM
REM Layout:
REM   src\Mp3Player.java      source
REM   lib\jlayer-1.0.1.jar    MP3 decoder library
REM   songs\*.mp3             the playlist
REM   build\                  compiled .class files (created here)
REM
REM On Windows, classpath entries are joined with ";".
cd /d "%~dp0"                 REM run from the project root so songs\ resolves

if not exist build mkdir build
echo Compiling...
javac -cp "lib\jlayer-1.0.1.jar" -d build src\Mp3Player.java
if errorlevel 1 exit /b 1

echo Starting player...
java -cp "build;lib\jlayer-1.0.1.jar" Mp3Player
