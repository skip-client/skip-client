package main

import (
	"archive/zip"
	"errors"
	"io"
	"io/fs"
	"log"
	"os"
	"path"
	"path/filepath"
	"sort"
	"strings"
	"time"
)

// Kopie ustawien: opcje gry, serwery, configi modow i folder skip-client. Swiatow i modow tu nie ma.

type Kopia struct {
	Nazwa   string `json:"nazwa"`
	Kiedy   int64  `json:"kiedy"`
	Rozmiar int64  `json:"rozmiar"`
	Sama    bool   `json:"sama"` // zrobiona automatycznie przed przywroceniem
}

var (
	plikiKopii   = []string{"options.txt", "servers.dat"}
	folderyKopii = []string{"config", "skip-client"}
	bezKopii     = []string{"skip-client/music/", "skip-client/wejdz.txt", "skip-client/czas.txt"}
)

func (s *Silnik) Kopie() []Kopia {
	l := []Kopia{}
	d, _ := os.ReadDir(s.folder("kopie"))
	for _, f := range d {
		if i, err := f.Info(); err == nil && !f.IsDir() && bezpiecznaNazwa(f.Name(), ".zip") {
			l = append(l, Kopia{f.Name(), i.ModTime().UnixMilli(), i.Size(), strings.HasPrefix(f.Name(), "przed-")})
		}
	}
	sort.Slice(l, func(i, j int) bool { return l[i].Kiedy > l[j].Kiedy })
	return l
}

func (s *Silnik) ZrobKopie(poczatek string) error {
	pliki := []string{}
	for _, p := range plikiKopii {
		if istnieje(filepath.Join(s.gra(), p)) {
			pliki = append(pliki, p)
		}
	}
	for _, f := range folderyKopii {
		_ = filepath.WalkDir(filepath.Join(s.gra(), f), func(p string, d fs.DirEntry, err error) error {
			if err != nil || !d.Type().IsRegular() {
				return nil
			}
			w, err := filepath.Rel(s.gra(), p)
			if err != nil {
				return nil
			}
			w = filepath.ToSlash(w)
			for _, b := range bezKopii {
				if strings.HasPrefix(w, b) {
					return nil
				}
			}
			if i, err := d.Info(); err == nil && i.Size() < 20<<20 && len(pliki) < 20000 {
				pliki = append(pliki, w)
			}
			return nil
		})
	}
	if len(pliki) == 0 {
		return blad("pusto", errors.New("nie ma jeszcze czego kopiowac"))
	}
	if err := os.MkdirAll(s.folder("kopie"), 0o755); err != nil {
		return blad("zapis", err)
	}
	cel := s.folder("kopie", poczatek+time.Now().Format("2006-01-02_15-04-05")+".zip")
	f, err := os.Create(cel + ".part")
	if err != nil {
		return blad("zapis", err)
	}
	defer os.Remove(cel + ".part")
	z := zip.NewWriter(f)
	for _, p := range pliki {
		if err = dopiszDoZipa(z, filepath.Join(s.gra(), filepath.FromSlash(p)), p); err != nil {
			break
		}
	}
	if e := z.Close(); err == nil {
		err = e
	}
	if e := f.Close(); err == nil {
		err = e
	}
	if err == nil {
		err = os.Rename(cel+".part", cel)
	}
	if err != nil {
		return blad("zapis", err)
	}
	return nil
}

func dopiszDoZipa(z *zip.Writer, skad, nazwa string) error {
	f, err := os.Open(skad)
	if err != nil {
		log.Println("kopia bez pliku:", err) // np. gra wlasnie go trzyma
		return nil
	}
	defer f.Close()
	h := &zip.FileHeader{Name: nazwa, Method: zip.Deflate, Modified: time.Now()}
	w, err := z.CreateHeader(h)
	if err != nil {
		return err
	}
	_, err = io.Copy(w, f)
	return err
}

// Przywroc wypakowuje kopie na miejsce. Przedtem robi kopie tego, co jest teraz.
func (s *Silnik) Przywroc(nazwa string) error {
	p := s.folder("kopie", nazwa)
	if !bezpiecznaNazwa(nazwa, ".zip") || !istnieje(p) {
		return blad("brak", errors.New("nie ma kopii "+nazwa))
	}
	z, err := zip.OpenReader(p)
	if err != nil {
		return blad("kopia", err)
	}
	defer z.Close()
	dobre := func(n string) bool {
		if n != path.Clean(n) || !filepath.IsLocal(filepath.FromSlash(n)) || strings.ContainsAny(n, `\:`) {
			return false
		}
		for _, x := range plikiKopii {
			if n == x {
				return true
			}
		}
		for _, x := range folderyKopii {
			if strings.HasPrefix(n, x+"/") {
				return true
			}
		}
		return false
	}
	var razem uint64
	for _, f := range z.File {
		razem += f.UncompressedSize64
		if !f.FileInfo().IsDir() && !dobre(f.Name) {
			return blad("kopia", errors.New("w kopii jest obcy plik: "+f.Name))
		}
	}
	if razem > 2<<30 {
		return blad("kopia", errors.New("za duza kopia"))
	}
	if err := s.ZrobKopie("przed-przywroceniem-"); err != nil {
		var b *Blad
		if !errors.As(err, &b) || b.Kod != "pusto" {
			return err
		}
	}
	for _, f := range z.File {
		if f.FileInfo().IsDir() {
			continue
		}
		r, err := f.Open()
		if err != nil {
			return blad("kopia", err)
		}
		d, err := io.ReadAll(io.LimitReader(r, 64<<20))
		r.Close()
		if err != nil {
			return blad("kopia", err)
		}
		if err := zapiszBajty(filepath.Join(s.gra(), filepath.FromSlash(f.Name)), d); err != nil {
			return blad("zajety", err)
		}
	}
	return nil
}

func (s *Silnik) UsunKopie(nazwa string) error {
	if !bezpiecznaNazwa(nazwa, ".zip") {
		return blad("brak", errors.New("dziwna nazwa"))
	}
	return doKosza(s.folder("kopie", nazwa), s.dane)
}
