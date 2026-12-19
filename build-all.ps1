# Build every NotAttackEntity-* project, copy jars to 03_*/NotAttackEntity/<mod_version>/<timestamp>/, verify hashes.
# Usage:  .\build-all.ps1            (all versions)
#         .\build-all.ps1 -Only 1.21  (only folders whose name contains "1.21")
# New version project = new folder named NotAttackEntity-<mc>-<Loader>; nothing to change here.
param([string]$Only = "")

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$repo = Split-Path (Split-Path $root -Parent) -Parent
$dist = Get-ChildItem $repo -Directory | Where-Object { $_.Name -like "03_*" } | Select-Object -First 1
if (-not $dist) { throw "03_* release folder not found under $repo" }

$props = @{}
Get-Content (Join-Path $root "mod.properties") -Encoding UTF8 | Where-Object { $_ -match "^\s*([^#=]+?)\s*=\s*(.*)$" } | ForEach-Object { $props[$Matches[1]] = $Matches[2] }
$modId = $props["mod_id"]; $ver = $props["mod_version"]

$outDir = Join-Path $dist.FullName ("NotAttackEntity\" + $ver + "\" + (Get-Date -Format "yyyyMMdd-HHmm"))
$projects = Get-ChildItem $root -Directory | Where-Object { $_.Name -like "NotAttackEntity-*" -and $_.Name -like "*$Only*" -and (Test-Path (Join-Path $_.FullName "gradlew.bat")) }
$results = @()

foreach ($p in $projects) {
    Write-Host "=== $($p.Name)" -ForegroundColor Cyan
    Push-Location $p.FullName
    # PowerShell 5.1 treats gradle's stderr notes as errors; judge by exit code instead
    $ErrorActionPreference = "Continue"
    $out = & .\gradlew.bat build --console=plain 2>&1 | ForEach-Object { "$_" }
    $ok = ($LASTEXITCODE -eq 0)
    $ErrorActionPreference = "Stop"
    Pop-Location
    if (-not $ok) {
        $out | Select-String -Pattern "error:|What went wrong" -Context 0, 3 | Select-Object -First 10 | ForEach-Object { Write-Host $_ }
        $results += [pscustomobject]@{ Project = $p.Name; Result = "BUILD FAILED"; Jar = "" }
        continue
    }
    $jar = Get-ChildItem (Join-Path $p.FullName "build\libs") -Filter "$modId-$ver+*.jar" |
        Where-Object { $_.Name -notmatch "-(sources|dev|slim)\.jar$" } | Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $jar) { $results += [pscustomobject]@{ Project = $p.Name; Result = "NO JAR"; Jar = "" }; continue }
    New-Item -ItemType Directory -Force $outDir | Out-Null
    $dest = Join-Path $outDir $jar.Name
    Copy-Item $jar.FullName $dest -Force
    $same = (Get-FileHash $jar.FullName).Hash -eq (Get-FileHash $dest).Hash
    $results += [pscustomobject]@{ Project = $p.Name; Result = $(if ($same) { "OK" } else { "HASH MISMATCH" }); Jar = $jar.Name }
}

$results | Format-Table -AutoSize | Out-String -Width 200 | Write-Host
Write-Host "Output: $outDir"
if ($results | Where-Object { $_.Result -ne "OK" }) { exit 1 }
