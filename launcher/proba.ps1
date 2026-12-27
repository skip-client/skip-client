# Proba na Windowsie z GitHuba, na prawdziwych serwerach. Launchera Minecrafta na poczatku tam nie ma:
# najpierw pobiera sie sama gra z modami, a launcher dopiero po kliknieciu w osobny przycisk.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
$exe = (Resolve-Path 'exe/Skip-Launcher.exe').Path
New-Item -ItemType Directory -Force wyniki | Out-Null
$mc = "$env:APPDATA\.minecraft"; $dane = "$env:LOCALAPPDATA\SkipLauncher"
$oficjalny = "${env:ProgramFiles(x86)}\Minecraft Launcher\MinecraftLauncher.exe"
if (Test-Path $oficjalny) { throw 'Launcher Minecrafta juz tu jest, proba nic by nie sprawdzila' }

function Zdjecie($n) {
  $r = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds; $b = New-Object System.Drawing.Bitmap $r.Width, $r.Height
  [System.Drawing.Graphics]::FromImage($b).CopyFromScreen(0, 0, 0, 0, $b.Size); $b.Save("$PWD\wyniki\$n.png")
}
function Stan { (curl.exe -sN --max-time 1 "${u}api/zdarzenia" | Where-Object { $_ -like 'data: *' } | Select-Object -Last 1).Substring(6) | ConvertFrom-Json }
function Ustaw($j) { $j | Set-Content -Encoding utf8NoBOM ust.json; curl.exe -s -X POST "${u}api/ustaw" --data-binary '@ust.json' | Out-Null }
function Graj($co = 'graj', $koniec = 'odpalone') {
  curl.exe -s -X POST "${u}api/$co" | Out-Null; Start-Sleep 1
  for ($i = 0; $i -lt 420; $i++) { $s = Stan; if ($s.etap -in 'blad', 'odpalone', 'pobrane') { break }; Start-Sleep 1 }
  if ($s.etap -ne $koniec) { Get-Content "$dane\log.txt"; throw "Gra sie nie przygotowala: $($s.etap) $($s.blad) $($s.szczegol)" }
  $s
}
function Profil { (Get-Content -Raw "$mc\launcher_profiles.json" | ConvertFrom-Json).profiles.'skip-client' }

$p = Start-Process $exe -ArgumentList '--serwer' -PassThru
for ($i = 0; $i -lt 60 -and -not (Test-Path "$dane\adres.txt"); $i++) { Start-Sleep -Milliseconds 250 }
$u = Get-Content "$dane\adres.txt"
Ustaw '{"dodatki":{"iris":true,"modmenu":true,"simple-voice-chat":true}}'
$czas = Get-Date; $s = Graj 'graj' 'pobrane'; $trwalo = [int]((Get-Date) - $czas).TotalSeconds
$s | ConvertTo-Json -Depth 6 | Set-Content wyniki/stan.json
Get-ChildItem "$mc\skip-launcher\mods" | Select-Object Name, Length | Format-Table | Out-String | Tee-Object wyniki/mody.txt
$gra = Get-ChildItem -Recurse -File "$mc\versions", "$mc\libraries", "$mc\assets"
"pliki gry: $($gra.Count), $([math]::Round(($gra | Measure-Object Length -Sum).Sum / 1MB)) MB w $trwalo s, launcher Minecrafta: $(Test-Path $oficjalny)" | Tee-Object wyniki/gra.txt
if ((Get-ChildItem "$mc\skip-launcher\mods").Count -lt 11 -or $gra.Count -lt 3000) { throw 'Czegos brakuje' }
if (Test-Path $oficjalny) { throw 'Launcher Minecrafta zainstalowal sie bez pytania' }
$s = Graj 'zlauncherem'
if (-not (Test-Path $oficjalny)) { throw 'Przycisk nie zainstalowal launchera Minecrafta' }

# Launcher Minecrafta musi wstac i nie zgubic naszego profilu.
Start-Sleep 90; Zdjecie 'minecraft-launcher'
Get-Process | Where-Object { $_.ProcessName -like '*inecraft*' } | Select-Object ProcessName, MainWindowTitle | Format-Table | Out-String | Tee-Object wyniki/procesy.txt
# Jest wlaczony, a profil sie zmienia: Skip Launcher ma go zamknac, dopisac sie i otworzyc jeszcze raz.
Ustaw '{"ram":5}'
$czas = Get-Date; $s = Graj; "drugi raz: $([int]((Get-Date) - $czas).TotalSeconds) s, uwagi: $($s.uwagi)" | Tee-Object -Append wyniki/gra.txt
Start-Sleep 45; Zdjecie 'minecraft-launcher-2'
# Inne wersje: kazda ma pobrac swoja gre, mody i profil.
curl.exe -s "${u}api/wersje" | Set-Content wyniki/wersje.json
foreach ($w in '26.4.1', '1.21.8', '1.21.4', '1.20.1', '1.8.9') {
  "{""nazwa"":""$w""}" | Set-Content -Encoding utf8NoBOM w.json; $o = curl.exe -s -X POST "${u}api/wersja" --data-binary '@w.json' | ConvertFrom-Json
  if (-not $o.ok) { throw "Wersja $w odrzucona: $($o.blad) $($o.szczegol)" }
  $czas = Get-Date; $s = Graj; $m = @(Get-ChildItem "$mc\skip-launcher\wersje\$w\skip-launcher\mods" -ErrorAction SilentlyContinue)
  "$w`: Skip Client $($s.skip), fabric $($s.fabric), modow $($m.Count), $([int]((Get-Date) - $czas).TotalSeconds) s, uwagi: $($s.uwagi -join ', ') | $($m.Name -join ' ')" | Tee-Object -Append wyniki/gra.txt
  if (-not $s.gotowa -or -not $s.fabric -or -not $s.skip -or -not ($m.Name -like "skip-client-mc$w-*.jar") -or ($w -ne '1.8.9' -and $m.Count -lt 5)) { throw "Cos nie tak z $w" }
  Copy-Item "$mc\versions\skip-fabric-$w\skip-fabric-$w.json" wyniki
}
Start-Sleep 25; Zdjecie 'minecraft-launcher-3'
taskkill /im MinecraftLauncher.exe | Out-Null; Start-Sleep 5
"profil po zamknieciu launchera Minecrafta: $((Profil).name) $((Profil).lastVersionId) $((Profil).javaArgs.Substring(0, 6))" | Tee-Object -Append wyniki/gra.txt
Copy-Item "$mc\versions\skip-client-1.21.11\skip-client-1.21.11.json", "$mc\launcher_profiles.json" wyniki
Get-ChildItem $mc | Select-Object Name, Length | Format-Table | Out-String | Set-Content wyniki/folder-gry.txt
Stop-Process $p; Start-Sleep 1; Copy-Item "$dane\log.txt" wyniki/log-serwer.txt; Get-Content wyniki/log-serwer.txt
$wszystkie = (Get-Content -Raw "$mc\launcher_profiles.json" | ConvertFrom-Json).profiles.PSObject.Properties | Where-Object { $_.Name -like 'skip-*' } | ForEach-Object { "$($_.Value.name) [$($_.Value.lastVersionId)]" }
"profile: $($wszystkie -join ', ')" | Tee-Object -Append wyniki/gra.txt
if ($wszystkie.Count -lt 6) { throw 'Launcher Minecrafta zgubil profile innych wersji' }
if ((Profil).lastVersionId -ne 'skip-client-1.21.11' -or -not (Profil).javaArgs.StartsWith('-Xmx5G')) { throw 'Launcher Minecrafta zgubil nasz profil' }

$p = Start-Process $exe -PassThru
Start-Sleep 12; Zdjecie 'okno'
Copy-Item "$dane\log.txt" wyniki/log-okno.txt; Get-Content wyniki/log-okno.txt
$p.Refresh(); "tytul okna: $($p.MainWindowTitle)" | Tee-Object wyniki/okno.txt
if ($p.HasExited -or $p.MainWindowTitle -ne 'Skip Launcher') { throw 'Okno sie nie otworzylo' }
Stop-Process $p
exit 0 # curl z limitem czasu zostawia kod bledu
