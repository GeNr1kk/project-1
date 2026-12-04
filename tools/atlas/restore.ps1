param(
    [Parameter(Mandatory)][string]$ServerDir,
    [Parameter(Mandatory)][string]$Java,
    [string]$World = 'master'
)
$ErrorActionPreference = 'Stop'
$sourceJar = '.lab/mods/lotr-Release.jar'
$fixList = "$ServerDir/city-fixes.txt"
$report = "$ServerDir/minas-architecture.json"
python tools/atlas/minas.py "$ServerDir/$World" $sourceJar $fixList $report
if ($LASTEXITCODE) { throw 'Could not read the Minas Tirith blueprint' }
if ((Get-Item $fixList).Length) {
    python tools/atlas/ridge.py "$ServerDir/$World" $sourceJar $fixList "$ServerDir/city-foundations.txt"
    if ($LASTEXITCODE) { throw 'Could not restore the original support beneath city buildings' }
    Push-Location $ServerDir
    try {
        @('restorecityblocks', 'stop') | & $Java -Xms512M -Xmx5G '@args.txt' --world $World nogui *> restore.log
        if ($LASTEXITCODE -or !(Select-String -Quiet -Path restore.log -Pattern 'CITY_BLOCKS_RESTORED')) {
            throw 'City restoration failed. See restore.log.'
        }
    } finally { Pop-Location }
    python tools/atlas/minas.py "$ServerDir/$World" $sourceJar $fixList $report
    if ($LASTEXITCODE -or (Get-Item $fixList).Length) { throw 'Construction materials still differ from the blueprint' }
}
