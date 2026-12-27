# Skip Client (Fabric: 1.21.11, 26.4.1, 1.21.8, 1.21.4, 1.20.1 i 1.8.9, Forge: 1.8.9)

Pobieranie: **https://skip-client.vercel.app**

- **Windows 10 i 11**: Skip Launcher. Wybierasz wersje (1.21.11, 26.4.1, 1.21.8, 1.21.4, 1.20.1 albo 1.8.9), klikasz Graj, a on pobiera gre, Fabrica, moda i dodatki i otwiera zwykly launcher Minecrafta z gotowym profilem. Ma mody, paczki i shadery z Modrinth, serwery na zywo, screeny, motywy, kopie ustawien i pomoc po crashu. Kod i opis sa w folderze `launcher`.
- **Linux, macOS albo recznie**: paczka `skip-client-...-mods.zip` z [Releases](../../releases), trzy jary do folderu `mods`. To zestaw na 1.21.11, na inne wersje gry jest osobny jar `skip-client-mc<wersja>-...`.

## Strona z pobieraniem
Folder `strona` to gotowa strona. Po kazdym udanym buildzie GitHub wrzuca jara i paczke zip (Skip Client, Fabric API, ViaFabricPlus) do **Releases**, a strona sama pokazuje najnowsze wydanie.

1. Repozytorium musi byc publiczne, inaczej nikt poza Toba nie pobierze jara.
2. Na vercel.com kliknij **Add New**, **Project**, wybierz to repozytorium i kliknij **Deploy**. Nic nie ustawiaj, wszystko jest w `vercel.json`.
3. Jara nie wrzucasz na Vercela. Pojawi sie na stronie sam, gdy build w zakladce **Actions** bedzie zielony.

Launcher tez jest w **Releases**, pod nazwa `launcher-v...`. Nowe wydanie robi sie samo, gdy zmienisz numer wersji w `launcher/silnik.go`.

Co nowego w wersji wpisujesz do `ZMIANY.md`. Trafi do opisu wydania i do okna "Co nowego" w launcherze.

Teksty zmieniasz w `strona/index.html`: polski jest w srodku znacznika, angielski w `data-en`. Lista modulow jest w `strona/moduly.js`.

## Proba w prawdziwej grze
W zakladce **Actions** wybierz **proba** i kliknij **Run workflow**. GitHub odpali Minecrafta 1.21.11 z modem w trzech zestawach (sam mod, z ViaFabricPlus, z Sodium i Iris), wlaczy po kolei kazdy modul i zapisze zrzuty ekranu w galeziach `proba-wyniki-...`. Czerwone = cos sie wywala.

## Na komputerze
Potrzebna Java 25 (JDK).

    Windows:  .\gradlew.bat runClient
    Linux:    sh gradlew runClient

Gotowy jar: `gradlew build`, plik laduje w `build/libs/`.

## Instalacja jara
Fabric Loader dla Twojej wersji gry, a do folderu `mods` dwa pliki: Fabric API i jar Skip Client na te wersje. Na 1.8.9 zamiast Fabrica jest [Legacy Fabric](https://legacyfabric.net), bez zadnego API.

Na Forge 1.8.9 (11.15.1.2318) wrzucasz do `mods` jeden jar: `skip-client-forge-mc1.8.9-...`. To ten sam klient, wiec nie dawaj ich razem.

## Inne wersje Minecrafta
Kod jest jeden, w `src`. Folder `wersje` ma dla kazdej innej wersji gry tylko roznice:

- `zamiany.txt` - nazwy, ktore gra zmienila, `java` i `zasoby` - pliki, ktore musza byc inne, `pomin.txt` - te, ktorych tam nie ma,
- caly kontakt z gra idzie przez paczke `com.skipclient.client.mc`, wiec modul napisany raz dziala wszedzie,
- 1.8.9 to Legacy Fabric i Java 8. Kod jest pisany w Javie 21, a na koncu JvmDowngrader przerabia jara na Jave 8.
- `1.8.9-forge` stoi na `1.8.9` i ma tylko to, co na Forge jest inne: mixiny do klas, ktore Forge zmienia, i wejscie `@Mod`. Po zbudowaniu jar dostaje nazwy SRG, a w srodku ma Mixin 0.7.11, JOML i JLayer.

Budowanie: `gradle build` w folderze wersji (1.8.9 potrzebuje Gradle 9.4). Probe w prawdziwej grze robi `wersje.yml`: wypchnij galaz `proba-wersje`, zrzuty laduja w `proba-wersja-...`. Gotowe jary doklada do wydania `build.yml`.

## Klawisze
| Klawisz | Co robi |
| --- | --- |
| Right Shift | menu |
| Right Ctrl | przesuwanie HUD-u (kolko = rozmiar) |
| C | zoom |
| Left Alt | freelook, na Hypixelu wylaczony, bo regulamin go zabrania |
| [ ] \ | poprzedni, nastepny utwor, pauza |

Klawisze muzyki dzialaja na to, co akurat gra: MP3 albo Spotify.
Kazdemu modulowi mozesz dac wlasny klawisz: zebatka na kafelku, potem Keybind.

## Twoje pliki
Foldery tworza sie same przy pierwszym starcie, w folderze gry (`.minecraft`, a przy `runClient` w `run`):

- `skip-client/music` - pliki MP3, pojawiaja sie na liscie bez restartu
- do piosenki mozesz dolozyc tekst: plik `.lrc` o tej samej nazwie (albo `Wykonawca - Tytul.lrc` dla Spotify), pokaze go modul Lyrics
- `skip-client/sounds` - wlasne dzwieki WAV albo MP3 do ciosow, trafien, zabojstw i totemu
- `skip-client/totems` - PNG na totem; skin gracza 64x64 sam zamienia sie w figurke
- `skip-client/weapons` - PNG na miecz, topor albo mace (rekojesc w lewym dolnym rogu)
- `skip-client/images` - obrazek na HUD (modul Custom Image)
- `skip-client/waypoints` - zapisane punkty
- `skip-client/skybox` - PNG albo JPG: panorama 2:1 albo skybox 3:2 z paczek OptiFine
- `skip-client/cape` - obrazek na peleryne (styl Custom w ustawieniach Cape)
- `skip-client/configs` - zapisane configi, mozna je tez wysylac znajomym jako plik
- `skip-client/czas.txt` i `wejdz.txt` - umowa z launcherem: ile grasz i na jaki serwer wejsc po starcie
- `config/skip-client.properties` - zapisane ustawienia

Skybox, pogode i dzwieki widzisz i slyszysz tylko Ty. Kosmetyki widza tez inni gracze ze Skip Client, gdy postawisz serwer (nizej).

## Muzyka
Menu, Music. Cztery zakladki:

- **MP3** - pliki z folderu `music`
- **Spotify** - Connect, bez logowania i bez Premium. Klient steruje aplikacja wlaczona na tym samym komputerze
- **YouTube** - wklejasz link (Ctrl+V) albo wpisujesz piosenke. Film gra w przegladarce, a tytul, pauza i przewijanie sa w grze. Dziala tez link do Spotify i do pliku MP3
- **Radio** - tysiace stacji z katalogu radio-browser.info, gwiazdka dodaje do ulubionych

Spotify i YouTube na Windows 10 (1809 lub nowszy) i 11 dzialaja od razu. Linux potrzebuje `playerctl` (CachyOS: `sudo pacman -S playerctl`). Na Macu dziala tylko Spotify.
Spotify i YouTube nie oddaja samego dzwieku, wiec slupki przy nich sa animacja. Przy MP3 i radiu licza sie z muzyki.

## Konta
Menu, Accounts, albo przycisk z nickiem na ekranie startowym. Konto zmieniasz tylko w menu glownym, nie w trakcie gry na serwerze.

- **Z launchera** - to, na ktorym odpaliles gre. Zawsze mozna do niego wrocic.
- **Offline** - sam nick. Dziala w trybie jednoosobowym i na serwerach z `online-mode=false`. Na zwykle serwery nim nie wejdziesz.
- **Microsoft** (na razie wylaczone, nizej) - drugie konto z kupionym Minecraftem. Logujesz sie w przegladarce, wiec klient nie widzi hasla. Dostep trzyma tylko w pamieci gry, po restarcie logujesz sie od nowa.

W pliku `skip-client/accounts.txt` sa same nicki i numery kont.

### Logowanie Microsoft
Microsoft i Mojang wpuszczaja tylko zgloszone aplikacje, wiec przycisk **Add Microsoft** jest schowany i pojawi sie sam, gdy klient dostanie wlasny numer. Do tego czasu na koncie premium grasz, logujac sie w launcherze Minecrafta.

1. Wejdz na [portal.azure.com](https://portal.azure.com) (darmowe konto, Microsoft moze poprosic o karte do weryfikacji), wyszukaj **App registrations** i kliknij **New registration**.
2. Nazwa: `Skip Client`. Supported account types: **Personal Microsoft accounts only**. Kliknij **Register**.
3. **Authentication**, **Add a platform**, **Mobile and desktop applications**, wpisz `http://localhost` i zapisz.
4. Skopiuj **Application (client) ID** ze strony Overview i wyslij go w formularzu Mojangu: https://aka.ms/mce-reviewappid. Bez ich zgody logowanie konczy sie bledem 403.
5. Wklej ten numer do pliku `src/main/resources/assets/skip-client/microsoft.txt`. To nie jest haslo, moze byc publiczny. Zadnego "client secret" nie tworz.

## Jezyki
Menu, Settings: English (US), Polski, Deutsch, Espanol. Auto bierze jezyk z Minecrafta. Nazwy modulow sa wszedzie takie same, zeby configi pasowaly do siebie.

## Inne wersje serwerow
Robi to osobny mod [ViaFabricPlus](https://modrinth.com/mod/viafabricplus) (jest w folderze `mods` z GitHuba). Wersje wybierasz przyciskiem na ekranie startowym albo w Settings. Na 1.8.9 takiego moda nie ma.

## Kosmetyki online
Zeby inni gracze ze Skip Client widzieli Twoje kosmetyki i ikone przy nicku (a Ty ich), potrzebny jest maly serwer. Jest gotowy w folderze `server` i dziala za darmo na Cloudflare:

1. Zaloz konto na dash.cloudflare.com, wejdz w **Workers & Pages**, **Create application**, **Import a repository** i wybierz to repozytorium.
2. Nazwa: `skip-client-online`, **Root directory**: `server`. Kliknij **Save and Deploy**.
3. Skopiuj adres, ktory dostaniesz (`https://skip-client-online....workers.dev`), i wklej go na GitHubie do pliku `src/main/resources/assets/skip-client/online.txt`. Od nastepnego builda kazdy, kto ma Twoj jar, jest polaczony.

Bez Cloudflare: `node node.js` w folderze `server` na wlasnym serwerze z Node 20+ i HTTPS.

Co jest wysylane: numer konta, nick i wybrane kosmetyki. Nigdy haslo, token gry, czat ani serwer, na ktorym grasz. Kazdy polaczony gracz moze pobrac liste osob online. Konto sprawdzane jest kluczem, ktory gra dostaje od Mojangu, wiec potrzebne jest konto Microsoft. Wlasne obrazki (peleryna, bron, totem z PNG) widzisz tylko Ty. Wylaczasz to modulem Skip Online.

## Configi
Klikniecie w config go wczytuje. Ikony: dyskietka zapisuje, kartki kopiuja kod dla znajomego, globus przypina config do serwera, na ktorym jestes (wczyta sie sam po wejsciu), kosz usuwa. Undo cofa ostatnie wczytanie.
