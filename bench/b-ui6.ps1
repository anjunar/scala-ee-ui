# B-UI6 (docs/ARCHITECTURE.md 17.2): this port against scala-jfx 0.1.0-SNAPSHOT, run alternately on the P-cores.
#
#   1. sbt --server "javafx-bench/benchClasspath"                       (writes target/b-ui6/port.cp)
#   2. perl bench/b-ui6.pl .   (Git's perl: C:\Program Files\Git\usr\bin\perl.exe)
#      then in spikes/b-ui6-baseline: sbt --server "benchClasspath"
#   3. JCommander's native images: pilot/jcommander and pilot/jcommander-baseline, `sbt --server nativeImageSmoke`
#   4. pwsh bench/b-ui6.ps1 [-Rounds 3] [-Starts 5]
#
# The JavaFX programs print medians; JCommander is measured from outside: the time until its process has a main window,
# then, three seconds later, its working set and private bytes. Each start gets a new config file in a temp folder, so
# the user's own config is never read or written.
param([int]$Rounds = 3, [int]$Starts = 5)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
[System.Diagnostics.Process]::GetCurrentProcess().ProcessorAffinity = [IntPtr]0xFFFF

$java = (Get-Command java).Source
$cp = @{
  "scala-jfx" = (Get-Content "$root\spikes\b-ui6-baseline\target\out\jvm\scala-3.9.0\b-ui6-baseline\bench.cp" -Raw).Trim()
  "port"      = (Get-Content "$root\target\b-ui6\port.cp" -Raw).Trim()
}
$main = @{ "scala-jfx" = "com.anjunar.scala.jfx.bench.FxBench"; "port" = "com.anjunar.scalaee.ui.javafx.bench.FxBench" }
$out = "$root\target\b-ui6"
New-Item -ItemType Directory -Force $out | Out-Null
$log = "$out\report.txt"
"B-UI6 $(Get-Date -Format s), java $java, affinity 0xFFFF" | Set-Content $log

for ($r = 1; $r -le $Rounds; $r++) {
  $order = if ($r % 2 -eq 1) { @("scala-jfx", "port") } else { @("port", "scala-jfx") }
  foreach ($which in $order) {
    $lines = & $java -Xss4m -Xms1g -Xmx1g --enable-native-access=ALL-UNNAMED -cp $cp[$which] $main[$which] "$which#$r" 2>&1
    if ($LASTEXITCODE -ne 0) { $lines | Write-Host; throw "$which failed" }
    $lines | ForEach-Object { "$_" } | Tee-Object -FilePath $log -Append
  }
}

$exe = @{
  "scala-jfx" = "$root\pilot\jcommander-baseline\target\native\JCommander.exe"
  "port"      = "$root\pilot\jcommander\target\native\JCommander.exe"
}
$scratch = Join-Path ([System.IO.Path]::GetTempPath()) "b-ui6-jcommander"
New-Item -ItemType Directory -Force "$scratch\left", "$scratch\right" | Out-Null
1..200 | ForEach-Object { Set-Content "$scratch\left\file$_.txt" "entry $_" }
1..20 | ForEach-Object { New-Item -ItemType Directory -Force "$scratch\right\folder$_" | Out-Null }

for ($s = 1; $s -le $Starts; $s++) {
  $order = if ($s % 2 -eq 1) { @("scala-jfx", "port") } else { @("port", "scala-jfx") }
  foreach ($which in $order) {
    $config = "$scratch\config-$which-$s\config.json"
    New-Item -ItemType Directory -Force (Split-Path $config) | Out-Null
    $watch = [System.Diagnostics.Stopwatch]::StartNew()
    $p = Start-Process -FilePath $exe[$which] -WorkingDirectory (Split-Path $exe[$which]) -PassThru `
      -ArgumentList @("--config", "`"$config`"", "`"$scratch\left`"", "`"$scratch\right`"")
    while ($true) {
      $p.Refresh()
      if ($p.HasExited) { throw "$which exited with $($p.ExitCode)" }
      if ($p.MainWindowHandle -ne [IntPtr]::Zero) { break }
      if ($watch.ElapsedMilliseconds -gt 60000) { Stop-Process -Id $p.Id -Force; throw "$which shows no window" }
      Start-Sleep -Milliseconds 5
    }
    $firstWindow = $watch.ElapsedMilliseconds
    Start-Sleep -Seconds 3
    $p.Refresh()
    $ws = [math]::Round($p.WorkingSet64 / 1MB, 1)
    $private = [math]::Round($p.PrivateMemorySize64 / 1MB, 1)
    Stop-Process -Id $p.Id -Force
    $p.WaitForExit()
    "[$which#$s] jcommander first window $firstWindow ms  working set $ws MiB  private $private MiB" |
      Tee-Object -FilePath $log -Append
  }
}
Remove-Item -Recurse -Force $scratch
