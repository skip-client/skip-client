# Skip Client: pyta Windows, co teraz gra Spotify, i steruje odtwarzaniem.
# Bez logowania, bez hasel i bez internetu: to te same przyciski, ktore Windows pokazuje przy glosnosci.
$ErrorActionPreference = 'Stop'
$out = New-Object System.IO.StreamWriter([Console]::OpenStandardOutput(), (New-Object System.Text.UTF8Encoding($false)))
$out.AutoFlush = $true
$tab = [string][char]9

function B64([string]$s) { return [Convert]::ToBase64String([System.Text.Encoding]::UTF8.GetBytes($s)) }

try {
    Add-Type -AssemblyName System.Runtime.WindowsRuntime
    [void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
    [void][Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
    $asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
            $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
        })[0]

    function Await($operation, $type) {
        $task = $asTask.MakeGenericMethod($type).Invoke($null, @($operation))
        if (-not $task.Wait(4000)) { throw 'Windows nie odpowiada' }
        return $task.Result
    }

    $managerType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]
    $propsType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]
    $streamType = [Windows.Storage.Streams.IRandomAccessStreamWithContentType]
    $manager = Await ($managerType::RequestAsync()) $managerType
    $out.WriteLine('READY')
}
catch {
    $out.WriteLine('ERR' + $tab + (B64 $_.Exception.Message))
    exit 1
}

$browsers = 'chrome|msedge|firefox|308046B0AF4A39CB|mozilla|opera|brave|vivaldi|librewolf|zen'

function Find([string]$source) {
    $wanted = if ($source -eq 'browser') { $browsers } else { 'spotify' }
    $first = $null
    foreach ($s in $manager.GetSessions()) {
        if ($s.SourceAppUserModelId -notmatch $wanted) { continue }
        if ("$($s.GetPlaybackInfo().PlaybackStatus)" -eq 'Playing') { return $s }
        if ($null -eq $first) { $first = $s }
    }
    if ($null -eq $first -and $source -eq 'any') { return $manager.GetCurrentSession() }
    return $first
}

$known = ''
while ($null -ne ($line = [Console]::In.ReadLine())) {
    $part = $line.Trim().Split(' ')
    if ($part[0] -eq 'quit') { break }
    try {
        $session = Find $part[1]
        if ($null -eq $session) {
            $known = ''
            $out.WriteLine('NONE')
            continue
        }
        switch ($part[0]) {
            'toggle' { [void](Await ($session.TryTogglePlayPauseAsync()) ([bool])) }
            'next' { [void](Await ($session.TrySkipNextAsync()) ([bool])) }
            'previous' { [void](Await ($session.TrySkipPreviousAsync()) ([bool])) }
            'seek' { [void](Await ($session.TryChangePlaybackPositionAsync([long]$part[2] * 10000)) ([bool])) }
        }
        $info = Await ($session.TryGetMediaPropertiesAsync()) $propsType
        $playing = "$($session.GetPlaybackInfo().PlaybackStatus)" -eq 'Playing'
        $time = $session.GetTimelineProperties()
        $position = $time.Position.TotalMilliseconds
        # Windows podaje pozycje z ostatniej zmiany, wiec doliczamy, ile minelo od tamtej pory
        if ($playing) { $position += ([DateTimeOffset]::Now - $time.LastUpdatedTime).TotalMilliseconds }
        $length = $time.EndTime.TotalMilliseconds
        $position = [Math]::Max(0, [Math]::Min($position, $length))

        $cover = '-'
        $id = $info.Title + $tab + $info.Artist
        if ($id -ne $known) {
            try {
                if ($null -ne $info.Thumbnail) {
                    $source = Await ($info.Thumbnail.OpenReadAsync()) $streamType
                    $stream = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($source)
                    $memory = New-Object System.IO.MemoryStream
                    $stream.CopyTo($memory)
                    $stream.Dispose()
                    $cover = [Convert]::ToBase64String($memory.ToArray())
                    $known = $id
                }
            }
            catch { $cover = '-' }
        }
        $out.WriteLine(('OK', [int]$playing, [long]$position, [long]$length, (B64 $info.Title), (B64 $info.Artist), $cover) -join $tab)
    }
    catch {
        $out.WriteLine('ERR' + $tab + (B64 $_.Exception.Message))
    }
}
