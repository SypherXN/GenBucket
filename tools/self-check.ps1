# Compiles and runs the pure-rule checks (no server, no Maven, no downloads).
#   pwsh -File tools/self-check.ps1
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

$jdk = 'C:\Users\mattg\projects\mcf-server\build\tools\jdk25\jdk-25.0.5+8'
$javac = Join-Path $jdk 'bin\javac.exe'
$java = Join-Path $jdk 'bin\java.exe'
if (-not (Test-Path $javac)) { throw "JDK 25 not found at $jdk" }

$out = Join-Path $root 'build\selfcheck'
New-Item -ItemType Directory -Force -Path $out | Out-Null

$sources = @(
    (Join-Path $root 'core\src\main\java\com\reliableplugins\genbucket\policy\PlacementPolicy.java'),
    (Join-Path $root 'core\src\main\java\com\reliableplugins\genbucket\policy\Purchase.java'),
    (Join-Path $root 'tools\SelfCheck.java')
)

& $javac -d $out $sources
if ($LASTEXITCODE -ne 0) { throw 'SelfCheck compilation failed' }

& $java -cp $out SelfCheck
exit $LASTEXITCODE
