@REM Maven Wrapper for Windows
@echo off
setlocal

set "JAVA_HOME=C:\Program Files\Amazon Corretto\jdk21.0.9_10"
set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"

set "WDIR=%~dp0"
set "WRAPPER_JAR=%WDIR%.mvn\wrapper\maven-wrapper.jar"

if not exist "%WRAPPER_JAR%" (
    echo Downloading Maven Wrapper...
    powershell -Command "(New-Object Net.WebClient).DownloadFile('https://repo.maven.apache.org/maven2/org/apache/maven/wrapper/maven-wrapper/3.2.0/maven-wrapper-3.2.0.jar', '%WRAPPER_JAR%')"
)

"%JAVA_EXE%" ^
  -Dmaven.multiModuleProjectDirectory="%WDIR%" ^
  -classpath "%WRAPPER_JAR%" ^
  org.apache.maven.wrapper.MavenWrapperMain %*
