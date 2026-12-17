# 构建 Windows 单文件可执行程序 dist\SPW-Lyrics.exe。
# 需要：JDK 21+（JAVA_HOME）、Gradle 9.x（gradle 在 PATH 中；或通过 -Gradle 指定）、.NET Framework 4.x（csc.exe）。
# 产物是一个自解压启动器：首次运行时将内嵌的 jpackage 运行时解压到
# %LOCALAPPDATA%\Programs\SPW Lyrics，然后启动真正的应用。
param(
    [string]$Gradle = 'gradle',
    [string]$Configuration = 'Release'
)

$ErrorActionPreference = 'Stop'
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$repoRoot = Split-Path -Parent (Split-Path -Parent $scriptDir)
Set-Location $repoRoot
if (-not $PSBoundParameters.ContainsKey('Gradle') -and (Test-Path (Join-Path $repoRoot 'gradlew.bat'))) {
    $Gradle = Join-Path $repoRoot 'gradlew.bat'
}

# 避免 Compose 插件为 app-image 构建去下载 WiX；只有 packageExe/MSI 才需要 WiX。
if (-not $env:WIX_PATH -or -not (Test-Path $env:WIX_PATH)) {
    $env:WIX_PATH = Join-Path $repoRoot 'build\wix-dummy'
    New-Item -ItemType Directory -Force -Path $env:WIX_PATH | Out-Null
}

Write-Host '==> 1/5 构建 jpackage 应用镜像 (createDistributable)...'
& $Gradle createDistributable --console=plain
if ($LASTEXITCODE -ne 0) { throw "Gradle createDistributable 失败（exit $LASTEXITCODE）" }

$appDir = Join-Path $repoRoot 'build\compose\binaries\main\app\SPW Lyrics'
$appExe = Join-Path $appDir 'SPW Lyrics.exe'
if (-not (Test-Path $appExe)) { throw "未找到应用镜像：$appExe" }

$portableDir = Join-Path $repoRoot 'build\portable'
New-Item -ItemType Directory -Force -Path $portableDir | Out-Null
$zipPath = Join-Path $portableDir 'payload.zip'
$distDir = Join-Path $repoRoot 'dist'
New-Item -ItemType Directory -Force -Path $distDir | Out-Null
$outputExe = Join-Path $distDir 'SPW-Lyrics.exe'

Write-Host '==> 2/5 压缩应用镜像为 payload.zip...'
Add-Type -AssemblyName System.IO.Compression.FileSystem
if (Test-Path $zipPath) { Remove-Item -Force $zipPath }
[System.IO.Compression.ZipFile]::CreateFromDirectory($appDir, $zipPath, [System.IO.Compression.CompressionLevel]::Optimal, $false)
$zipSize = (Get-Item $zipPath).Length
Write-Host ("    payload: {0:N1} MB" -f ($zipSize / 1MB))

Write-Host '==> 3/5 生成启动器源码...'
$buildId = (Get-FileHash -Algorithm SHA256 -Path $zipPath).Hash.Substring(0, 16)
$template = [System.IO.File]::ReadAllText((Join-Path $scriptDir 'Launcher.cs'), [System.Text.Encoding]::UTF8)
$generatedCs = Join-Path $portableDir 'Launcher.generated.cs'
$template = $template.Replace('__BUILD_ID__', $buildId)
[System.IO.File]::WriteAllText($generatedCs, $template, (New-Object System.Text.UTF8Encoding($false)))

$csc = Join-Path $env:SystemRoot 'Microsoft.NET\Framework64\v4.0.30319\csc.exe'
if (-not (Test-Path $csc)) { $csc = Join-Path $env:SystemRoot 'Microsoft.NET\Framework\v4.0.30319\csc.exe' }
if (-not (Test-Path $csc)) { throw '未找到 .NET Framework 4.x 的 csc.exe' }

$iconPath = Join-Path $scriptDir 'app.ico'
$manifestPath = Join-Path $scriptDir 'Launcher.manifest'

Write-Host '==> 4/5 编译单文件启动器...'
$cscArgs = @(
    '/nologo', '/target:winexe', '/optimize+', '/platform:anycpu', '/codepage:65001',
    '/reference:System.Windows.Forms.dll',
    '/reference:System.Drawing.dll',
    '/reference:System.IO.Compression.dll',
    ('/win32manifest:' + $manifestPath),
    ('/resource:' + $zipPath + ',SPWLyrics.payload.zip'),
    ('/out:' + $outputExe)
)
if (Test-Path $iconPath) { $cscArgs += ('/win32icon:' + $iconPath) }
$cscArgs += $generatedCs
& $csc @cscArgs
if ($LASTEXITCODE -ne 0) { throw "csc 编译失败（exit $LASTEXITCODE）" }

Write-Host '==> 5/5 完成'
$exeSize = (Get-Item $outputExe).Length
Write-Host ("    {0}  ({1:N1} MB, buildId={2})" -f $outputExe, ($exeSize / 1MB), $buildId)
