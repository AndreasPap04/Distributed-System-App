@echo off
cd /d "%~dp0"

echo Cleaning output...
rmdir /s /q out

echo Compiling Java sources...
javac -d out ^
efood/model/*.java ^
efood/util/*.java ^
efood/*.java ^
efood/master/*.java ^
efood/worker/*.java ^
efood/client/*.java ^
efood/manager/*.java ^
efood/reduce/*.java


echo Done!
pause
