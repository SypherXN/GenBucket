# Builds GenBucket against the real 26.2 server jar.
#
#   pwsh -File tools/build.ps1
#   pwsh -File tools/build.ps1 -ServerDir 'C:\path\to\disposable\server'
#
# Step 1 installs the platform/plugin jars this machine actually runs into the
# local Maven repository, so nothing has to be resolved from Spigot/JitPack.
# Step 2 builds api + core + plugin into plugin/target/GenBucket-<version>.jar.
# The server directory is only read.
param(
    [string]$ServerDir = 'C:\Users\mattg\projects\mcf-server\servers\sakura-26.2'
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

$jdk = 'C:\Users\mattg\projects\mcf-server\build\tools\jdk25\jdk-25.0.5+8'
$mvn = 'C:\Users\mattg\projects\mcf-server\build\tools\maven\apache-maven-3.9.9\bin\mvn.cmd'
if (-not (Test-Path $mvn)) { throw "Maven not found at $mvn" }
if (-not (Test-Path $jdk)) { throw "JDK 25 not found at $jdk" }

$env:JAVA_HOME = $jdk
$env:PATH = (Join-Path $jdk 'bin') + ';' + $env:PATH

$paperApiVersion = '26.2'
$saberVersion = '4.2.5'
$vaultVersion = '2.20.3'

function Get-OneJar([string]$pattern, [string]$label) {
    $found = Get-ChildItem -Path $pattern -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $found) { throw "$label not found (pattern: $pattern)" }
    return $found.FullName
}

Add-Type -AssemblyName System.IO.Compression.FileSystem

function Test-JarEntry([string]$jarPath, [string]$entryName) {
    try {
        $zip = [System.IO.Compression.ZipFile]::OpenRead($jarPath)
        try {
            return ($null -ne ($zip.Entries | Where-Object { $_.FullName -eq $entryName } | Select-Object -First 1))
        } finally { $zip.Dispose() }
    } catch { return $false }
}

# Paperclip layouts keep a bootstrap jar next to the real patched server jar,
# so pick by content: the API jar is the largest one that actually contains
# org/bukkit/Bukkit.class.
function Find-ServerJar([string]$directory) {
    $candidates = Get-ChildItem -Path $directory -Recurse -Filter *.jar -File -ErrorAction SilentlyContinue |
        Where-Object { $_.Length -gt 500KB } |
        Sort-Object Length -Descending

    foreach ($candidate in $candidates) {
        if (Test-JarEntry $candidate.FullName 'org/bukkit/Bukkit.class') {
            return $candidate.FullName
        }
    }

    Write-Host "No jar under $directory contains org/bukkit/Bukkit.class. Largest candidates:"
    $candidates | Select-Object -First 10 | ForEach-Object {
        Write-Host ("  {0} ({1} KB)" -f $_.FullName, [math]::Round($_.Length / 1KB))
    }
    throw 'Could not find a usable server/API jar - start the server once so it extracts its patched jar, or pass -ServerDir.'
}

$serverJar = Find-ServerJar $ServerDir
$saberJar = Get-OneJar (Join-Path $ServerDir 'plugins\SaberFactions*.jar') 'SaberFactions jar'
$vaultJar = Get-OneJar (Join-Path $ServerDir 'plugins\VaultUnlocked*.jar') 'VaultUnlocked jar'

Write-Host ("server : {0} ({1} KB)" -f $serverJar, [math]::Round((Get-Item $serverJar).Length / 1KB))
Write-Host "saber  : $saberJar"
Write-Host "vault  : $vaultJar"

function Install-Local([string]$file, [string]$group, [string]$artifact, [string]$version) {
    Write-Host "install: $group`:$artifact`:$version"
    # Plugin jars embed their build POM, whose parent/master POMs are usually
    # not published. Install with a generated, dependency-free descriptor so
    # Maven never tries to resolve them.
    $pom = Join-Path ([System.IO.Path]::GetTempPath()) "genbucket-$artifact-$version.pom"
    @"
<project xmlns="http://maven.apache.org/POM/4.0.0">
    <modelVersion>4.0.0</modelVersion>
    <groupId>$group</groupId>
    <artifactId>$artifact</artifactId>
    <version>$version</version>
    <packaging>jar</packaging>
</project>
"@ | Set-Content -Path $pom -Encoding utf8

    & $mvn -B -q install:install-file `
        "-Dfile=$file" "-DpomFile=$pom" `
        "-DgroupId=$group" "-DartifactId=$artifact" `
        "-Dversion=$version" '-Dpackaging=jar'
    if ($LASTEXITCODE -ne 0) { throw "install-file failed for $artifact" }
}

Install-Local $serverJar 'me.samsuik.sakura' 'sakura-api' $paperApiVersion
Install-Local $saberJar 'com.github.SaberLLC' 'Saber-Factions' $saberVersion
Install-Local $vaultJar 'com.github.TheNewEconomy' 'VaultUnlocked' $vaultVersion

# Sakura's API jar is compiled against a specific Adventure build (it exposes
# types that do not exist in older releases), so take the whole Kyori set from
# the server's own libraries folder instead of guessing central versions.
function Install-Kyori([string]$name, [string]$defaultVersion) {
    $root = Join-Path $ServerDir "libraries\net\kyori\$name"
    if (-not (Test-Path $root)) {
        Write-Host "kyori  : $name not found, using $defaultVersion"
        return $defaultVersion
    }
    $versionDir = Get-ChildItem $root -Directory |
        Sort-Object { [version]($_.Name -replace '[^0-9.]', '') } -Descending |
        Select-Object -First 1
    $jar = Get-ChildItem $versionDir.FullName -Filter "$name-*.jar" | Select-Object -First 1
    if (-not $jar) {
        Write-Host "kyori  : $name jar missing, using $defaultVersion"
        return $defaultVersion
    }
    Install-Local $jar.FullName 'net.kyori' $name $versionDir.Name
    return $versionDir.Name
}

$adventureVersion = Install-Kyori 'adventure-api' '5.2.0'
$adventureKeyVersion = Install-Kyori 'adventure-key' '5.2.0'
$examinationVersion = Install-Kyori 'examination-api' '1.3.0'
Install-Kyori 'examination-string' $examinationVersion | Out-Null

Push-Location $root
try {
    $mvnArgs = @('-B',
        "-Dadventure.version=$adventureVersion",
        "-Dadventure.key.version=$adventureKeyVersion",
        "-Dexamination.version=$examinationVersion",
        'clean', 'package')

    & $mvn @mvnArgs
    if ($LASTEXITCODE -ne 0) { throw 'Maven build failed' }
} finally {
    Pop-Location
}

Get-ChildItem (Join-Path $root 'plugin\target\GenBucket-*.jar') |
    ForEach-Object { Write-Host "artifact: $($_.FullName) ($([math]::Round($_.Length/1KB)) KB)" }
