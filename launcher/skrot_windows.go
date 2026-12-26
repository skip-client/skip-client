//go:build windows

package main

import (
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"runtime"
	"syscall"
	"unsafe"

	"golang.org/x/sys/windows"
)

// Rzeczy, ktore robi sam Windows: kosz, schowek z plikiem, skroty.

var (
	shell32  = windows.NewLazySystemDLL("shell32.dll")
	kernel32 = windows.NewLazySystemDLL("kernel32.dll")
	ole32    = windows.NewLazySystemDLL("ole32.dll")
)

func doKosza(p, _ string) error {
	u, err := windows.UTF16FromString(p)
	if err != nil {
		return blad("zapis", err)
	}
	u = append(u, 0) // lista sciezek konczy sie dwoma zerami
	o := struct {
		okno     uintptr
		co       uint32
		z, na    *uint16
		flagi    uint16
		przerwal int32
		mapa     uintptr
		tytul    *uint16
	}{co: 3, z: &u[0], flagi: 0x40 | 0x10 | 0x4 | 0x400} // kasuj, do kosza, bez pytan i okienek
	r, _, _ := shell32.NewProc("SHFileOperationW").Call(uintptr(unsafe.Pointer(&o)))
	runtime.KeepAlive(u)
	if r != 0 || o.przerwal != 0 {
		return blad("zajety", fmt.Errorf("kosz: %d", r))
	}
	return nil
}

func pokazPlik(p string) error { return otworz("explorer.exe", `/select,"`+p+`"`) }

// plikDoSchowka: Ctrl+V na Discordzie albo w folderze wkleja caly plik.
func plikDoSchowka(p string) error {
	runtime.LockOSThread()
	defer runtime.UnlockOSThread()
	u, err := windows.UTF16FromString(p)
	if err != nil {
		return err
	}
	u = append(u, 0)
	const naglowek = 20
	ile := uintptr(naglowek + 2*len(u))
	h, _, e := kernel32.NewProc("GlobalAlloc").Call(0x42, ile) // przesuwalna, wyzerowana
	if h == 0 {
		return e
	}
	a, _, e := kernel32.NewProc("GlobalLock").Call(h)
	if a == 0 {
		return e
	}
	b := unsafe.Slice((*byte)(*(*unsafe.Pointer)(unsafe.Pointer(&a))), ile)
	b[0], b[16] = naglowek, 1 // gdzie zaczynaja sie sciezki, znaki po dwa bajty
	for i, c := range u {
		b[naglowek+2*i], b[naglowek+2*i+1] = byte(c), byte(c>>8)
	}
	kernel32.NewProc("GlobalUnlock").Call(h)
	if r, _, e := user32.NewProc("OpenClipboard").Call(0); r == 0 {
		return e
	}
	defer user32.NewProc("CloseClipboard").Call()
	user32.NewProc("EmptyClipboard").Call()
	if r, _, e := user32.NewProc("SetClipboardData").Call(15, h); r == 0 { // CF_HDROP
		return e
	}
	return nil
}

func plikiSkrotow() (l []string) {
	for _, f := range []*windows.KNOWNFOLDERID{windows.FOLDERID_Desktop, windows.FOLDERID_Programs} {
		if p, err := windows.KnownFolderPath(f, 0); err == nil {
			l = append(l, filepath.Join(p, "Skip Launcher.lnk"))
		}
	}
	return
}

func zrobSkrot(lnk, cel string) error {
	runtime.LockOSThread()
	defer runtime.UnlockOSThread()
	if err := windows.CoInitializeEx(0, windows.COINIT_APARTMENTTHREADED); err == nil || errors.Is(err, syscall.Errno(1)) {
		defer windows.CoUninitialize()
	}
	id := func(s string) *windows.GUID { g, _ := windows.GUIDFromString(s); return &g }
	var link, plik unsafe.Pointer
	hr := func(r, _ uintptr, _ syscall.Errno) error {
		if int32(r) < 0 {
			return fmt.Errorf("skrot: %08x", uint32(r))
		}
		return nil
	}
	r, _, _ := ole32.NewProc("CoCreateInstance").Call(uintptr(unsafe.Pointer(id("{00021401-0000-0000-C000-000000000046}"))), 0, 1, uintptr(unsafe.Pointer(id("{000214F9-0000-0000-C000-000000000046}"))), uintptr(unsafe.Pointer(&link)))
	if int32(r) < 0 || link == nil {
		return fmt.Errorf("skrot: %08x", uint32(r))
	}
	metoda := func(o unsafe.Pointer, n int) uintptr {
		return *(*uintptr)(unsafe.Add(*(*unsafe.Pointer)(o), n*int(unsafe.Sizeof(uintptr(0)))))
	}
	defer func() { syscall.SyscallN(metoda(link, 2), uintptr(link)) }()
	t := func(s string) uintptr { p, _ := windows.UTF16PtrFromString(s); return uintptr(unsafe.Pointer(p)) }
	// kolejnosc metod w IShellLinkW: 7 opis, 9 folder, 17 ikona, 20 sciezka
	if err := errors.Join(
		hr(syscall.SyscallN(metoda(link, 20), uintptr(link), t(cel))),
		hr(syscall.SyscallN(metoda(link, 9), uintptr(link), t(filepath.Dir(cel)))),
		hr(syscall.SyscallN(metoda(link, 17), uintptr(link), t(cel), 0)),
		hr(syscall.SyscallN(metoda(link, 7), uintptr(link), t("Skip Client, Minecraft "+WersjaSkipa))),
		hr(syscall.SyscallN(metoda(link, 0), uintptr(link), uintptr(unsafe.Pointer(id("{0000010B-0000-0000-C000-000000000046}"))), uintptr(unsafe.Pointer(&plik)))),
	); err != nil {
		return err
	}
	defer func() { syscall.SyscallN(metoda(plik, 2), uintptr(plik)) }()
	if err := os.MkdirAll(filepath.Dir(lnk), 0o755); err != nil {
		return err
	}
	return hr(syscall.SyscallN(metoda(plik, 6), uintptr(plik), t(lnk), 1))
}
