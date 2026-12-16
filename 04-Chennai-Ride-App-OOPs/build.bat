@echo off
if not exist out mkdir out
dir /s /b src\*.java > sources.txt
javac --release 17 -d out @sources.txt || exit /b 1
java -cp out com.ridehailing.check.SelfCheck || exit /b 1
java -cp out com.ridehailing.app.ChennaiRideApp || exit /b 1
