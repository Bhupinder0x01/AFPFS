@echo off
cd /d "%~dp0"
if not exist bin mkdir bin
if not exist lib mkdir lib
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -d bin @sources.txt
del sources.txt
echo Compiled into bin\
if not exist lib\mysql-connector-j-8.4.0.jar (
  echo Download mysql-connector-j-8.4.0.jar from https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/8.4.0/ and put it in lib\
)
