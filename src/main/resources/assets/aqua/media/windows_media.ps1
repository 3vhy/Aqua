# Aqua Client: reads what Windows' media controls show (the "now playing" box next to the volume
# flyout) and prints one JSON line per update. Commands (toggle, next, previous, seek <ms>) arrive
# one per line on standard input. Nothing is sent anywhere else.
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false
Add-Type -AssemblyName System.Runtime.WindowsRuntime

$asTaskOperation = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
    $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
} | Select-Object -First 1

function Await($operation, [Type]$resultType) {
    $task = $asTaskOperation.MakeGenericMethod($resultType).Invoke($null, @($operation))
    if (-not $task.Wait(4000)) { throw 'Windows media did not answer in time' }
    return $task.Result
}

function Emit($object) {
    [Console]::Out.WriteLine(($object | ConvertTo-Json -Compress))
    [Console]::Out.Flush()
}

$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
$null = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
$null = [Windows.Storage.Streams.DataReader, Windows.Storage.Streams, ContentType = WindowsRuntime]
$managerType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]
$propertiesType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]
$streamType = [Windows.Storage.Streams.IRandomAccessStreamWithContentType]
$manager = Await ($managerType::RequestAsync()) $managerType

$anyApp = $env:AQUA_MEDIA_FILTER -eq 'any'
$coverDir = $env:AQUA_COVER_DIR
$lastKey = $null
$coverPath = ''
$coverPolls = 0
$sha1 = [System.Security.Cryptography.SHA1]::Create()
# [Console]::In reads synchronously even through ReadLineAsync, so read the raw input stream instead:
# its ReadLineAsync really runs in the background and the loop below never waits for a command.
$stdin = New-Object System.IO.StreamReader([Console]::OpenStandardInput(), (New-Object System.Text.UTF8Encoding $false))
$pendingLine = $stdin.ReadLineAsync()

function Find-Session {
    if ($anyApp) {
        $current = $manager.GetCurrentSession()
        if ($null -ne $current) { return $current }
    }
    foreach ($session in @($manager.GetSessions())) {
        if ([string]$session.SourceAppUserModelId -match 'spotify') { return $session }
    }
    if ($anyApp) {
        foreach ($session in @($manager.GetSessions())) { return $session }
    }
    return $null
}

function Invoke-AquaCommand([string]$line) {
    $session = Find-Session
    if ($null -eq $session) { return }
    $parts = $line.Trim().Split(' ')
    switch ($parts[0]) {
        'toggle' { $null = Await ($session.TryTogglePlayPauseAsync()) ([bool]) }
        'next' { $null = Await ($session.TrySkipNextAsync()) ([bool]) }
        'previous' { $null = Await ($session.TrySkipPreviousAsync()) ([bool]) }
        'seek' { $null = Await ($session.TryChangePlaybackPositionAsync([long]$parts[1] * 10000)) ([bool]) }
    }
}

while ($true) {
    while ($pendingLine.IsCompleted) {
        $line = $pendingLine.Result
        if ($null -eq $line) { exit 0 }
        try { Invoke-AquaCommand $line } catch { }
        $pendingLine = $stdin.ReadLineAsync()
    }
    try {
        $session = Find-Session
        if ($null -eq $session) {
            Emit @{ none = $true }
        } else {
            $props = Await ($session.TryGetMediaPropertiesAsync()) $propertiesType
            $timeline = $session.GetTimelineProperties()
            $playback = $session.GetPlaybackInfo()
            $key = [string]$session.SourceAppUserModelId + "`n" + $props.Artist + "`n" + $props.Title
            if ($key -ne $lastKey) {
                $lastKey = $key
                $coverPath = ''
                $coverPolls = 0
            }
            # Apps (Spotify especially) send the new title first and the new cover a moment later, so
            # the cover is read again on every poll for 10 seconds after a song change, then every
            # 6 seconds. Covers are saved under a name made from their content: a changed picture
            # always gets a new file name, so Aqua sees it change.
            $coverPolls++
            if ($null -ne $props.Thumbnail -and $coverDir -and ($coverPolls -le 14 -or $coverPolls % 8 -eq 0)) {
                try {
                    $bytes = $null
                    $stream = Await ($props.Thumbnail.OpenReadAsync()) $streamType
                    try {
                        $size = [uint32]$stream.Size
                        if ($size -gt 0 -and $size -lt 8MB) {
                            # Read the thumbnail with a WinRT DataReader (works from Windows PowerShell 5.1).
                            $reader = [Windows.Storage.Streams.DataReader]::new($stream.GetInputStreamAt(0))
                            $null = Await ($reader.LoadAsync($size)) ([uint32])
                            $bytes = New-Object byte[] $size
                            $reader.ReadBytes($bytes)
                            $reader.Dispose()
                        }
                    } finally { $stream.Dispose() }
                    if ($null -ne $bytes -and $bytes.Length -gt 0) {
                        $hash = -join ($sha1.ComputeHash($bytes)[0..7] | ForEach-Object { $_.ToString('x2') })
                        $file = Join-Path $coverDir ('windows_cover_' + $hash + '.img')
                        if (-not (Test-Path -LiteralPath $file)) {
                            [System.IO.File]::WriteAllBytes($file, $bytes)
                            # Keep the eight newest covers; older ones are no longer shown.
                            Get-ChildItem -LiteralPath $coverDir -Filter 'windows_cover_*.img' | Sort-Object LastWriteTime -Descending |
                                Select-Object -Skip 8 | Remove-Item -Force -ErrorAction SilentlyContinue
                        }
                        $coverPath = $file
                    }
                } catch { }
            }
            $playing = $playback.PlaybackStatus.ToString() -eq 'Playing'
            # Some apps report no timeline (length 0, never updated): then the position is unknown (-1)
            # and Aqua keeps its own clock from the moment the song changed.
            $position = -1
            if ($timeline.EndTime.TotalMilliseconds -gt 0 -and $timeline.LastUpdatedTime.Year -gt 2000) {
                $position = $timeline.Position.TotalMilliseconds
                if ($playing) {
                    $position += ([DateTimeOffset]::UtcNow - $timeline.LastUpdatedTime).TotalMilliseconds
                }
            }
            Emit ([ordered]@{
                app = [string]$session.SourceAppUserModelId
                title = [string]$props.Title
                artist = [string]$props.Artist
                album = [string]$props.AlbumTitle
                durationMs = [long]$timeline.EndTime.TotalMilliseconds
                positionMs = [long]$position
                playing = [bool]$playing
                cover = [string]$coverPath
            })
        }
    } catch {
        Emit @{ error = [string]$_.Exception.Message }
    }
    Start-Sleep -Milliseconds 750
}
