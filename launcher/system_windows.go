//go:build windows

package main

import (
	"errors"
	"os"
	"path/filepath"
	"strings"
	"unsafe"

	"golang.org/x/sys/windows"
)

const paczkaSklepu = "Microsoft.4297127D64EC6_8wekyb3d8bbwe"

func folderMinecrafta() string { return filepath.Join(os.Getenv("APPDATA"), ".minecraft") }
func folderDanych() string     { return filepath.Join(os.Getenv("LOCALAPPDATA"), "SkipLauncher") }

func pamiecGB() int {
	var m struct {
		Dlugosc, Zajete                                                         uint32
		Cala, Wolna, StronyCale, StronyWolne, WirtCala, WirtWolna, WirtRozszerz uint64
	}
	m.Dlugosc = uint32(unsafe.Sizeof(m))
	if r, _, _ := windows.NewLazySystemDLL("kernel32.dll").NewProc("GlobalMemoryStatusEx").Call(uintptr(unsafe.Pointer(&m))); r == 0 {
		return 0
	}
	return int((m.Cala + 1<<29) >> 30)
}

func jezykSystemu() string {
	l, _ := windows.GetUserPreferredUILanguages(windows.MUI_LANGUAGE_NAME)
	if len(l) > 0 && !strings.HasPrefix(strings.ToLower(l[0]), "pl") {
		return "en"
	}
	return "pl"
}

// uruchomione zwraca nazwy dzialajacych programow (malymi literami).
func uruchomione() map[string]bool {
	m := map[string]bool{}
	h, err := windows.CreateToolhelp32Snapshot(windows.TH32CS_SNAPPROCESS, 0)
	if err != nil {
		return m
	}
	defer windows.CloseHandle(h)
	var p windows.ProcessEntry32
	p.Size = uint32(unsafe.Sizeof(p))
	for err = windows.Process32First(h, &p); err == nil; err = windows.Process32Next(h, &p) {
		m[strings.ToLower(windows.UTF16ToString(p.ExeFile[:]))] = true
	}
	return m
}

func launcherDziala() bool {
	u := uruchomione()
	return u["minecraftlauncher.exe"] || u["minecraft.exe"]
}

func otworz(co, arg string) error {
	c, err := windows.UTF16PtrFromString(co)
	if err != nil {
		return err
	}
	var a *uint16
	if arg != "" {
		if a, err = windows.UTF16PtrFromString(arg); err != nil {
			return err
		}
	}
	return windows.ShellExecute(0, windows.StringToUTF16Ptr("open"), c, a, nil, windows.SW_SHOWNORMAL)
}

// otworzMinecrafta: najpierw wersja, ktorej profile sa swiezsze, potem ta druga.
func otworzMinecrafta(mc string) error {
	klasyczny := ""
	for _, z := range []string{"ProgramFiles(x86)", "ProgramFiles"} {
		for _, f := range []string{"Minecraft Launcher", "Minecraft"} {
			p := filepath.Join(os.Getenv(z), f, "MinecraftLauncher.exe")
			if _, err := os.Stat(p); os.Getenv(z) != "" && err == nil && klasyczny == "" {
				klasyczny = p
			}
		}
	}
	_, err := os.Stat(filepath.Join(os.Getenv("LOCALAPPDATA"), "Packages", paczkaSklepu))
	sklep := err == nil
	a, errA := os.Stat(filepath.Join(mc, "launcher_profiles.json"))
	b, errB := os.Stat(filepath.Join(mc, "launcher_profiles_microsoft_store.json"))
	woliSklep := sklep && errB == nil && (errA != nil || klasyczny == "" || b.ModTime().After(a.ModTime()))
	if klasyczny != "" && !woliSklep {
		return otworz(klasyczny, "")
	}
	if sklep {
		return otworz("explorer.exe", `shell:AppsFolder\`+paczkaSklepu+`!Minecraft`)
	}
	return errors.New("nie znalazlem launchera Minecrafta")
}

func komunikat(tekst string) {
	t, _ := windows.UTF16PtrFromString(tekst)
	n, _ := windows.UTF16PtrFromString("Skip Launcher")
	_, _ = windows.MessageBox(0, t, n, windows.MB_OK|windows.MB_ICONINFORMATION)
}
