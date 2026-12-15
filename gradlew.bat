@rem Gradle startup script for Windows (с fallback на системный gradle)
@if "%DEBUG%"=="" @echo off
set APP_HOME=%~dp0
set JAR_PATH=%APP_HOME%gradle\wrapper\gradle-wrapper.jar

if exist "%JAR_PATH%" (
    java %GRADLE_OPTS% -classpath "%JAR_PATH%" org.gradle.wrapper.GradleWrapperMain %*
    exit /b %ERRORLEVEL%
)

where gradle >nul 2>nul
if %ERRORLEVEL% EQU 0 (
    gradle %*
    exit /b %ERRORLEVEL%
)

echo ERROR: gradle-wrapper.jar not found and system 'gradle' is not installed. 1>&2
echo Install Gradle 8.10.2 or run 'gradle wrapper --gradle-version 8.10.2' once with internet access. 1>&2
exit /b 1
