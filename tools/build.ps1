param(
    [Parameter(Mandatory)] [string] $Instance,
    [string] $PrismData = (Join-Path $env:APPDATA 'PrismLauncher'),
    [string] $BootstrapCache
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$root = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$mods = Join-Path (Resolve-Path -LiteralPath $Instance).Path '.minecraft\mods'
$out = Join-Path $root 'build'
$cache = Join-Path $out 'dependencies'
$run = Join-Path $out ('work-' + [guid]::NewGuid().ToString('N'))
$classes = Join-Path $run 'classes'
$tests = Join-Path $run 'tests'
$dist = Join-Path $out 'dist'
foreach ($p in $cache,$classes,$tests,$dist) { New-Item -ItemType Directory -Path $p -Force | Out-Null }

function Invoke-Tool([string] $Command, [string[]] $Arguments) {
    & $Command @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Command exited with $LASTEXITCODE" }
}

function Verify-Input([string] $Path, [string] $Hash) {
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) { throw "Missing build input: $Path" }
    if ((Get-FileHash -Algorithm SHA256 -LiteralPath $Path).Hash -ne $Hash) { throw "SHA-256 mismatch: $Path" }
    return $Path
}

function Instance-Mod([string] $Pattern) {
    $matches = @(Get-ChildItem -LiteralPath $mods -File -Filter $Pattern)
    if ($matches.Count -ne 1) { throw "Expected one enabled mod matching $Pattern in $mods; found $($matches.Count)" }
    return $matches[0].FullName
}

function Dependency([string] $Name, [string] $Url, [string] $Hash) {
    $target = Join-Path $cache $Name
    if (-not (Test-Path -LiteralPath $target)) {
        $temp = Join-Path $run $Name
        if ($BootstrapCache -and (Test-Path -LiteralPath (Join-Path $BootstrapCache $Name))) {
            Copy-Item -LiteralPath (Join-Path $BootstrapCache $Name) -Destination $temp
        } else {
            Invoke-WebRequest -UseBasicParsing -Uri $Url -OutFile $temp -TimeoutSec 120
        }
        [void](Verify-Input $temp $Hash)
        Move-Item -LiteralPath $temp -Destination $target
    }
    Verify-Input $target $Hash
}

$forgeMaven = 'https://maven.minecraftforge.net'
$central = 'https://repo.maven.apache.org/maven2'
$minecraft = Dependency 'minecraft-1.7.10-client.jar' 'https://launcher.mojang.com/v1/objects/e80d9b3bf5085002218d4be59e668bac718abbc6/client.jar' 'A4FC2284657544E0F4BCC964F927C2FDA3E3A205178ED1D5D58883AAF9780CCE'
$forge = Dependency 'forge-1.7.10-10.13.4.1614-1.7.10-universal.jar' "$forgeMaven/net/minecraftforge/forge/1.7.10-10.13.4.1614-1.7.10/forge-1.7.10-10.13.4.1614-1.7.10-universal.jar" '00D1CA02192C7EFB87DA95552EBF247021F1E1D642F86D0A03076314DEF11529'
$mapper = Dependency 'SpecialSource-1.11.4-shaded.jar' "$central/net/md-5/SpecialSource/1.11.4/SpecialSource-1.11.4-shaded.jar" 'E2CAB24B1C12400AD73B15972BB21E4273A0DC7081C8B3C136DDFDD824C78518'
$mcp = Dependency 'mcp-1.7.10-srg.zip' "$forgeMaven/de/oceanlabs/mcp/mcp/1.7.10/mcp-1.7.10-srg.zip" 'D49DF5C445DCF00ADA532AB3B0E4283BF4B05AC13F210647658DFD3CEC8B34C2'
$guava = Dependency 'guava-17.0.jar' "$central/com/google/guava/guava/17.0/guava-17.0.jar" '8C36A80EA613D0B6B8040A17CF837C5BBE3677BC1B06A058A6C174FDB787EBBC'
$log = Verify-Input (Join-Path $PrismData 'libraries\org\apache\logging\log4j\log4j-api\2.0-beta9-fixed\log4j-api-2.0-beta9-fixed.jar') '6370787096A14772972457E929AA07ED1B2E0EE83240396CE5165F5FEEEF377C'
$mix = Verify-Input (Join-Path $mods '+unimixins-all-1.7.10-0.3.1.jar') 'AD0EA4F92DAF7BF7EC5C10E16258425E47929126954AEA5D80DF69CE26CD7318'
$angelica = Instance-Mod 'angelica-*.jar'
$greg = Instance-Mod 'gregtech-*.jar'
$lib = Instance-Mod 'gtnhlib-*.jar'

Add-Type -AssemblyName System.IO.Compression.FileSystem
$mapping = Join-Path $run 'joined.srg'
$zip = [IO.Compression.ZipFile]::OpenRead($mcp)
try { [IO.Compression.ZipFileExtensions]::ExtractToFile($zip.GetEntry('joined.srg'), $mapping) }
finally { $zip.Dispose() }
$mcSrg = Join-Path $run 'minecraft-srg.jar'
$forgeSrg = Join-Path $run 'forge-srg.jar'
Invoke-Tool java @('-jar',$mapper,'map','-i',$minecraft,'-o',$mcSrg,'-m',$mapping)
Invoke-Tool java @('-jar',$mapper,'map','-i',$forge,'-o',$forgeSrg,'-m',$mapping)

$lwjgl3ify = Verify-Input (Join-Path $mods 'lwjgl3ify-3.1.0.jar') 'CA1B5A8CBC2312189B722E0352F7EEA22247AC8BFC639BDD5DE3313071BAF0C1'
$cp = @($mcSrg,$forgeSrg,$guava,$log,$mix,$angelica,$greg,$lib,$lwjgl3ify) -join [IO.Path]::PathSeparator
$sources = Get-ChildItem -LiteralPath (Join-Path $root 'src/main/java') -Recurse -File -Filter '*.java' | ForEach-Object FullName
Invoke-Tool javac (@('--release','8','-proc:none','-encoding','UTF-8','-Xlint:all,-options,-path,-classfile','-Werror','-cp',$cp,'-d',$classes) + $sources)
$unit = Get-ChildItem -LiteralPath (Join-Path $root 'src/test/java') -Recurse -File -Filter '*.java' | ForEach-Object FullName
$testCp = "$classes$([IO.Path]::PathSeparator)$cp"
Invoke-Tool javac (@('--release','17','-proc:none','-encoding','UTF-8','-d',$tests,'-cp',$testCp) + $unit)
# The headless vanilla bootstrap used by RuleTest needs these two Minecraft runtime libraries.
$commonsLang = Dependency 'commons-lang3-3.3.2.jar' "$central/org/apache/commons/commons-lang3/3.3.2/commons-lang3-3.3.2.jar" '6B81D10754DADF184D386011486E6509C2CC0C3D33565CED4FB4402B9413D47D'
$commonsIo = Dependency 'commons-io-2.4.jar' "$central/commons-io/commons-io/2.4/commons-io-2.4.jar" 'CC6A41DC3EAACC9E440A6BD0D2890B20D36B4EE408FE2D67122F328BB6E01581'
$testCp = @($tests,$testCp,$commonsLang,$commonsIo) -join [IO.Path]::PathSeparator
Invoke-Tool java @('-ea','-cp',$testCp,'gray.RuleTest',$run)

$manifest = Join-Path $root 'tools/manifest.mf'
$modInfo = Get-Content -Raw -LiteralPath (Join-Path $root 'src/main/resources/mcmod.info') | ConvertFrom-Json
$candidate = Join-Path $run "G-Ray-$($modInfo.version).jar"
Invoke-Tool jar @('--create','--file',$candidate,'--manifest',$manifest,'-C',$classes,'.','-C',(Join-Path $root 'src/main/resources'),'.','-C',$root,'LICENSE')
& (Join-Path $PSScriptRoot 'verify-hooks.ps1') $candidate $angelica $mcSrg
$artifact = Join-Path $dist (Split-Path -Leaf $candidate)
Copy-Item -LiteralPath $candidate -Destination $artifact -Force
Write-Host "Built $artifact"
