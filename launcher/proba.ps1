# Proba na Windowsie z GitHuba: prawdziwe serwery z modami, prawdziwe okno. Launchera Minecrafta tam nie ma, wiec na koncu ma byc blad "start".
$ErrorActionPreference = 'Stop'
$exe = (Resolve-Path 'exe/Skip-Launcher.exe').Path
New-Item -ItemType Directory -Force wyniki | Out-Null
$env:APPDATA = "$env:RUNNER_TEMP\Zażółć gęślą\Roaming"; $env:LOCALAPPDATA = "$env:RUNNER_TEMP\Zażółć gęślą\Local"
$mc = "$env:APPDATA\.minecraft"; New-Item -ItemType Directory -Force $mc, $env:LOCALAPPDATA | Out-Null
'{"profiles":{"moj":{"name":"Moj","type":"custom","lastVersionId":"1.20.1"}},"version":3}' | Set-Content -Encoding utf8NoBOM "$mc\launcher_profiles.json"

$dane = "$env:LOCALAPPDATA\SkipLauncher"
$p = Start-Process $exe -ArgumentList '--serwer' -PassThru
for ($i = 0; $i -lt 60 -and -not (Test-Path "$dane\adres.txt"); $i++) { Start-Sleep -Milliseconds 250 }
$u = Get-Content "$dane\adres.txt"
function Stan { (curl.exe -sN --max-time 1 "${u}api/zdarzenia" | Where-Object { $_ -like 'data: *' } | Select-Object -Last 1).Substring(6) | ConvertFrom-Json }
'{"dodatki":{"iris":true,"modmenu":true,"simple-voice-chat":true}}' | Set-Content -Encoding utf8NoBOM ust.json
curl.exe -s -X POST "${u}api/ustaw" --data-binary '@ust.json' | Out-Null
curl.exe -s -X POST "${u}api/graj" | Out-Null
for ($i = 0; $i -lt 120; $i++) { $s = Stan; if ($s.etap -in 'blad', 'odpalone') { break }; Start-Sleep 1 }
$s | ConvertTo-Json -Depth 6 | Set-Content wyniki/stan.json
Get-ChildItem "$mc\skip-launcher\mods" -ErrorAction SilentlyContinue | Select-Object Name, Length | Format-Table | Out-String | Tee-Object wyniki/mody.txt
Copy-Item "$mc\versions\skip-client-1.21.11\skip-client-1.21.11.json", "$mc\launcher_profiles.json" wyniki -ErrorAction SilentlyContinue
Stop-Process $p; Start-Sleep 1; Copy-Item "$dane\log.txt" wyniki/log-serwer.txt; Get-Content wyniki/log-serwer.txt
if ($s.blad -ne 'start') { throw "Mialo zabraknac tylko launchera Minecrafta, a jest: $($s.etap) $($s.blad) $($s.szczegol)" }
if ((Get-ChildItem "$mc\skip-launcher\mods").Count -lt 11) { throw 'Za malo modow' }

$p = Start-Process $exe -PassThru
Start-Sleep 12
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
$r = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds
$b = New-Object System.Drawing.Bitmap $r.Width, $r.Height
[System.Drawing.Graphics]::FromImage($b).CopyFromScreen(0, 0, 0, 0, $b.Size); $b.Save("$PWD\wyniki\okno.png")
Copy-Item "$dane\log.txt" wyniki/log-okno.txt; Get-Content wyniki/log-okno.txt
$p.Refresh(); "tytul okna: $($p.MainWindowTitle)" | Tee-Object wyniki/okno.txt
if ($p.HasExited -or $p.MainWindowTitle -ne 'Skip Launcher') { throw 'Okno sie nie otworzylo' }
Stop-Process $p
exit 0 # curl z limitem czasu zostawia kod bledu
