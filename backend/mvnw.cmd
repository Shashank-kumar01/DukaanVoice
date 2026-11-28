@REM ----------------------------------------------------------------------------
@REM DukaanVoice Maven Wrapper Script for Windows
@REM ----------------------------------------------------------------------------
@echo off
setlocal

set "MVN_EXEC=mvn.cmd"
where %MVN_EXEC% >nul 2>&1
if %ERRORLEVEL% EQU 0 (
    %MVN_EXEC% %*
    exit /b %ERRORLEVEL%
)

if exist "C:\Users\Acer\.m2\wrapper\dists\apache-maven-3.10.0-bin\39q0qgmngdu329psje7bjgne79\apache-maven-3.10.0\bin\mvn.cmd" (
    "C:\Users\Acer\.m2\wrapper\dists\apache-maven-3.10.0-bin\39q0qgmngdu329psje7bjgne79\apache-maven-3.10.0\bin\mvn.cmd" %*
    exit /b %ERRORLEVEL%
)

if exist "%M2_HOME%\bin\mvn.cmd" (
    "%M2_HOME%\bin\mvn.cmd" %*
    exit /b %ERRORLEVEL%
)

if exist "%MAVEN_HOME%\bin\mvn.cmd" (
    "%MAVEN_HOME%\bin\mvn.cmd" %*
    exit /b %ERRORLEVEL%
)

echo ERROR: Maven executable not found in PATH or standard wrapper directory.
exit /b 1
