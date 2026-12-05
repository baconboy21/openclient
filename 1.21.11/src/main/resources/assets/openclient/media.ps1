$ErrorActionPreference = 'Continue'
$ProgressPreference = 'SilentlyContinue'
function Say($m) { [Console]::Out.WriteLine($m); [Console]::Out.Flush() }
function B($s) { [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes([string]$s)) }
Say 'E|script started'

$base = if ($env:OC_DIR) { $env:OC_DIR } else { $env:TEMP }
$tmp = Join-Path $base 'media_art.img'
$cmdFile = Join-Path $base 'media_cmd.txt'
$mgr = $null
$asTask = $null

function Await($t, $r) {
  $m = $asTask.MakeGenericMethod($r)
  $n = $m.Invoke($null, @($t))
  if ($n.Wait(8000)) { return $n.Result }
  return $null
}

try {
  Add-Type -AssemblyName System.Runtime.WindowsRuntime
  $asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
  Say 'E|windows media types: loading'
  [void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
  [void][Windows.Storage.Streams.IRandomAccessStreamReference, Windows.Storage.Streams, ContentType = WindowsRuntime]
  [void][Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
  [void][Windows.Storage.Streams.IInputStream, Windows.Storage.Streams, ContentType = WindowsRuntime]
  $mgrT = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]
  $propT = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]
  $mgr = Await ($mgrT::RequestAsync()) $mgrT
  if ($mgr) { Say 'E|windows media ready' } else { Say 'E|windows media did not answer (timeout)' }
} catch { Say ('E|init failed: ' + $_.Exception.Message) }

$lastKey = ''
$lastTitle = ''
$tick = 0
while ($true) {
  # buttons: the mod drops a word into a file
  if (Test-Path $cmdFile) {
    $c = ''
    try { $c = (Get-Content $cmdFile -Raw).Trim(); Remove-Item $cmdFile -Force } catch { }
    try {
      $s = $null
      if ($mgr) { $s = $mgr.GetCurrentSession() }
      if ($s) {
        if ($c -eq 'toggle') { [void]$s.TryTogglePlayPauseAsync() }
        elseif ($c -eq 'next') { [void]$s.TrySkipNextAsync() }
        elseif ($c -eq 'prev') { [void]$s.TrySkipPreviousAsync() }
        elseif ($c -eq 'play') { [void]$s.TryPlayAsync() }
        elseif ($c -eq 'pause') { [void]$s.TryPauseAsync() }
      }
    } catch { Say ('E|button failed: ' + $_.Exception.Message) }
  }

  if ($tick -le 0) {
    $tick = 4
    $sent = $false
    if ($mgr) {
      try {
        $s = $mgr.GetCurrentSession()
        if ($s) {
          $p = Await ($s.TryGetMediaPropertiesAsync()) $propT
          if ($p -and $p.Title) {
            $st = $s.GetPlaybackInfo().PlaybackStatus.value__
            $tl = $s.GetTimelineProperties()
            $key = [string]$p.Title + '|' + [string]$p.Artist
            if ($key -ne $lastKey) { $lastKey = $key; $haveArt = $false; $artTry = 0 }
            $art = '0'
            if (-not $haveArt -and $artTry -lt 60) {
              $artTry++
              if ($artTry -eq 1 -or ($artTry % 6) -eq 0) {
                $ok = $false
                try {
                  $th = $p.Thumbnail
                  if (-not $th) { Say 'E|cover: this app gave no picture' }
                  if ($th) {
                    $ras = Await ($th.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
                    $asRead = [System.IO.WindowsRuntimeStreamExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsStreamForRead' -and $_.GetParameters().Count -eq 1 } | Select-Object -First 1
                  $ns = $asRead.Invoke($null, @($ras))
                    $fs = [IO.File]::Create($tmp); $ns.CopyTo($fs); $fs.Close(); $ns.Close()
                    $ok = $true
                  }
                } catch { Say ('E|cover failed: ' + $_.Exception.Message) }
                if ($ok) { $haveArt = $true; $art = '1' } elseif ($artTry -eq 1) { $art = '2' }
              }
            }
            # apps only update Position every few seconds: add the time since they last did, so the clock moves every second
            $ps = $tl.Position.TotalSeconds
            try {
              if ($st -eq 4 -and $tl.LastUpdatedTime.Year -gt 2000) {
                $ago = ([DateTimeOffset]::Now - $tl.LastUpdatedTime).TotalSeconds
                if ($ago -gt 0 -and $ago -lt 36000) { $ps = $ps + $ago }
              }
            } catch {}
            if ($tl.EndTime.TotalSeconds -gt 0 -and $ps -gt $tl.EndTime.TotalSeconds) { $ps = $tl.EndTime.TotalSeconds }
            $pos = ([string][math]::Round($ps, 1)).Replace(',', '.')
            $end = ([string][math]::Round($tl.EndTime.TotalSeconds, 1)).Replace(',', '.')
            Say ('S|' + (B $p.Title) + '|' + (B $p.Artist) + '|' + $st + '|' + $pos + '|' + $end + '|' + $art + '|' + (B $s.SourceAppUserModelId))
            $sent = $true
          }
        }
      } catch { Say ('E|read failed: ' + $_.Exception.Message) }
    }
    if (-not $sent) {
      # fallback: Spotify shows "Artist - Song" in its window title while it plays
      $sp = Get-Process -Name Spotify -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle } | Select-Object -First 1
      if ($sp) {
        $t = $sp.MainWindowTitle
        if ($t -match '^(.+?) - (.+)$') {
          $lastTitle = $t
          Say ('S|' + (B $Matches[2]) + '|' + (B $Matches[1]) + '|4|0|0|2|' + (B 'Spotify'))
        } elseif ($lastTitle -match '^(.+?) - (.+)$') {
          Say ('S|' + (B $Matches[2]) + '|' + (B $Matches[1]) + '|5|0|0|2|' + (B 'Spotify'))
        } else { Say 'N' }
      } else { Say 'N' }
    }
  }
  $tick--
  Start-Sleep -Milliseconds 175
}
