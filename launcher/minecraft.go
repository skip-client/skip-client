package main

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"log"
	"net/http"
	"os"
	"path"
	"path/filepath"
	"strings"
	"sync"
	"sync/atomic"
	"time"
)

// Minecraft prosto od Mojangu: te same pliki i foldery, z ktorych korzysta zwykly launcher, wiec on juz ich nie pobiera.
// Gre dalej wlacza launcher Minecrafta, bo to on sprawdza konto.

var (
	adresManifestu   = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
	adresZasobow     = "https://resources.download.minecraft.net/"
	adresInstalatora = "https://launcher.mojang.com/download/MinecraftInstaller.msi"
	zrodlaMojang     = []string{"https://piston-meta.mojang.com/", "https://piston-data.mojang.com/", "https://launchermeta.mojang.com/", "https://launcher.mojang.com/",
		"https://libraries.minecraft.net/", "https://resources.download.minecraft.net/", "https://maven.fabricmc.net/", "https://maven.legacyfabric.net/"}
)

// PlikGry: gdzie ma lezec w .minecraft i skad go wziac.
type PlikGry struct {
	Sciezka, Adres, Suma string
	Rozmiar              int64
}

type pobranie struct {
	ID   string `json:"id"`
	Path string `json:"path"`
	URL  string `json:"url"`
	Sha1 string `json:"sha1"`
	Size int64  `json:"size"`
}

type wersjaGry struct {
	AssetIndex pobranie            `json:"assetIndex"`
	Downloads  map[string]pobranie `json:"downloads"`
	Logging    map[string]struct {
		File pobranie `json:"file"`
	} `json:"logging"`
	Libraries []struct {
		Name      string            `json:"name"`
		URL       string            `json:"url"` // tak podaje Fabric
		Sha1      string            `json:"sha1"`
		Size      int64             `json:"size"`
		Natives   map[string]string `json:"natives"` // stare wersje: osobny jar z plikami dll
		Downloads struct {
			Artifact    pobranie            `json:"artifact"`
			Classifiers map[string]pobranie `json:"classifiers"`
		} `json:"downloads"`
		Rules []struct {
			Action string `json:"action"`
			OS     struct {
				Name string `json:"name"`
				Arch string `json:"arch"`
			} `json:"os"`
		} `json:"rules"`
	} `json:"libraries"`
}

// plik sprawdza, czy sciezka i adres sa takie, jakich sie spodziewamy.
func (p PlikGry) sprawdz() error {
	if !filepath.IsLocal(filepath.FromSlash(p.Sciezka)) || strings.ContainsAny(p.Sciezka, `\:`) || path.Clean(p.Sciezka) != p.Sciezka {
		return blad("suma", errors.New("dziwna sciezka: "+p.Sciezka))
	}
	for _, z := range zrodlaMojang {
		if strings.HasPrefix(p.Adres, z) && !strings.Contains(p.Adres, "..") {
			return nil
		}
	}
	return blad("suma", errors.New("nieznane zrodlo pliku: "+p.Adres))
}

func (w wersjaGry) biblioteki() (l []PlikGry) {
	for _, b := range w.Libraries {
		wolno := len(b.Rules) == 0
		for _, r := range b.Rules {
			if (r.OS.Name == "" || r.OS.Name == "windows") && r.OS.Arch != "x86" {
				wolno = r.Action == "allow"
			}
		}
		if !wolno {
			continue
		}
		if n := strings.ReplaceAll(b.Natives["windows"], "${arch}", "64"); n != "" {
			if a := b.Downloads.Classifiers[n]; a.URL != "" {
				l = append(l, PlikGry{"libraries/" + a.Path, a.URL, "sha1:" + a.Sha1, a.Size})
			}
		}
		if a := b.Downloads.Artifact; a.URL != "" {
			l = append(l, PlikGry{"libraries/" + a.Path, a.URL, "sha1:" + a.Sha1, a.Size})
		} else if c := strings.Split(b.Name, ":"); b.Sha1 != "" && b.URL != "" && len(c) >= 3 { // grupa:nazwa:wersja[:dodatek]
			p := strings.ReplaceAll(c[0], ".", "/") + "/" + c[1] + "/" + c[2] + "/" + strings.Join(c[1:], "-") + ".jar"
			l = append(l, PlikGry{"libraries/" + p, strings.TrimSuffix(b.URL, "/") + "/" + p, "sha1:" + b.Sha1, b.Size})
		}
	}
	return
}

func (s *Silnik) wGrze(p string) string { return filepath.Join(s.mc, filepath.FromSlash(p)) }

// jestPlik: normalnie wystarczy rozmiar (tak robi tez launcher Minecrafta), Napraw liczy sumy.
func (s *Silnik) jestPlik(p PlikGry, dokladnie bool) bool {
	i, err := os.Stat(s.wGrze(p.Sciezka))
	if err != nil || i.IsDir() || p.Rozmiar > 0 && i.Size() != p.Rozmiar {
		return false
	}
	return !dokladnie || zgadza(s.wGrze(p.Sciezka), p.Suma)
}

// opisGry daje JSON wersji: z dysku, a gdy go nie ma, z sieci.
func (s *Silnik) opisGry(ctx context.Context, dokladnie bool) (w wersjaGry, err error) {
	p := "versions/" + Gra() + "/" + Gra() + ".json"
	wczytaj := func() bool {
		b, e := os.ReadFile(s.wGrze(p))
		return e == nil && json.Unmarshal(b, &w) == nil && w.AssetIndex.URL != "" && w.Downloads["client"].URL != ""
	}
	if !dokladnie && wczytaj() {
		return w, nil
	}
	var m struct {
		Versions []pobranie `json:"versions"`
	}
	if err = pobierzJSON(ctx, adresManifestu, &m); err != nil {
		return
	}
	for _, v := range m.Versions {
		if v.ID != Gra() {
			continue
		}
		if err = s.sciagnijGry(ctx, PlikGry{p, v.URL, "sha1:" + v.Sha1, 0}, func(int64) {}); err != nil {
			return
		}
		w = wersjaGry{}
		if wczytaj() {
			return w, nil
		}
	}
	return w, blad("brak", errors.New("Mojang nie ma wersji "+Gra()))
}

func (s *Silnik) sciagnijGry(ctx context.Context, p PlikGry, postep func(int64)) (err error) {
	if err = p.sprawdz(); err != nil {
		return err
	}
	if err = os.MkdirAll(filepath.Dir(s.wGrze(p.Sciezka)), 0o755); err != nil {
		return blad("zapis", err)
	}
	for i := 0; i < 4; i++ { // przy tysiacach plikow pojedyncze potkniecie jest normalne
		var ile int64
		if err = sciagnij(ctx, p.Adres, s.wGrze(p.Sciezka), p.Suma, func(n int64) { ile += n; postep(n) }); err == nil || ctx.Err() != nil {
			return err
		}
		postep(-ile)
		var b *Blad
		if errors.As(err, &b) && (b.Kod == "zapis" || b.Kod == "zajety") {
			return err
		}
		select {
		case <-ctx.Done():
			return ctx.Err()
		case <-time.After(time.Duration(i+1) * 700 * time.Millisecond):
		}
	}
	return err
}

// plikiGry: wszystko, czego potrzebuje wybrana wersja z Fabricem.
func (s *Silnik) plikiGry(ctx context.Context, dokladnie bool) (l []PlikGry, err error) {
	w, err := s.opisGry(ctx, dokladnie)
	if err != nil {
		return nil, err
	}
	k, a := w.Downloads["client"], w.AssetIndex
	l = append(l, PlikGry{"versions/" + Gra() + "/" + Gra() + ".jar", k.URL, "sha1:" + k.Sha1, k.Size})
	l = append(l, w.biblioteki()...)
	if f := w.Logging["client"].File; f.URL != "" {
		l = append(l, PlikGry{"assets/log_configs/" + f.ID, f.URL, "sha1:" + f.Sha1, f.Size})
	}
	var fabric wersjaGry
	if b, e := os.ReadFile(filepath.Join(s.mc, "versions", idWersji(), idWersji()+".json")); e == nil && json.Unmarshal(b, &fabric) == nil {
		l = append(l, fabric.biblioteki()...)
	}
	spis := PlikGry{"assets/indexes/" + a.ID + ".json", a.URL, "sha1:" + a.Sha1, a.Size}
	if !s.jestPlik(spis, dokladnie) {
		if err := s.sciagnijGry(ctx, spis, func(int64) {}); err != nil {
			return nil, err
		}
	}
	var i struct {
		Objects map[string]struct {
			Hash string `json:"hash"`
			Size int64  `json:"size"`
		} `json:"objects"`
	}
	b, err := os.ReadFile(s.wGrze(spis.Sciezka))
	if err == nil {
		err = json.Unmarshal(b, &i)
	}
	if err != nil {
		os.Remove(s.wGrze(spis.Sciezka))
		return nil, blad("suma", err)
	}
	sa := map[string]bool{}
	for _, o := range i.Objects {
		if len(o.Hash) != 40 || sa[o.Hash] {
			continue
		}
		sa[o.Hash] = true
		p := o.Hash[:2] + "/" + o.Hash
		l = append(l, PlikGry{"assets/objects/" + p, adresZasobow + p, "sha1:" + o.Hash, o.Size})
	}
	return l, nil
}

// pobierzMinecrafta dociaga tylko to, czego brakuje.
func (s *Silnik) pobierzMinecrafta(ctx context.Context, dokladnie bool) error {
	l, err := s.plikiGry(ctx, dokladnie)
	if err != nil {
		return err
	}
	var brak []PlikGry
	var razem int64
	for _, p := range l {
		if err := p.sprawdz(); err != nil {
			return err
		}
		if !s.jestPlik(p, dokladnie) {
			brak, razem = append(brak, p), razem+p.Rozmiar
		}
	}
	if len(brak) == 0 {
		return nil
	}
	if wolne := wolneMiejsce(s.mc); wolne >= 0 && wolne < razem+300<<20 {
		return blad(fmt.Sprintf("miejsce:%d", (razem+300<<20)>>20), errors.New("za malo miejsca na dysku"))
	}
	log.Printf("Minecraft %s: do pobrania %d plikow, %d MB", Gra(), len(brak), razem>>20)
	ctx, stop := context.WithCancel(ctx)
	defer stop()
	var jest atomic.Int64
	pokaz := func() {
		j := min(razem, max(0, jest.Load()))
		s.zmien(func(x *Stan) {
			x.Etap, x.Co, x.Postep, x.Jest, x.Razem = "pobieram", "Minecraft", float64(j)/float64(max(1, razem)), j, razem
		})
	}
	pokaz()
	kolejka := make(chan PlikGry)
	var g sync.WaitGroup
	var raz sync.Once
	var pierwszy error
	for i := 0; i < 12; i++ {
		g.Add(1)
		go func() {
			defer g.Done()
			for p := range kolejka {
				if ctx.Err() != nil {
					continue
				}
				if err := s.sciagnijGry(ctx, p, func(n int64) { jest.Add(n) }); err != nil {
					raz.Do(func() { pierwszy = err; stop() })
				}
			}
		}()
	}
	koniec := make(chan bool)
	go func() {
		defer close(koniec)
		t := time.NewTicker(150 * time.Millisecond)
		defer t.Stop()
		for {
			select {
			case <-t.C:
				pokaz()
			case <-ctx.Done():
				return
			}
		}
	}()
	for _, p := range brak { // najpierw duze pliki gry, potem tysiace malych dzwiekow
		kolejka <- p
	}
	close(kolejka)
	g.Wait()
	if pierwszy == nil {
		pierwszy = ctx.Err() // gracz przerwal
	}
	stop()
	<-koniec
	s.zmien(func(x *Stan) { x.Jest, x.Razem = 0, 0 })
	return pierwszy
}

// zainstalujLauncher tylko na wyrazne klikniecie: bierze oficjalny instalator launchera Minecrafta i sprawdza jego podpis.
func (s *Silnik) zainstalujLauncher(ctx context.Context) error {
	if maLauncher(s.mc) {
		return nil
	}
	s.zmien(func(x *Stan) { x.Etap, x.Co, x.Postep = "pobieram", "Launcher Minecrafta", 0 })
	if err := os.MkdirAll(s.dane, 0o755); err != nil {
		return blad("zapis", err)
	}
	p := filepath.Join(s.dane, "MinecraftInstaller.msi")
	defer os.Remove(p)
	r, err := http.NewRequestWithContext(ctx, "HEAD", adresInstalatora, nil)
	razem := int64(0)
	if err == nil {
		if o, e := klient.Do(r); e == nil {
			razem = o.ContentLength
			o.Body.Close()
		}
	}
	var jest int64
	if err := sciagnij(ctx, adresInstalatora, p, "", func(n int64) {
		jest += n
		if razem > 0 {
			s.zmien(func(x *Stan) { x.Postep = min(1, float64(jest)/float64(razem)) })
		}
	}); err != nil {
		return err
	}
	kto, err := podpis(p)
	log.Println("instalator Minecrafta podpisal:", kto, err)
	if err != nil || !strings.HasPrefix(kto, "Mojang") && !strings.HasPrefix(kto, "Microsoft") {
		return blad("instalator", fmt.Errorf("podpis instalatora: %q %v", kto, err))
	}
	s.zmien(func(x *Stan) { x.Etap, x.Co, x.Postep = "instaluje", "", 1 })
	if err := uruchomInstalator(p); err != nil {
		return err
	}
	if !maLauncher(s.mc) {
		return blad("instalator", errors.New("po instalacji dalej nie widac launchera Minecrafta"))
	}
	return nil
}

// Tak wyglada ten plik po pierwszym wlaczeniu launchera Minecrafta. Tworzymy go tylko, gdy go nie ma.
const pusteProfile = `{
  "profiles" : {
    "skip-release" : { "created" : "1970-01-02T00:00:00.000Z", "icon" : "Grass", "lastUsed" : "1970-01-02T00:00:00.000Z", "lastVersionId" : "latest-release", "name" : "", "type" : "latest-release" }
  },
  "settings" : { "crashAssistance" : true, "enableAdvanced" : false, "enableAnalytics" : true, "enableHistorical" : false, "enableReleases" : true, "enableSnapshots" : false, "keepLauncherOpen" : false, "profileSorting" : "ByLastPlayed", "showGameLog" : false, "showMenu" : false, "soundOn" : false },
  "version" : 3
}
`

func (s *Silnik) zalozPlikiProfili() error {
	for _, n := range nazwyProfili() {
		if p := filepath.Join(s.mc, n); !istnieje(p) {
			if err := zapiszBajty(p, []byte(pusteProfile)); err != nil {
				return blad("zapis", err)
			}
		}
	}
	return nil
}
