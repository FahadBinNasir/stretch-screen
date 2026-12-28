$ErrorActionPreference='Stop'
$bt="$env:ANDROID_HOME/build-tools/35.0.0"
foreach($variant in 'debug','release'){
    $apk=if($variant -eq 'debug'){'app/build/outputs/apk/debug/app-debug.apk'}else{'app/build/outputs/apk/release/app-release-unsigned.apk'}
    $info=(& "$bt/aapt.exe" dump badging $apk) -join "`n"
    foreach($expected in "package: name='io.fahad.stretch'", "sdkVersion:'26'", "targetSdkVersion:'35'", "launchable-activity: name='io.fahad.stretch.MainActivity'",'android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION','android.permission.RECORD_AUDIO','moe.shizuku.manager.permission.API_V23'){
        if(!$info.Contains($expected)){throw "Missing $expected"}
    }
    if($info.Contains('application-debuggable') -ne ($variant -eq 'debug')){throw 'debug flag'}
    if($info.Contains("android.permission.INTERNET")){throw 'Unexpected network permission'}
    & "$bt/zipalign.exe" -c 4 $apk
    if($LASTEXITCODE){throw 'alignment'}
    if($variant -eq 'debug'){
        & "$bt/apksigner.bat" verify $apk
        if($LASTEXITCODE){throw 'signature'}
    }
    [xml]$lint=Get-Content "app/build/reports/lint-results-$variant.xml" -Raw
    if($lint.issues.issue.severity -match 'Error|Fatal'){throw 'Lint errors'}
    Write-Output "$variant package passed. Lint findings $($lint.issues.issue.Count)"
}
