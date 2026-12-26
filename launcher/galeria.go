package main

import (
	"bytes"
	"crypto/sha256"
	"encoding/hex"
	"errors"
	"image"
	"image/color"
	"image/jpeg"
	"image/png"
	"os"
	"path/filepath"
	"sort"
	"strconv"
	"sync"
	"time"
)

type Screen struct {
	Nazwa string `json:"nazwa"`
	Kiedy int64  `json:"kiedy"` // ms
}

func (s *Silnik) folderScreenow() string { return filepath.Join(s.gra(), "screenshots") }

func (s *Silnik) Screeny() []Screen {
	l := []Screen{}
	d, _ := os.ReadDir(s.folderScreenow())
	for _, f := range d {
		if i, err := f.Info(); err == nil && !f.IsDir() && bezpiecznaNazwa(f.Name(), ".png") {
			l = append(l, Screen{f.Name(), i.ModTime().UnixMilli()})
		}
	}
	sort.Slice(l, func(i, j int) bool { return l[i].Kiedy > l[j].Kiedy })
	return l
}

func (s *Silnik) screen(nazwa string) (string, error) {
	p := filepath.Join(s.folderScreenow(), nazwa)
	if !bezpiecznaNazwa(nazwa, ".png") || !istnieje(p) {
		return "", errors.New("nie ma takiego screena")
	}
	return p, nil
}

var rysownicy = make(chan bool, 3) // duze PNG zajmuja sporo pamieci, wiec po trzy naraz
var mapaMini sync.Mutex

// Miniatura szerokosci 480 px, trzymana na dysku, zeby galeria otwierala sie od razu.
func (s *Silnik) Miniatura(nazwa string) ([]byte, error) {
	p, err := s.screen(nazwa)
	if err != nil {
		return nil, err
	}
	i, err := os.Stat(p)
	if err != nil {
		return nil, err
	}
	h := sha256.Sum256([]byte(nazwa + strconv.FormatInt(i.ModTime().UnixNano(), 10) + strconv.FormatInt(i.Size(), 10)))
	mini := filepath.Join(s.dane, "miniatury", hex.EncodeToString(h[:12])+".jpg")
	if b, err := os.ReadFile(mini); err == nil {
		now := time.Now()
		_ = os.Chtimes(mini, now, now)
		return b, nil
	}
	rysownicy <- true
	defer func() { <-rysownicy }()
	f, err := os.Open(p)
	if err != nil {
		return nil, err
	}
	defer f.Close()
	k, err := png.DecodeConfig(f)
	if err != nil || k.Width*k.Height > 80_000_000 {
		return nil, errors.New("tego obrazka nie pomniejsze")
	}
	_, _ = f.Seek(0, 0)
	o, err := png.Decode(f)
	if err != nil {
		return nil, err
	}
	var b bytes.Buffer
	if err := jpeg.Encode(&b, zmniejsz(o, 480), &jpeg.Options{Quality: 82}); err != nil {
		return nil, err
	}
	_ = zapiszBajty(mini, b.Bytes())
	return b.Bytes(), nil
}

// zmniejsz usrednia piksele, wiec miniatury nie sa poszarpane.
func zmniejsz(o image.Image, szer int) image.Image {
	r := o.Bounds()
	if r.Dx() <= szer {
		return o
	}
	wys := max(1, r.Dy()*szer/r.Dx())
	m := image.NewRGBA(image.Rect(0, 0, szer, wys))
	piksel := func(x, y int) (uint32, uint32, uint32) {
		c, d, e, _ := o.At(x, y).RGBA()
		return c >> 8, d >> 8, e >> 8
	}
	switch q := o.(type) {
	case *image.NRGBA:
		piksel = func(x, y int) (uint32, uint32, uint32) {
			i := q.PixOffset(x, y)
			return uint32(q.Pix[i]), uint32(q.Pix[i+1]), uint32(q.Pix[i+2])
		}
	case *image.RGBA:
		piksel = func(x, y int) (uint32, uint32, uint32) {
			i := q.PixOffset(x, y)
			return uint32(q.Pix[i]), uint32(q.Pix[i+1]), uint32(q.Pix[i+2])
		}
	}
	for y := 0; y < wys; y++ {
		y0, y1 := r.Min.Y+y*r.Dy()/wys, r.Min.Y+(y+1)*r.Dy()/wys
		for x := 0; x < szer; x++ {
			x0, x1 := r.Min.X+x*r.Dx()/szer, r.Min.X+(x+1)*r.Dx()/szer
			var a, b, c, n uint32
			for j := y0; j < max(y1, y0+1); j++ {
				for i := x0; i < max(x1, x0+1); i++ {
					p, q, s := piksel(i, j)
					a, b, c, n = a+p, b+q, c+s, n+1
				}
			}
			m.SetRGBA(x, y, color.RGBA{uint8(a / n), uint8(b / n), uint8(c / n), 255})
		}
	}
	return m
}

// sprzatajMiniatury: po miesiacu bez ogladania ida precz.
func (s *Silnik) sprzatajMiniatury() {
	mapaMini.Lock()
	defer mapaMini.Unlock()
	f := filepath.Join(s.dane, "miniatury")
	d, _ := os.ReadDir(f)
	for _, x := range d {
		if i, err := x.Info(); err == nil && time.Since(i.ModTime()) > 30*24*time.Hour {
			os.Remove(filepath.Join(f, x.Name()))
		}
	}
}
