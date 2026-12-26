package main

import (
	"os"
	"path/filepath"
	"regexp"
	"strings"
	"time"
)

// Awaria: co poszlo nie tak przy ostatnim graniu. Czytamy raport gry albo log, nic nigdzie nie wysylamy.
type Awaria struct {
	Rodzaj string   `json:"rodzaj"` // mody, pamiec, duzoPamieci, grafika, mod, inna
	Rady   []string `json:"rady"`   // rozwiazania podane przez Fabric
	Mod    string   `json:"mod"`    // id podejrzanego moda
	Nazwa  string   `json:"nazwa"`
	Gdzie  string   `json:"gdzie"` // "polecane:<id>", "moje:<plik>" albo pusto
	Opis   string   `json:"opis"`
	Kiedy  int64    `json:"kiedy"`
	plik   string
}

var (
	zModa      = regexp.MustCompile(`from mod ([a-z][a-z0-9_-]+)`)
	zMetody    = regexp.MustCompile(`\$[a-z0-9]{6}\$([a-z][a-z0-9_-]+)\$`)
	opisRaport = regexp.MustCompile(`(?m)^Description: (.+)$`)
)

func ostatniRaport(mc string) (p string, kiedy time.Time) {
	d, _ := os.ReadDir(filepath.Join(mc, "crash-reports"))
	for _, f := range d {
		if i, err := f.Info(); err == nil && strings.HasSuffix(f.Name(), ".txt") && i.ModTime().After(kiedy) {
			p, kiedy = filepath.Join(mc, "crash-reports", f.Name()), i.ModTime()
		}
	}
	return
}

func czytajDo(p string, ile int64) string {
	f, err := os.Open(p)
	if err != nil {
		return ""
	}
	defer f.Close()
	if i, err := f.Stat(); err == nil && i.Size() > ile {
		_, _ = f.Seek(i.Size()-ile, 0)
	}
	b := make([]byte, ile)
	n := 0
	for n < len(b) {
		k, err := f.Read(b[n:])
		n += k
		if err != nil {
			break
		}
	}
	return string(b[:n])
}

// sprawdzAwarie patrzy tylko na to, co powstalo po ostatnim kliknieciu Graj i czego gracz jeszcze nie zamknal.
func (s *Silnik) sprawdzAwarie(moje []Moj) *Awaria {
	s.mu.Lock()
	od := time.UnixMilli(max(s.stan.Ust.Grane, s.stan.Ust.Widziane))
	s.mu.Unlock()
	if od.UnixMilli() <= 0 {
		return nil
	}
	p, kiedy := ostatniRaport(s.gra())
	t := ""
	if kiedy.After(od) {
		if t = czytajDo(p, 2<<20); zeSkipem() && !strings.Contains(t, "skip-client") {
			t = "" // to z innej wersji gry
		}
	}
	if t == "" { // Fabric nie wystartowal: raportu nie ma, jest tylko log
		p = filepath.Join(s.gra(), "logs", "latest.log")
		i, err := os.Stat(p)
		if err != nil || !i.ModTime().After(od) {
			return nil
		}
		kiedy = i.ModTime()
		l := czytajDo(p, 2<<20)
		if !strings.Contains(l, "Incompatible mods found") && !strings.Contains(l, "ModResolutionException") && !strings.Contains(l, "Could not execute entrypoint") {
			return nil
		}
		t = l
	}
	a := rozpoznaj(t)
	a.Kiedy, a.plik = kiedy.UnixMilli(), p
	if a.Mod != "" {
		for _, d := range katalog {
			if strings.ReplaceAll(d.ID, "-", "") == strings.ReplaceAll(strings.ReplaceAll(a.Mod, "-", ""), "_", "") || a.Mod == "voicechat" && d.ID == "simple-voice-chat" {
				a.Nazwa, a.Gdzie = d.Nazwa, "polecane:"+d.ID
			}
		}
		for _, m := range moje {
			if m.Typ == "mod" && m.Wlaczony && opisJara(filepath.Join(s.folder("moje"), m.Nazwa)).ID == a.Mod {
				a.Nazwa, a.Gdzie = m.Tytul, "moje:"+m.Nazwa
			}
		}
		if a.Nazwa == "" {
			a.Nazwa = a.Mod
		}
	}
	return &a
}

func rozpoznaj(t string) (a Awaria) {
	a.Rodzaj = "inna"
	if m := opisRaport.FindStringSubmatch(t); m != nil {
		a.Opis = przytnij(strings.TrimSpace(m[1]), 120)
	}
	switch {
	case strings.Contains(t, "Incompatible mods found") || strings.Contains(t, "ModResolutionException"):
		a.Rodzaj = "mody"
		biore := false
		for _, l := range strings.Split(t, "\n") {
			c := strings.TrimSpace(l)
			switch {
			case strings.Contains(l, "potential solution"):
				biore, a.Rady = true, nil
			case biore && strings.HasPrefix(c, "- "):
				if len(a.Rady) < 4 {
					a.Rady = append(a.Rady, przytnij(strings.TrimPrefix(c, "- "), 200))
				}
			case biore && len(a.Rady) > 0:
				biore = false
			}
		}
		return
	case strings.Contains(t, "java.lang.OutOfMemoryError"):
		a.Rodzaj = "pamiec"
		return
	case strings.Contains(t, "does not appear to support OpenGL") || strings.Contains(t, "Pixel format not accelerated") || strings.Contains(t, "WGL: "):
		a.Rodzaj = "grafika"
		return
	}
	// Slad bledu stoi przed lista modow, wiec szukamy tylko tam.
	if i := strings.Index(t, "-- System Details --"); i > 0 {
		t = t[:i]
	}
	for _, r := range []*regexp.Regexp{zModa, zMetody} {
		for _, m := range r.FindAllStringSubmatch(t, -1) {
			if !strings.HasPrefix(m[1], "fabric") && m[1] != "minecraft" && m[1] != "java" {
				a.Rodzaj, a.Mod = "mod", m[1]
				return
			}
		}
	}
	if m := regexp.MustCompile(`provided by '([a-z][a-z0-9_-]+)'`).FindStringSubmatch(t); m != nil {
		a.Rodzaj, a.Mod = "mod", m[1]
	}
	return
}

// raportDoWyslania: caly tekst bez nazwy konta Windows.
func (a *Awaria) raportDoWyslania() string {
	t := czytajDo(a.plik, 1<<20)
	return regexp.MustCompile(`(?i)([A-Z]:[\\/]Users[\\/])[^\\/\s"']+`).ReplaceAllString(t, "${1}gracz")
}

func (s *Silnik) zamknijAwarie() {
	s.zmien(func(x *Stan) {
		x.Awaria = nil
		x.Ust.Widziane = time.Now().UnixMilli()
		s.zapiszUstawienia()
	})
}
