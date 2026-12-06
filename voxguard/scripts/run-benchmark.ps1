param(
    [int]$Count = 100000,
    [int]$ChunkSize = 2000,
    [int]$Seed = 42,
    [string]$Namespace = "BENCH-RUN-1",
    [switch]$NoReset
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$JarPath = Join-Path $ProjectRoot "target\voxguard-1.0.0.jar"

function Resolve-Java21Plus {
    if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME "bin\java.exe"))) {
        return (Join-Path $env:JAVA_HOME "bin\java.exe")
    }
    $pathJava = Get-Command java -ErrorAction SilentlyContinue
    if ($pathJava) {
        $verLine = (& $pathJava.Source -version 2>&1 | Select-Object -First 1)
        if ($verLine -match '"(\d+)') {
            if ([int]$Matches[1] -ge 21) {
                return $pathJava.Source
            }
        }
    }
    $jbrCandidates = Get-ChildItem "C:\Program Files\JetBrains\*\jbr\bin\java.exe" -ErrorAction SilentlyContinue |
        Sort-Object FullName -Descending
    if ($jbrCandidates) {
        return $jbrCandidates[0].FullName
    }
    throw "Java 21+ is required to run VoxGuard. Install JDK 21+ and set JAVA_HOME or PATH."
}

$JavaExe = Resolve-Java21Plus

if (-not (Test-Path $JarPath)) {
    $MvnCmd = Get-Command mvn -ErrorAction SilentlyContinue
    if ($MvnCmd) {
        $MvnExe = $MvnCmd.Source
    } else {
        $ideaMvn = Get-ChildItem "C:\Program Files\JetBrains\*\plugins\maven\lib\maven3\bin\mvn.cmd" -ErrorAction SilentlyContinue |
            Sort-Object FullName -Descending | Select-Object -First 1
        if (-not $ideaMvn) {
            throw "Maven not found and packaged JAR missing at $JarPath."
        }
        $MvnExe = $ideaMvn.FullName
    }
    Write-Host "Packaged JAR not found at $JarPath. Building with Maven..."
    Push-Location $ProjectRoot
    & $MvnExe -DskipTests package
    Pop-Location
}

$ResetFlag = if ($NoReset) { "false" } else { "true" }
$BenchDb = Join-Path $ProjectRoot "data\voxguard-benchmark"

Write-Host "Using Java: $JavaExe"
Write-Host "Running VoxGuard $Count-call end-to-end benchmark (namespace=$Namespace, seed=$Seed)..."
& $JavaExe -Xmx1024m -jar $JarPath `
    "--spring.main.web-application-type=none" `
    "--spring.datasource.url=jdbc:h2:file:$BenchDb;DB_CLOSE_ON_EXIT=TRUE" `
    "--voxguard.benchmark.run=true" `
    "--voxguard.benchmark.count=$Count" `
    "--voxguard.benchmark.chunk-size=$ChunkSize" `
    "--voxguard.benchmark.seed=$Seed" `
    "--voxguard.benchmark.namespace=$Namespace" `
    "--voxguard.benchmark.reset-namespace=$ResetFlag" `
    "--voxguard.benchmark.output-file=$ProjectRoot\data\benchmark-latest.json"
