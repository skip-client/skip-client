//go:build !windows

package main

// Tylko do testow poza Windowsem.

import (
	"log"
	"os"
	"path/filepath"
)

func folderMinecrafta() string { return filepath.Join(os.Getenv("APPDATA"), ".minecraft") }
func folderDanych() string     { return filepath.Join(os.Getenv("LOCALAPPDATA"), "SkipLauncher") }
func pamiecGB() int            { return 16 }
func jezykSystemu() string     { return "pl" }
func launcherDziala() bool     { return os.Getenv("SKIP_DZIALA") != "" }
func otworz(co, arg string) error {
	log.Println("otwieram", co, arg)
	return nil
}
func otworzMinecrafta(mc string) error { return otworz("minecraft", "") }
func komunikat(t string)               { log.Println(t) }
func maLauncher(mc string) bool {
	return len(plikiProfili(mc)) > 0 || istnieje(filepath.Join(filepath.Dir(mc), "launcher-jest"))
}
func nazwyProfili() []string {
	if maLauncher(folderMinecrafta()) {
		return []string{"launcher_profiles.json"}
	}
	return nil
}
func zamknijMinecrafta() bool   { return false }
func wolneMiejsce(string) int64 { return -1 }
func podpis(p string) (string, error) {
	b, err := os.ReadFile(p)
	return string(b), err
}
func uruchomInstalator(string) error {
	return zapiszBajty(filepath.Join(os.Getenv("APPDATA"), "launcher-jest"), []byte("1"))
}
func pokazPlik(p string) error     { return otworz(p, "") }
func plikDoSchowka(p string) error { return otworz("schowek", p) }
func doKosza(p, dane string) error {
	k := filepath.Join(dane, "kosz")
	_ = os.MkdirAll(k, 0o755)
	return os.Rename(p, filepath.Join(k, filepath.Base(p)))
}
func plikiSkrotow() []string {
	return []string{filepath.Join(os.Getenv("LOCALAPPDATA"), "Pulpit", "Skip Launcher.lnk")}
}
func zrobSkrot(lnk, cel string) error { return zapiszBajty(lnk, []byte(cel)) }
