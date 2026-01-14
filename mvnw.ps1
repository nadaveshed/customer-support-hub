#!/usr/bin/env pwsh
# Maven Wrapper PowerShell Script

$JAVA_HOME = "C:\Program Files\Amazon Corretto\jdk21.0.9_10"
$JAVA_EXE = "$JAVA_HOME\bin\java.exe"

$WRAPPER_JAR = "$PSScriptRoot\.mvn\wrapper\maven-wrapper.jar"
$WRAPPER_PROPS = "$PSScriptRoot\.mvn\wrapper\maven-wrapper.properties"

# Download wrapper JAR if missing
if (-not (Test-Path $WRAPPER_JAR)) {
    Write-Host "Downloading Maven Wrapper..."
    $null = New-Item -ItemType Directory -Path "$PSScriptRoot\.mvn\wrapper" -Force
    Invoke-WebRequest -Uri "https://repo.maven.apache.org/maven2/org/apache/maven/wrapper/maven-wrapper/3.2.0/maven-wrapper-3.2.0.jar" -OutFile $WRAPPER_JAR
}

# Run Maven Wrapper
& $JAVA_EXE `
    "-Dmaven.multiModuleProjectDirectory=$PSScriptRoot" `
    -classpath $WRAPPER_JAR `
    org.apache.maven.wrapper.MavenWrapperMain @args
