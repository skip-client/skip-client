package main

import (
	"bytes"
	"context"
	"encoding/base64"
	"encoding/json"
	"errors"
	"image"
	"image/draw"
	"image/png"
	"io"
	"log"
	"net/url"
	"path/filepath"
	"regexp"
	"strings"
	"time"
)

// Skin gracza po nicku: publiczne dane z Mojangu, bez logowania.

var (
	adresyNickow = []string{"https://api.minecraftservices.com/minecraft/profile/lookup/name/", "https://api.mojang.com/users/profiles/minecraft/"}
	adresSesji   = "https://sessionserver.mojang.com/session/minecraft/profile/"
	adresTekstur = "https://textures.minecraft.net/texture/"
	dobryNick    = regexp.MustCompile(`^[A-Za-z0-9_]{2,16}$`)
)

func (s *Silnik) plikSkina() string { return filepath.Join(s.dane, "skin.png") }

// UstawSkin sciaga skin i zapisuje go obok ustawien. Pusty nick wraca do postaci ze strony.
func (s *Silnik) UstawSkin(ctx context.Context, nick string) error {
	nick = strings.TrimSpace(nick)
	if nick == "" {
		s.zmien(func(x *Stan) { x.Ust.Nick, x.Ust.Slim = "", false; s.zapiszUstawienia() })
		return nil
	}
	if !dobryNick.MatchString(nick) {
		return blad("nick", errors.New("zly nick: "+nick))
	}
	var g struct{ ID, Name string }
	var err error
	for _, a := range adresyNickow {
		if err = pobierzJSON(ctx, a+url.PathEscape(nick), &g); err == nil && g.ID != "" {
			break
		}
	}
	var b *Blad
	if errors.As(err, &b) && b.Kod == "brak" || err == nil && g.ID == "" {
		return blad("nick", errors.New("nie ma gracza "+nick))
	}
	if err != nil {
		return err
	}
	var p struct {
		Properties []struct{ Name, Value string }
	}
	if err := pobierzJSON(ctx, adresSesji+url.PathEscape(g.ID), &p); err != nil {
		return err
	}
	var t struct {
		Textures struct {
			Skin struct {
				URL      string `json:"url"`
				Metadata struct{ Model string }
			} `json:"SKIN"`
		} `json:"textures"`
	}
	for _, x := range p.Properties {
		if x.Name == "textures" {
			d, _ := base64.StdEncoding.DecodeString(x.Value)
			_ = json.Unmarshal(d, &t)
		}
	}
	u := t.Textures.Skin.URL
	if u == "" {
		return blad("skin", errors.New(nick+" nie ma wlasnego skina"))
	}
	skrot := u[strings.LastIndex(u, "/")+1:]
	if !regexp.MustCompile(`^[0-9a-f]{20,80}$`).MatchString(skrot) {
		return blad("serwer", errors.New("dziwny adres skina: "+u))
	}
	ctx, stop := context.WithTimeout(ctx, 20*time.Second)
	defer stop()
	o, err := zapytaj(ctx, adresTekstur+skrot)
	if err != nil {
		return err
	}
	defer o.Body.Close()
	d, err := io.ReadAll(io.LimitReader(o.Body, 1<<20))
	if err != nil {
		return blad("internet", err)
	}
	if d, err = skin64(d); err != nil {
		return blad("serwer", err)
	}
	if err := zapiszBajty(s.plikSkina(), d); err != nil {
		return blad("zapis", err)
	}
	s.zmien(func(x *Stan) {
		x.Ust.Nick, x.Ust.Slim = g.Name, t.Textures.Skin.Metadata.Model == "slim"
		x.Skin++
		s.zapiszUstawienia()
	})
	return nil
}

// skin64: stare skiny 64x32 dostaja druga reke i noge, jak w grze.
func skin64(d []byte) ([]byte, error) {
	i, err := png.Decode(bytes.NewReader(d))
	if err != nil {
		return nil, err
	}
	r := i.Bounds()
	if r.Dx() != 64 || r.Dy() != 64 && r.Dy() != 32 {
		return nil, errors.New("skin ma dziwny rozmiar")
	}
	m := image.NewNRGBA(image.Rect(0, 0, 64, 64))
	draw.Draw(m, image.Rect(0, 0, 64, r.Dy()), i, r.Min, draw.Src)
	if r.Dy() == 32 {
		lustro := func(x, y, w, h, nx, ny int) {
			for a := 0; a < w; a++ {
				for b := 0; b < h; b++ {
					m.Set(nx+w-1-a, ny+b, m.At(x+a, y+b))
				}
			}
		}
		for _, k := range [][4]int{{0, 16, 16, 48}, {40, 16, 32, 48}} { // noga, reka
			x, y, nx, ny := k[0], k[1], k[2], k[3]
			lustro(x+4, y, 4, 4, nx+4, ny)
			lustro(x+8, y, 4, 4, nx+8, ny)
			lustro(x, y+4, 4, 12, nx+8, ny+4) // boki zamieniaja sie miejscami
			lustro(x+4, y+4, 4, 12, nx+4, ny+4)
			lustro(x+8, y+4, 4, 12, nx, ny+4)
			lustro(x+12, y+4, 4, 12, nx+12, ny+4)
		}
	}
	alfa := func(x0, y0, x1, y1 int, a uint8) {
		for y := y0; y < y1; y++ {
			for x := x0; x < x1; x++ {
				c := m.NRGBAAt(x, y)
				c.A = a
				m.SetNRGBA(x, y, c)
			}
		}
	}
	// Najstarsze skiny (np. Notcha) maja czarne tlo tam, gdzie potem doszla czapka. Gra tez je wtedy wymazuje.
	if pelne := r.Dy() == 32; pelne {
		for i := 0; i < 32*32 && pelne; i++ {
			pelne = m.NRGBAAt(32+i%32, i/32).A >= 128
		}
		if pelne {
			alfa(32, 0, 64, 32, 0)
		}
	}
	// cialo pod spodem jest zawsze pelne
	alfa(0, 0, 32, 16, 255)
	alfa(0, 16, 64, 32, 255)
	alfa(16, 48, 48, 64, 255)
	var b bytes.Buffer
	err = png.Encode(&b, m)
	return b.Bytes(), err
}

// odswiezSkin: przy starcie, w tle. Gdy sie nie uda, zostaje poprzedni.
func (s *Silnik) odswiezSkin() {
	s.mu.Lock()
	n := s.stan.Ust.Nick
	s.mu.Unlock()
	if n != "" {
		if err := s.UstawSkin(context.Background(), n); err != nil {
			log.Println("skin:", err)
		}
	}
}
