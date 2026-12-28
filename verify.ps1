$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $classes='app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes'
    $cp="$classes;$env:ANDROID_HOME/platforms/android-35/android.jar"
    if (!(Test-Path "$classes/io/fahad/stretch/Games.class")) {throw 'Run gradlew.bat :app:assembleDebug first'}
    $sources=Get-ChildItem tests -Filter '*Test.java' -Recurse
    javac -encoding UTF-8 -d build/verification -cp $cp $sources.FullName
    if ($LASTEXITCODE) {throw 'Test compilation failed'}
    foreach($file in $sources) {
        java -ea -cp "build/verification;$cp" "io.fahad.stretch.$($file.BaseName)"
        if ($LASTEXITCODE) {throw $file.Name}
        Write-Output "$($file.BaseName) passed"
    }
} finally {Pop-Location}
