package main

import (
	"bytes"
	"context"
	_ "embed"
	"encoding/base64"
	"encoding/json"
	"errors"
	"log"
	"os"
	"path/filepath"
	"slices"
	"strconv"
	"strings"
	"sync"
	"time"
)

const (
	WersjaLaunchera = "2.5.0"
	RepoModa        = "skip-client/skip-client"
	folderLaunchera = "skip-launcher"
)

//go:embed ikona-profilu.png
var ikonaProfilu []byte

type Dodatek struct {
	ID       string    `json:"id"`
	Nazwa    string    `json:"nazwa"`
	Opis     [2]string `json:"opis"` // pl, en
	Grupa    string    `json:"grupa"`
	Domyslny bool      `json:"-"`
	Wymaga   string    `json:"wymaga,omitempty"`
	Dociaga  string    `json:"-"` // potrzebny mod, ktorego gracz nie musi widziec
	Stary    bool      `json:"-"` // tylko na 1.8.9, a reszta wszedzie poza nia
}

var fabricAPI = Dodatek{ID: "fabric-api", Nazwa: "Fabric API"}

var katalog = []Dodatek{
	{ID: "sodium", Nazwa: "Sodium", Grupa: "fps", Domyslny: true, Opis: [2]string{"Najwięcej FPS. Zmienia sposób rysowania świata.", "The biggest FPS boost. Changes how the world is drawn."}},
	{ID: "lithium", Nazwa: "Lithium", Grupa: "fps", Domyslny: true, Opis: [2]string{"Lżejsza logika gry: moby, fizyka, chunki.", "Lighter game logic: mobs, physics, chunks."}},
	{ID: "ferrite-core", Nazwa: "FerriteCore", Grupa: "fps", Domyslny: true, Opis: [2]string{"Gra zajmuje mniej pamięci RAM.", "The game uses less RAM."}},
	{ID: "entityculling", Nazwa: "Entity Culling", Grupa: "fps", Domyslny: true, Opis: [2]string{"Nie rysuje mobów i skrzyń, których nie widać.", "Skips mobs and chests you cannot see."}},
	{ID: "immediatelyfast", Nazwa: "ImmediatelyFast", Grupa: "fps", Domyslny: true, Opis: [2]string{"Szybszy HUD, tekst i cząsteczki.", "Faster HUD, text and particles."}},
	{ID: "phosphor-legacy", Nazwa: "Phosphor", Grupa: "fps", Domyslny: true, Stary: true, Opis: [2]string{"Szybsze liczenie światła w świecie.", "Faster world lighting."}},
	{ID: "iris", Nazwa: "Iris", Grupa: "wyglad", Wymaga: "sodium", Opis: [2]string{"Shadery. Włącza też Sodium.", "Shaders. Turns Sodium on too."}},
	{ID: "viafabricplus", Nazwa: "ViaFabricPlus", Grupa: "gra", Domyslny: true, Opis: [2]string{"Wejdziesz na serwery w innych wersjach.", "Join servers on other versions."}},
	{ID: "simple-voice-chat", Nazwa: "Simple Voice Chat", Grupa: "gra", Opis: [2]string{"Rozmowy głosowe na serwerach, które to mają.", "Voice chat on servers that support it."}},
	{ID: "modmenu", Nazwa: "Mod Menu", Grupa: "gra", Dociaga: "placeholder-api", Opis: [2]string{"Lista modów w menu gry.", "A list of mods in the game menu."}},
}

type Ustawienia struct {
	Jezyk    string          `json:"jezyk"`
	Ram      int             `json:"ram"`
	Dodatki  map[string]bool `json:"dodatki"`
	Motyw    string          `json:"motyw"`
	Zamykaj  *bool           `json:"zamykaj"`  // zamknij launcher, gdy gra sie odpala
	Nick     string          `json:"nick"`     // czyj skin nosi postac
	Slim     bool            `json:"slim"`     // skin z cienszymi rekami
	Grane    int64           `json:"grane"`    // kiedy ostatnio kliknieto Graj (ms)
	Wersja   string          `json:"wersja"`   // wybrany Minecraft
	Fabric   bool            `json:"fabric"`   // czy jest na niego Fabric
	Widziane int64           `json:"widziane"` // do kiedy gracz widzial juz awarie
}

var motywy = []string{"zachod", "aurora", "ocean", "nether", "kres", "wisnia"}

// Instalacja to to, co launcher sam wlozyl do folderu mods.
type Instalacja struct {
	Loader string    `json:"loader"`
	Kiedy  time.Time `json:"kiedy"`
	Wybor  []string  `json:"wybor"`
	Pliki  []Plik    `json:"pliki"`
}

// Stan leci do okna po kazdej zmianie.
type Stan struct {
	Etap         string            `json:"etap"` // gotowy, sprawdzam, pobieram, instaluje, odpalam, odpalone, pobrane, blad
	Co           string            `json:"co"`
	Postep       float64           `json:"postep"`
	Jest         int64             `json:"jest"` // bajty, tylko przy pobieraniu gry
	Razem        int64             `json:"razem"`
	Blad         string            `json:"blad"`
	Szczegol     string            `json:"szczegol"`
	Uwagi        []string          `json:"uwagi"` // offline, restart, pominiete:Nazwa
	Skip         string            `json:"skip"`  // wersja na dysku
	Nowa         string            `json:"nowa"`  // wersja w sieci
	Wersje       map[string]string `json:"wersje"`
	Gra          string            `json:"gra"`
	ZeSkipem     bool              `json:"zeSkipem"` // czy na te wersje jest Skip Client
	Fabric       bool              `json:"fabric"`
	Gotowa       bool              `json:"gotowa"` // wybrana wersja jest juz na dysku
	Launcher     string            `json:"launcher"`
	NowyLauncher string            `json:"nowyLauncher"`
	Minecraft    bool              `json:"minecraft"` // czy jest launcher Minecrafta
	RamCaly      int               `json:"ramCaly"`
	Ust          Ustawienia        `json:"ust"`
	Dodatki      []Dodatek         `json:"dodatki"`

	Pobrania map[string]float64 `json:"pobrania"` // projekt z Modrinth -> postep
	Skin     int                `json:"skin"`     // rosnie, gdy zmienil sie plik ze skinem
	NaStale  bool               `json:"naStale"`  // jest skrot na pulpicie
	Zmiany   [2][]string        `json:"zmiany"`   // co nowego w modzie: pl, en
	Awaria   *Awaria            `json:"awaria"`
	Czas     int                `json:"czas"`   // sekundy w grze
	Serwer   string             `json:"serwer"` // ostatni serwer
}

type Silnik struct {
	mu       sync.Mutex
	stan     Stan
	zajety   bool
	sluchacz map[chan []byte]bool
	mc       string // .minecraft
	dane     string // ustawienia launchera
	bib      *Biblioteka
	spis     spisWersji         // wersje gry z sieci
	przerwij context.CancelFunc // zatrzymuje pobieranie
	zamknij  func()             // wychodzi z programu, gdy okno moze sie zamknac
}

func nowySilnik(mc, dane string) *Silnik {
	s := &Silnik{mc: mc, dane: dane, sluchacz: map[chan []byte]bool{}}
	s.bib = &Biblioteka{s: s, nowe: map[string]wersjaModrinth{}}
	ram := pamiecGB()
	u := Ustawienia{Jezyk: jezykSystemu(), Ram: 4, Dodatki: map[string]bool{}}
	if ram > 0 && ram < 8 {
		u.Ram = 2
	}
	for _, d := range katalog {
		u.Dodatki[d.ID] = d.Domyslny
	}
	if b, err := os.ReadFile(s.plikUstawien()); err == nil {
		if err := json.Unmarshal(b, &u); err != nil {
			log.Println("ustawienia:", err)
		}
	}
	s.stan = Stan{Pobrania: map[string]float64{}, Etap: "gotowy", Launcher: WersjaLaunchera, RamCaly: ram, Dodatki: katalog, Ust: u}
	s.popraw()
	wersjaTeraz.Store(s.stan.Ust.Wersja)
	s.odczytajDysk()
	return s
}

func (s *Silnik) plikUstawien() string { return filepath.Join(s.dane, "ustawienia.json") }
func (s *Silnik) folder(n ...string) string {
	return filepath.Join(append([]string{s.gra(), folderLaunchera}, n...)...)
}

// popraw trzyma ustawienia w granicach (wolane z blokada albo przed startem).
func (s *Silnik) popraw() {
	u := &s.stan.Ust
	gora := 16
	if s.stan.RamCaly > 0 {
		gora = max(2, min(16, s.stan.RamCaly-2))
	}
	u.Ram = max(2, min(gora, u.Ram))
	if u.Jezyk != "en" {
		u.Jezyk = "pl"
	}
	if u.Dodatki == nil {
		u.Dodatki = map[string]bool{}
	}
	if !dobraWersja.MatchString(u.Wersja) {
		u.Wersja = WersjaSkipa
	}
	if !slices.Contains(motywy, u.Motyw) {
		u.Motyw = motywy[0]
	}
	if u.Zamykaj == nil {
		u.Zamykaj = new(bool)
	}
	for _, d := range katalog {
		if d.Wymaga != "" && u.Dodatki[d.ID] {
			u.Dodatki[d.Wymaga] = true
		}
	}
}

func (s *Silnik) odczytajDysk() {
	s.stan.Minecraft = maLauncher(s.mc)
	s.stan.Skip, s.stan.Wersje = "", map[string]string{}
	for _, p := range s.instalacja().Pliki {
		if _, err := os.Stat(s.folder("mods", p.Nazwa)); err != nil {
			continue
		}
		s.stan.Wersje[p.Tytul] = p.Wersja
		if p.Projekt == "skip-client" {
			s.stan.Skip = p.Wersja
		}
	}
	s.stan.Gra, s.stan.ZeSkipem, s.stan.Fabric, s.stan.Dodatki = Gra(), zeSkipem(), zeSkipem() || s.stan.Ust.Fabric, dodatkiGry()
	s.stan.Gotowa = s.stan.Skip != "" || !zeSkipem()
	if !glowna() {
		s.stan.Gotowa = s.stan.Gotowa && istnieje(s.wGrze("versions/"+Gra()+"/"+Gra()+".jar")) && (!s.stan.Fabric || istnieje(s.wGrze("versions/"+idWersji()+"/"+idWersji()+".json")))
	}
	s.stan.NaStale = s.maSkrot()
	s.stan.Czas, s.stan.Serwer = s.zGry()
}

// zGry czyta to, co Skip Client zapisal po graniu: ile czasu i na jakim serwerze.
func (s *Silnik) zGry() (czas int, serwer string) {
	b, _ := os.ReadFile(filepath.Join(s.gra(), "skip-client", "czas.txt"))
	for _, l := range strings.Split(string(b), "\n") {
		k, v, _ := strings.Cut(strings.TrimSpace(l), "=")
		switch k {
		case "sekundy":
			czas, _ = strconv.Atoi(v)
		case "serwer":
			if dobryAdres.MatchString(v) {
				serwer = v
			}
		}
	}
	return
}

// SprawdzPoGrze: czy ostatnie granie skonczylo sie bledem.
func (s *Silnik) SprawdzPoGrze() {
	a := s.sprawdzAwarie(s.bib.Lista())
	s.zmien(func(x *Stan) { x.Awaria = a })
}

// zapiszUstawienia wola sie z blokada (w zmien).
func (s *Silnik) zapiszUstawienia() {
	if err := zapisz(s.plikUstawien(), s.stan.Ust); err != nil {
		log.Println("ustawienia:", err)
	}
}

// ---------- launcher na stale: kopia exe w folderze programu i skroty ----------

func (s *Silnik) exeNaStale() string { return filepath.Join(s.dane, plikLaunchera) }

func (s *Silnik) maSkrot() bool {
	for _, p := range plikiSkrotow() {
		if istnieje(p) && istnieje(s.exeNaStale()) {
			return true
		}
	}
	return false
}

func (s *Silnik) Skrot(ma bool) error {
	if !ma {
		for _, p := range plikiSkrotow() {
			if err := os.Remove(p); err != nil && !os.IsNotExist(err) {
				return blad("zapis", err)
			}
		}
	} else {
		ja, err := os.Executable()
		if err != nil {
			return blad("zapis", err)
		}
		cel := s.exeNaStale()
		if !strings.EqualFold(filepath.Clean(ja), filepath.Clean(cel)) {
			b, err := os.ReadFile(ja)
			if err == nil {
				err = zapiszBajty(cel, b)
			}
			if err != nil {
				return blad("zapis", err)
			}
		}
		for _, p := range plikiSkrotow() {
			if err := zrobSkrot(p, cel); err != nil {
				return blad("zapis", err)
			}
		}
	}
	s.zmien(func(x *Stan) { x.NaStale = s.maSkrot() })
	return nil
}

func (s *Silnik) instalacja() Instalacja { return instalacjaZ(s.folder()) }

func instalacjaZ(folder string) (i Instalacja) {
	if b, err := os.ReadFile(filepath.Join(folder, "instalacja.json")); err == nil {
		_ = json.Unmarshal(b, &i)
	}
	return
}

// zmien poprawia stan i rozsyla go do okna.
func (s *Silnik) zmien(f func(*Stan)) {
	s.mu.Lock()
	defer s.mu.Unlock()
	f(&s.stan)
	b, _ := json.Marshal(s.stan)
	for k := range s.sluchacz {
		select {
		case k <- b:
		default: // okno nie nadaza: wyrzucamy stary stan, wazny jest tylko najnowszy
			select {
			case <-k:
			default:
			}
			select {
			case k <- b:
			default:
			}
		}
	}
}

func (s *Silnik) sluchaj() (chan []byte, func()) {
	k := make(chan []byte, 1)
	s.mu.Lock()
	b, _ := json.Marshal(s.stan)
	k <- b
	s.sluchacz[k] = true
	s.mu.Unlock()
	return k, func() { s.mu.Lock(); delete(s.sluchacz, k); s.mu.Unlock() }
}

func (s *Silnik) ustaw(u Ustawienia) {
	s.zmien(func(x *Stan) {
		if u.Jezyk != "" {
			x.Ust.Jezyk = u.Jezyk
		}
		if u.Ram != 0 {
			x.Ust.Ram = u.Ram
		}
		if u.Motyw != "" {
			x.Ust.Motyw = u.Motyw
		}
		if u.Zamykaj != nil {
			x.Ust.Zamykaj = u.Zamykaj
		}
		nowe := map[string]bool{}
		for k, v := range x.Ust.Dodatki {
			nowe[k] = v
		}
		for _, d := range katalog {
			v, jest := u.Dodatki[d.ID]
			if !jest {
				continue
			}
			nowe[d.ID] = v
			if !v { // wylaczenie Sodium wylacza tez Iris
				for _, e := range katalog {
					if e.Wymaga == d.ID {
						nowe[e.ID] = false
					}
				}
			}
		}
		x.Ust.Dodatki = nowe
		s.popraw()
		s.zapiszUstawienia()
	})
}

func zapisz(sciezka string, co any) error {
	var b bytes.Buffer
	e := json.NewEncoder(&b)
	e.SetEscapeHTML(false)
	e.SetIndent("", "  ")
	if err := e.Encode(co); err != nil {
		return err
	}
	return zapiszBajty(sciezka, b.Bytes())
}

func zapiszBajty(sciezka string, b []byte) error {
	if stare, err := os.ReadFile(sciezka); err == nil && bytes.Equal(stare, b) {
		return nil
	}
	if err := os.MkdirAll(filepath.Dir(sciezka), 0o755); err != nil {
		return err
	}
	if err := os.WriteFile(sciezka+".nowy", b, 0o644); err != nil {
		return err
	}
	return os.Rename(sciezka+".nowy", sciezka)
}

// praca pilnuje, zeby dwie rzeczy nie dzialy sie naraz.
func (s *Silnik) praca(f func(context.Context) error) bool {
	s.mu.Lock()
	if s.zajety {
		s.mu.Unlock()
		return false
	}
	s.zajety = true
	ctx, stop := context.WithCancel(context.Background())
	s.przerwij = stop
	s.mu.Unlock()
	go func() {
		defer stop()
		s.zmien(func(x *Stan) {
			x.Etap, x.Co, x.Postep, x.Blad, x.Szczegol, x.Uwagi, x.Jest, x.Razem = "sprawdzam", "", 0, "", "", nil, 0, 0
		})
		err := f(ctx)
		if err != nil && ctx.Err() != nil {
			err = blad("przerwane", errors.New("przerwane przez gracza"))
		}
		if err != nil {
			log.Println("blad:", err)
		}
		s.mu.Lock()
		s.zajety = false
		s.mu.Unlock()
		s.zmien(func(x *Stan) {
			if err != nil {
				x.Etap, x.Blad, x.Szczegol = "blad", "inny", err.Error()
				var b *Blad
				if errors.As(err, &b) {
					x.Blad = b.Kod
				}
			}
			s.odczytajDysk()
		})
	}()
	return true
}

func (s *Silnik) uwaga(u string) { s.zmien(func(x *Stan) { x.Uwagi = append(x.Uwagi, u) }) }

// sprawdzNowa: przy starcie, zeby okno wiedzialo o aktualizacji. Bez internetu po prostu nic nie mowi.
func (s *Silnik) sprawdzNowa() {
	if p, z, err := najnowszySkip(context.Background()); err == nil {
		s.zmien(func(x *Stan) { x.Nowa, x.Zmiany = p.Wersja, z })
	} else {
		log.Println("nowa wersja:", err)
	}
}

// Graj: mody, wersja Fabrica, profil i start launchera Minecrafta. Z adresem gra sama wejdzie na serwer.
func (s *Silnik) Graj(serwer string) bool {
	return s.praca(func(ctx context.Context) error { return s.graj(ctx, serwer) })
}

// ZLauncherem: gracz sam kliknal, ze chce tez launcher Minecrafta.
func (s *Silnik) ZLauncherem() bool {
	return s.praca(func(ctx context.Context) error {
		if err := s.zainstalujLauncher(ctx); err != nil {
			return err
		}
		return s.graj(ctx, "")
	})
}

func (s *Silnik) graj(ctx context.Context, serwer string) error {
	if err := s.zainstaluj(ctx, false); err != nil {
		return err
	}
	if !maLauncher(s.mc) { // gra i mody sa na dysku, ale nie ma czym sie zalogowac
		s.zmien(func(x *Stan) { x.Etap, x.Co, x.Postep = "pobrane", "", 1 })
		return nil
	}
	if err := s.wejdz(serwer); err != nil {
		return err
	}
	s.zmien(func(x *Stan) { x.Etap, x.Co, x.Postep = "odpalam", "", 1 })
	// Wlaczony launcher Minecrafta nadpisalby nam profile przy zamykaniu, wiec najpierw go zamykamy. Samej gry to nie rusza.
	zmiana, err := s.profil(true)
	if err != nil {
		return err
	}
	dzialal := launcherDziala()
	if zmiana && dzialal && zamknijMinecrafta() {
		dzialal = false
	}
	nowy, err := s.profil(false)
	if err != nil {
		return err
	}
	if err := otworzMinecrafta(s.mc); err != nil {
		return blad("start", err)
	}
	if nowy && dzialal {
		s.uwaga("restart")
	}
	zamknac := false
	s.zmien(func(x *Stan) {
		x.Etap, x.Awaria = "odpalone", nil
		x.Ust.Grane = time.Now().UnixMilli()
		s.zapiszUstawienia()
		zamknac = *x.Ust.Zamykaj && len(x.Uwagi) == 0
	})
	if zamknac && s.zamknij != nil {
		time.AfterFunc(2*time.Second, s.zamknij)
	}
	return nil
}

// Odswiez sprawdza, czy w miedzyczasie pojawil sie launcher Minecrafta.
func (s *Silnik) Odswiez() {
	s.zmien(func(*Stan) {
		if !s.zajety {
			s.odczytajDysk()
		}
	})
}

// Napraw wyrzuca pobrane mody i sciaga je od nowa.
func (s *Silnik) Napraw() bool {
	return s.praca(func(ctx context.Context) error {
		for _, p := range s.instalacja().Pliki {
			if bezpiecznaNazwa(p.Nazwa, ".jar") {
				if err := os.Remove(s.folder("mods", p.Nazwa)); err != nil && !os.IsNotExist(err) {
					return blad("zajety", err)
				}
			}
		}
		os.Remove(s.folder("instalacja.json"))
		if err := s.zainstaluj(ctx, true); err != nil {
			return err
		}
		s.zmien(func(x *Stan) { x.Etap, x.Co = "gotowy", "naprawione" })
		return nil
	})
}

// Usun zabiera profil, wersje i pobrane mody. Swiaty, configi i folder z modami gracza zostaja.
func (s *Silnik) Usun() bool {
	return s.praca(func(context.Context) error {
		for _, plik := range plikiProfili(s.mc) {
			if _, err := zmienProfile(plik, "", nil, false); err != nil {
				return blad("zapis", err)
			}
		}
		for _, f := range s.foldery() {
			f = filepath.Join(f, folderLaunchera)
			for _, p := range instalacjaZ(f).Pliki {
				if bezpiecznaNazwa(p.Nazwa, ".jar") {
					if err := os.Remove(filepath.Join(f, "mods", p.Nazwa)); err != nil && !os.IsNotExist(err) {
						return blad("zajety", err)
					}
				}
			}
			os.Remove(filepath.Join(f, "instalacja.json"))
		}
		d, _ := os.ReadDir(filepath.Join(s.mc, "versions"))
		for _, w := range d {
			if n := w.Name(); n == "skip-client-"+WersjaSkipa || strings.HasPrefix(n, "skip-fabric-") {
				for _, k := range []string{".json", ".jar"} {
					os.Remove(filepath.Join(s.mc, "versions", n, n+k))
				}
				os.Remove(filepath.Join(s.mc, "versions", n)) // tylko gdy pusty
			}
		}
		s.zmien(func(x *Stan) { x.Etap, x.Co = "gotowy", "usuniete" })
		return nil
	})
}

// dodatkiGry: to z katalogu, co jest na wybrana wersje.
func dodatkiGry() (l []Dodatek) {
	for _, d := range katalog {
		if d.Stary == stara() {
			l = append(l, d)
		}
	}
	return
}

func (s *Silnik) wybrane() (d []Dodatek, id []string) {
	s.mu.Lock()
	defer s.mu.Unlock()
	if !stara() { // Skip Client na 1.8.9 ma wszystko w sobie
		d = append(d, fabricAPI)
	}
	for _, k := range dodatkiGry() {
		if s.stan.Ust.Dodatki[k.ID] {
			d, id = append(d, k), append(id, k.ID)
			if k.Dociaga != "" {
				d = append(d, Dodatek{ID: k.Dociaga, Nazwa: k.Dociaga})
			}
		}
	}
	return
}

func (s *Silnik) zainstaluj(ctx context.Context, dokladnie bool) error {
	s.zmien(func(*Stan) { s.odczytajDysk() })
	if err := s.zalozPlikiProfili(); err != nil {
		return err
	}
	if err := s.przygotujFolder(); err != nil {
		return err
	}
	s.zmien(func(x *Stan) { x.Etap, x.Co, x.Postep, x.Minecraft = "sprawdzam", "", 0, maLauncher(s.mc) })
	if err := s.zainstalujMody(ctx); err != nil {
		return err
	}
	return s.pobierzMinecrafta(ctx, dokladnie)
}

func (s *Silnik) zainstalujMody(ctx context.Context) error {
	if !s.fabric() {
		return nil // sam Minecraft
	}
	mods := s.folder("mods")
	for _, f := range []string{mods, s.folder("moje")} {
		if err := os.MkdirAll(f, 0o755); err != nil {
			return blad("zapis", err)
		}
	}
	stara := s.instalacja()
	wybrane, id := s.wybrane()

	pliki, loader, err := s.sprawdzSiec(ctx, wybrane)
	if err != nil {
		// Bez internetu gramy na tym, co juz jest, o ile wszystko lezy na miejscu.
		var b *Blad
		if errors.As(err, &b) && (b.Kod == "internet" || b.Kod == "serwer") && s.kompletna(stara) {
			log.Println("gram bez sprawdzania:", err)
			s.uwaga("offline")
			return nil
		}
		return err
	}

	var brakuje []Plik
	var razem, jest int64
	for _, p := range pliki {
		if !zgadza(filepath.Join(mods, p.Nazwa), p.Suma) {
			brakuje = append(brakuje, p)
			razem += p.Rozmiar
		}
	}
	for _, p := range brakuje {
		s.zmien(func(x *Stan) { x.Etap, x.Co = "pobieram", p.Tytul })
		ostatnio := time.Time{}
		err := pobierzPlik(ctx, p, ".jar", mods, func(n int64) {
			jest += n
			if time.Since(ostatnio) > 80*time.Millisecond {
				ostatnio = time.Now()
				s.zmien(func(x *Stan) { x.Postep = min(1, float64(jest)/float64(max(1, razem))) })
			}
		})
		if err != nil {
			return err
		}
		if p.Projekt == "skip-client" && !toSkip(filepath.Join(mods, p.Nazwa)) {
			os.Remove(filepath.Join(mods, p.Nazwa))
			return blad("suma", errors.New("pobrany plik nie jest Skip Clientem"))
		}
	}
	if err := s.sprzataj(mods, pliki, stara); err != nil {
		return err
	}
	s.bib.Podwojne(pliki)
	if err := zapisz(s.folder("instalacja.json"), Instalacja{loader, time.Now(), id, pliki}); err != nil {
		return blad("zapis", err)
	}
	return nil
}

func (s *Silnik) kompletna(i Instalacja) bool {
	if len(i.Pliki) == 0 {
		return false
	}
	for _, p := range i.Pliki {
		if !zgadza(s.folder("mods", p.Nazwa), p.Suma) {
			return false
		}
	}
	_, err := os.Stat(filepath.Join(s.mc, "versions", idWersji(), idWersji()+".json"))
	return err == nil
}

// sprzataj: stare wersje modow kasujemy, a jary wrzucone tu przez gracza przenosimy do jego folderu.
func (s *Silnik) sprzataj(mods string, pliki []Plik, stara Instalacja) error {
	ma, nasze := map[string]bool{}, map[string]bool{}
	for _, p := range pliki {
		ma[strings.ToLower(p.Nazwa)] = true
	}
	for _, p := range stara.Pliki {
		nasze[strings.ToLower(p.Nazwa)] = true
	}
	lista, err := os.ReadDir(mods)
	if err != nil {
		return blad("zapis", err)
	}
	for _, f := range lista {
		n := strings.ToLower(f.Name())
		if f.IsDir() || ma[n] {
			continue
		}
		skad := filepath.Join(mods, f.Name())
		switch {
		case strings.HasSuffix(n, ".part"), nasze[n]:
			err = os.Remove(skad)
		case strings.HasSuffix(n, ".jar"):
			err = os.Rename(skad, s.folder("moje", f.Name()))
		}
		if err != nil {
			return blad("zajety", err)
		}
	}
	return nil
}

func (s *Silnik) sprawdzSiec(ctx context.Context, wybrane []Dodatek) ([]Plik, string, error) {
	var pliki []Plik
	if zeSkipem() {
		skip, zmiany, err := najnowszySkip(ctx)
		if err != nil {
			return nil, "", err
		}
		s.zmien(func(x *Stan) { x.Nowa, x.Zmiany = skip.Wersja, zmiany })
		pliki = append(pliki, skip)
	}
	loader, err := s.wersjaFabric(ctx)
	if err != nil {
		return nil, "", err
	}
	reszta, err := rozwiaz(ctx, wybrane, func(d Dodatek, err error) {
		log.Println("pomijam:", err)
		s.uwaga("pominiete:" + d.Nazwa)
	})
	if err != nil {
		return nil, "", err
	}
	return append(pliki, reszta...), loader, nil
}

// Sciezki sa wzgledem folderu gry, wiec spacje i polskie litery w nazwie konta nic nie psuja.
var folderyModow = []string{"-Dfabric.modsFolder=" + folderLaunchera + "/mods", "-Dfabric.addMods=" + folderLaunchera + "/moje"}

// wersjaFabric zapisuje wlasna wersje gry: Fabric, ktory czyta mody z naszego folderu, a nie ze zwyklego mods.
func (s *Silnik) wersjaFabric(ctx context.Context) (string, error) {
	var l []struct {
		Loader struct {
			Version string `json:"version"`
			Stable  bool   `json:"stable"`
		} `json:"loader"`
	}
	baza := adresFabric
	if stara() {
		baza = adresStary
	}
	baza += "/v2/versions/loader/" + Gra()
	if err := pobierzJSON(ctx, baza, &l); err != nil {
		return "", err
	}
	if len(l) == 0 {
		return "", blad("brak", errors.New("Fabric nie ma wersji na "+Gra()))
	}
	loader := l[0].Loader.Version
	for _, x := range l {
		if x.Loader.Stable {
			loader = x.Loader.Version
			break
		}
	}
	var w map[string]any
	if err := pobierzJSON(ctx, baza+"/"+loader+"/profile/json", &w); err != nil {
		return "", err
	}
	if w["inheritsFrom"] != Gra() || w["mainClass"] == nil || w["libraries"] == nil {
		return "", blad("serwer", errors.New("dziwna odpowiedz Fabrica"))
	}
	w["id"] = idWersji()
	if !stara() { // tak stara gra nie zna jeszcze "arguments", wiec tam foldery ida w profilu
		arg, _ := w["arguments"].(map[string]any)
		if arg == nil {
			arg = map[string]any{}
		}
		jvm, _ := arg["jvm"].([]any)
		for _, f := range folderyModow {
			jvm = append(jvm, f)
		}
		arg["jvm"] = jvm
		w["arguments"] = arg
	}
	if err := zapisz(filepath.Join(s.mc, "versions", idWersji(), idWersji()+".json"), w); err != nil {
		return "", blad("zapis", err)
	}
	return loader, nil
}

// ---------- profil w launcherze Minecrafta ----------

func plikiProfili(mc string) (l []string) {
	for _, n := range []string{"launcher_profiles.json", "launcher_profiles_microsoft_store.json"} {
		p := filepath.Join(mc, n)
		if i, err := os.Stat(p); err == nil && !i.IsDir() {
			l = append(l, p)
		}
	}
	return
}

// profil dopisuje nas do launchera Minecrafta. Na probe tylko mowi, czy bylaby zmiana.
func (s *Silnik) profil(naProbe bool) (nowy bool, err error) {
	s.mu.Lock()
	ram := s.stan.Ust.Ram
	s.mu.Unlock()
	teraz := time.Now().UTC().Format("2006-01-02T15:04:05.000Z")
	p := map[string]any{
		"name": "Skip Client", "type": "custom", "lastVersionId": idWersji(), "created": teraz, "lastUsed": teraz,
		"icon": "data:image/png;base64," + base64.StdEncoding.EncodeToString(ikonaProfilu),
		// jak domyslne w launcherze, tylko z wybrana pamiecia
		"javaArgs": "-Xmx" + strconv.Itoa(ram) + "G -XX:+UnlockExperimentalVMOptions -XX:+UseG1GC -XX:G1NewSizePercent=20 -XX:G1ReservePercent=20 -XX:MaxGCPauseMillis=50 -XX:G1HeapRegionSize=32M",
	}
	if !glowna() {
		p["name"], p["gameDir"] = "Minecraft "+Gra(), s.gra()
		if zeSkipem() {
			p["name"] = "Skip Client " + Gra()
		}
		if stara() {
			p["javaArgs"] = p["javaArgs"].(string) + " " + strings.Join(folderyModow, " ")
		}
		if !s.fabric() {
			p["lastVersionId"] = Gra()
		}
	}
	for _, plik := range plikiProfili(s.mc) {
		z, err := zmienProfile(plik, kluczProfilu(), p, naProbe)
		if err != nil {
			return false, blad("profil", err)
		}
		nowy = nowy || z
	}
	return nowy, nil
}

// zmienProfile dopisuje albo usuwa (nil) tylko nasz wpis. Mowi, czy zmienilo sie cos waznego.
func zmienProfile(plik, klucz string, p map[string]any, naProbe bool) (bool, error) {
	b, err := os.ReadFile(plik)
	if err != nil {
		return false, err
	}
	var w map[string]any
	d := json.NewDecoder(bytes.NewReader(bytes.TrimPrefix(b, []byte("\xef\xbb\xbf"))))
	d.UseNumber()
	if err := d.Decode(&w); err != nil {
		return false, err // zepsutego pliku nie nadpisujemy
	}
	if w == nil {
		w = map[string]any{}
	}
	profile, _ := w["profiles"].(map[string]any)
	if profile == nil {
		profile = map[string]any{}
	}
	stary, byl := profile[klucz].(map[string]any)
	zmiana := !byl
	if p == nil { // zabieramy wszystkie nasze
		zmiana = false
		for k := range profile {
			if nasz(k) {
				delete(profile, k)
				zmiana = true
			}
		}
		if !zmiana {
			return false, nil
		}
	} else {
		nowy := map[string]any{}
		for k, v := range stary { // to, co gracz sam ustawil w profilu, zostaje (np. rozdzielczosc)
			nowy[k] = v
		}
		for k, v := range p {
			if k == "created" && byl {
				continue
			}
			if k != "lastUsed" && nowy[k] != v {
				zmiana = true
			}
			nowy[k] = v
		}
		profile[klucz] = nowy
	}
	w["profiles"] = profile
	if naProbe {
		return zmiana, nil
	}
	kopia := strings.TrimSuffix(plik, ".json") + ".skip-kopia.json"
	if _, err := os.Stat(kopia); os.IsNotExist(err) {
		if err := os.WriteFile(kopia, b, 0o644); err != nil {
			return false, err
		}
	}
	return zmiana, zapisz(plik, w)
}
