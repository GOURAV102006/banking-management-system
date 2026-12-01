@echo off
cd /d "%~dp0"
java -cp "app.jar;lib/*" bms.Main
pause
