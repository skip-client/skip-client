# Skip Client 2.4 (Minecraft 1.21.11, Fabric)

## Bez komputera: jar z GitHuba
1. Zainstaluj [GitHub Desktop](https://desktop.github.com), zaloz w nim nowe repozytorium, skopiuj do jego folderu cala zawartosc tego folderu (razem z ukrytym `.github`), kliknij **Commit**, a potem **Publish repository** z odznaczonym **Keep this code private**. Przez przegladarke sie nie uda, bo GitHub przyjmuje tam do 100 plikow naraz, a tu jest ich prawie 300.
2. Wejdz w zakladke **Actions**, poczekaj na zielony ptaszek i wejdz w **Releases**.
3. Pobierz `skip-client-...-mods.zip`: Skip Client, Fabric API i ViaFabricPlus. Rozpakuj i wrzuc wszystkie trzy jary do folderu `mods` w grze.

## Strona z pobieraniem
Folder `strona` to gotowa strona. Po kazdym udanym buildzie GitHub wrzuca jara i paczke zip (Skip Client, Fabric API, ViaFabricPlus) do **Releases**, a strona sama pokazuje najnowsze wydanie.

1. Repozytorium musi byc publiczne, inaczej nikt poza Toba nie pobierze jara.
2. Na vercel.com kliknij **Add New**, **Project**, wybierz to repozytorium i kliknij **Deploy**. Nic nie ustawiaj, wszystko jest w `vercel.json`.
3. Jara nie wrzucasz na Vercela. Pojawi sie na stronie sam, gdy build w zakladce **Actions** bedzie zielony.

Teksty zmieniasz w `strona/index.html`: polski jest w srodku znacznika, angielski w `data-en`. Lista modulow jest w `strona/moduly.js`.

## Proba w prawdziwej grze
W zakladce **Actions** wybierz **proba** i kliknij **Run workflow**. GitHub odpali Minecrafta 1.21.11 z modem w trzech zestawach (sam mod, z ViaFabricPlus, z Sodium i Iris), wlaczy po kolei kazdy modul i zapisze zrzuty ekranu w galeziach `proba-wyniki-...`. Czerwone = cos sie wywala.

## Na komputerze
Potrzebna Java 25 (JDK).

    Windows:  .\gradlew.bat runClient
    Linux:    sh gradlew runClient

Gotowy jar: `gradlew build`, plik laduje w `build/libs/`.

## Instalacja jara
Fabric Loader dla 1.21.11, a do folderu `mods` dwa pliki: Fabric API i jar Skip Client.

## Klawisze
| Klawisz | Co robi |
| --- | --- |
| Right Shift | menu |
| Right Ctrl | przesuwanie HUD-u (kolko = rozmiar) |
| C | zoom |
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

## Jezyki
Menu, Settings: English (US), Polski, Deutsch, Espanol. Auto bierze jezyk z Minecrafta. Nazwy modulow sa wszedzie takie same, zeby configi pasowaly do siebie.

## Inne wersje serwerow
Robi to osobny mod [ViaFabricPlus](https://modrinth.com/mod/viafabricplus) (jest w folderze `mods` z GitHuba). Wersje wybierasz przyciskiem na ekranie startowym albo w Settings.

## Kosmetyki online
Zeby inni gracze ze Skip Client widzieli Twoje kosmetyki i ikone przy nicku (a Ty ich), potrzebny jest maly serwer. Jest gotowy w folderze `server` i dziala za darmo na Cloudflare:

1. Zaloz konto na dash.cloudflare.com, wejdz w **Workers & Pages**, **Create application**, **Import a repository** i wybierz to repozytorium.
2. Nazwa: `skip-client-online`, **Root directory**: `server`. Kliknij **Save and Deploy**.
3. Skopiuj adres, ktory dostaniesz (`https://skip-client-online....workers.dev`), i wklej go na GitHubie do pliku `src/main/resources/assets/skip-client/online.txt`. Od nastepnego builda kazdy, kto ma Twoj jar, jest polaczony.

Bez Cloudflare: `node node.js` w folderze `server` na wlasnym serwerze z Node 20+ i HTTPS.

Co jest wysylane: numer konta, nick i wybrane kosmetyki. Nigdy haslo, token gry, czat ani serwer, na ktorym grasz. Kazdy polaczony gracz moze pobrac liste osob online. Konto sprawdzane jest kluczem, ktory gra dostaje od Mojangu, wiec potrzebne jest konto Microsoft. Wlasne obrazki (peleryna, bron, totem z PNG) widzisz tylko Ty. Wylaczasz to modulem Skip Online.

## Configi
Klikniecie w config go wczytuje. Ikony: dyskietka zapisuje, kartki kopiuja kod dla znajomego, globus przypina config do serwera, na ktorym jestes (wczyta sie sam po wejsciu), kosz usuwa. Undo cofa ostatnie wczytanie.
