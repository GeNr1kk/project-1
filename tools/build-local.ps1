param(
    [string]$ServerDir = '.lab',
    [string]$Jdk = $env:JAVA_HOME,
    [switch]$Modules,
    [switch]$ExtendedModules,
    [switch]$WithoutAtlas
)
$ErrorActionPreference = 'Stop'
if (!$Jdk) { $Jdk = Join-Path $env:APPDATA '.minecraft/runtime/java-runtime-delta/windows/java-runtime-delta' }
$project = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $project
$libraries = Join-Path (Resolve-Path -LiteralPath $ServerDir) 'libraries'
$neo = Join-Path $libraries 'net/neoforged/neoforge/21.1.250'
$game = Join-Path $libraries 'net/minecraft/server/1.21.1-20240808.144430'
$jars = @("$neo/neoforge-21.1.250-server.jar", "$game/server-1.21.1-20240808.144430-srg.jar", "$neo/neoforge-21.1.250-universal.jar")
$jars += @(Get-ChildItem -LiteralPath $libraries -Filter '*.jar' -Recurse | Where-Object { $_.FullName -notmatch '[\\/]net[\\/]minecraft[\\/]server[\\/]' } | ForEach-Object FullName)
$client = Join-Path $env:APPDATA '.minecraft/libraries/net/minecraft/client/1.21.1/client-1.21.1-official.jar'
if (!(Test-Path $client)) { throw 'Install the Minecraft 1.21.1 NeoForge client for the origin screen.' }
$jars += $client
$mill = Join-Path $ServerDir 'mods/millenaire-9.1.1.jar'
if (!(Test-Path $mill)) { throw 'Place Millenaire 9.1.1 in the test server mods directory for compilation.' }
$lotr = Join-Path $ServerDir 'mods/lotr-Release.jar'
$classpath = ($jars + (Resolve-Path $mill).Path + (Resolve-Path $lotr).Path) -join [IO.Path]::PathSeparator
if ($Modules -or $ExtendedModules) {
    $moduleRoot='build/lotr-modules'
    $flags=@()
    if($ExtendedModules){$moduleRoot='build/lotr-extended';$flags=@('--extended')}
    $ErrorActionPreference='Stop'
    $bin="$Jdk/bin"
    python -X utf8 tools/modules/split.py prepare $classpath @flags
    if($LASTEXITCODE){throw 'Preparation failed'}
    & "$bin/javac.exe" "@$moduleRoot/compiler.args" *> $moduleRoot/compiler.log
    if($LASTEXITCODE){Get-Content $moduleRoot/compiler.log -Head 36;throw 'Compilation failed'}
    python -X utf8 tools/modules/split.py pack @flags
    if($LASTEXITCODE){throw 'Packaging failed'}
    $pathsJar = (Get-ChildItem $moduleRoot/jars/0.20.2-alpha.1/LOTR-Paths-of-Heroes-*.jar | Sort-Object LastWriteTime -Descending | Select-Object -First 1).FullName
    & "$bin/java.exe" -cp $pathsJar tools/modules/PathsTest.java
    if($LASTEXITCODE){throw 'Standalone Paths test failed'}
    return
}
# Isolate each compilation so renamed or removed classes never enter the next JAR.
$out = Join-Path 'build/classes-local' ([Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Force $out,build/libs | Out-Null
function Compile-Sources($src, $dest, $cp) {
    $files = @(Get-ChildItem -Path $src -Recurse -Filter '*.java' | ForEach-Object { '"' + $_.FullName.Replace('\','/') + '"' })
    $params = @('--release','21','-encoding','UTF-8','-proc:none','-d',$dest,'-classpath',('"' + $cp.Replace('\','/') + '"')) + $files
    # JDK argument files use the system locale on Windows; use relative paths for project sources.
    $params | ForEach-Object { $_.Replace(($project.Replace('\','/')+'/'),'') } | Set-Content -Encoding utf8NoBOM build/javac.args
    & "$Jdk/bin/javac.exe" '@build/javac.args'
    if ($LASTEXITCODE) { throw 'Java compilation failed' }
}
Compile-Sources 'src/main/java' $out $classpath
& "$Jdk/bin/jar.exe" --create --file build/libs/middle-earth-marches-0.20.2-alpha.1.jar -C $out . -C src/main/resources .
if ($LASTEXITCODE) { throw 'JAR packaging failed' }
if (!$WithoutAtlas -and (Test-Path 'build/atlas/marches/atlas/manifest.tsv')) {
    & "$Jdk/bin/jar.exe" --update --file build/libs/middle-earth-marches-0.20.2-alpha.1.jar -C build/atlas marches
    if ($LASTEXITCODE) { throw 'City snapshot packaging failed' }
}
if (Test-Path 'src/test/java/ru/middleearth/marches/EconomyTest.java') {
    New-Item -Type Directory -Force build/tests | Out-Null
    Compile-Sources 'src/test/java' 'build/tests' "$out;$classpath"
    $gson = (Get-ChildItem -Path "$libraries/com/google/code/gson/gson/*/gson-*.jar" | Select-Object -First 1).FullName
    & "$Jdk/bin/java.exe" -ea -cp "build/tests;$out;$gson;src/main/resources" ru.middleearth.marches.EconomyTest
    if ($LASTEXITCODE) { throw 'Economy regression failed' }
    $poseArgs = @('-ea','-cp',('"build/tests;' + $out + ';' + $classpath + ';src/main/resources"'),'ru.middleearth.marches.SpiritPoseTest')
    $poseArgs | ForEach-Object { $_.Replace('\','/').Replace(($project.Replace('\','/')+'/'),'') } | Set-Content -Encoding utf8NoBOM build/pose.args
    & "$Jdk/bin/java.exe" '@build/pose.args'
    if ($LASTEXITCODE) { throw 'Spirit pose regression failed' }
}
