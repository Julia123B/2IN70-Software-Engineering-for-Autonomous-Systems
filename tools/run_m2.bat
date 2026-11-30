@echo off
rem Compile and run AvpM2 against the Rhapsody that is currently open.
rem Usage: run_m2.bat [context] [requirements] [usecases]   (no argument = context + requirements)
set R=C:\Program Files (x86)\IBM\Rhapsody\9.0
set JAPI=%R%\Share\JavaAPI
cd /d "%~dp0"
if not exist out mkdir out
"%R%\jdk\bin\javac" -encoding UTF-8 -cp "%JAPI%\rhapsody.jar" -d out AvpM2.java || goto :eof
"%R%\jdk\bin\java" -Djava.library.path="%JAPI%" -cp "out;%JAPI%\rhapsody.jar" AvpM2 %*
pause
