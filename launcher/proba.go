//go:build proba

package main

import "os"

// Tylko do testow: wszystkie adresy na podstawiony serwer.
func init() {
	if a := os.Getenv("SKIP_PROBA"); a != "" {
		zapiszAdres = true
		adresFabric, adresStary, adresModrinth, adresGithub, zrodlaPlikow = a+"/fabric", a+"/stary", a+"/modrinth", a+"/github", []string{a + "/pliki/"}
		adresManifestu, adresZasobow, adresInstalatora, zrodlaMojang = a+"/mojang/manifest.json", a+"/mojang/zasoby/", a+"/mojang/instalator.msi", []string{a + "/mojang/"}
		adresyNickow, adresSesji, adresTekstur = []string{a + "/nick/"}, a+"/sesja/", a+"/tekstury/"
	}
}
