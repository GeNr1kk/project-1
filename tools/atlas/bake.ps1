# Rebuild the static snapshot in an isolated, player-free Minecraft 1.21.1 server.
param([string]$BakeFolder = "atlas-production")
$ErrorActionPreference = "Stop"
if ($BakeFolder -notmatch '^[a-zA-Z0-9_-]+$') { throw 'Use a single build directory name' }
Set-Location (Resolve-Path "$PSScriptRoot/../..")
$targetDir = ".lab/$BakeFolder"
if (Test-Path "$targetDir/master") { throw 'Choose a new bake folder to avoid touching an existing world' }
if (Test-Path 'build/atlas') { throw 'Move the previous build/atlas aside before creating a new release' }
. ./tools/build-local.ps1 -WithoutAtlas
New-Item -Type Directory -Force "$targetDir/mods", "$targetDir/classes" | Out-Null
Compile-Sources 'tools/atlas' "$targetDir/classes" "$out;$classpath"
& "$Jdk/bin/jar.exe" --create --file "$targetDir/mods/atlas-baker.jar" -C "$targetDir/classes" . -C tools/atlas/resources .
if ($LASTEXITCODE) { throw 'Could not build the atlas baking tool' }
Copy-Item build/libs/middle-earth-marches-0.10.0-pilot.12.jar,.lab/mods/lotr-Release.jar,.lab/mods/millenaire-9.1.1.jar "$targetDir/mods/"
Copy-Item .lab/eula.txt "$targetDir/eula.txt"
@("level-seed=817933","server-ip=127.0.0.1","server-port=0","view-distance=3","simulation-distance=3") | Set-Content "$targetDir/server.properties"
(Get-Content .lab/libraries/net/neoforged/neoforge/21.1.250/win_args.txt -Raw).Replace("libraries/","../libraries/").Replace("Directory=libraries","Directory=../libraries") | Set-Content "$targetDir/args.txt" -Encoding ascii
python tools/atlas/snapshot.py plan .lab/mods/lotr-Release.jar tools/atlas/waypoints.json src/main/resources/marches/atlas.tsv $targetDir
if ($LASTEXITCODE) { throw 'City planning failed' }
Copy-Item "$targetDir/city-work.txt" "$targetDir/full-plan.txt"
python tools/atlas/run_batches.py $targetDir master "$targetDir/full-plan.txt" "$Jdk/bin/java.exe" args.txt
if ($LASTEXITCODE) { throw 'City baking failed. See atlas-resume logs.' }
& ./tools/atlas/restore.ps1 -ServerDir $targetDir -Java "$Jdk/bin/java.exe"
python tools/atlas/snapshot.py freeze "$targetDir/master" "$targetDir/city-plan.json" build/atlas/marches/atlas
if ($LASTEXITCODE) { throw 'Incomplete city snapshot' }
& ./tools/build-local.ps1
python tools/package_profile.py
if ($LASTEXITCODE) { throw 'CurseForge profile packaging failed' }
