#!/bin/sh
# Buduje gotowe/Skip-Launcher.exe (64-bit). Potrzebne: Go 1.24 i binutils-mingw-w64-x86-64.
# Wersja do testow: sh zbuduj.sh -tags proba proba.exe
set -eu
cd "$(dirname "$0")"
x86_64-w64-mingw32-windres --preprocessor=cat --preprocessor-arg=-- zasoby.rc -O coff -o zasoby_windows_amd64.syso
mkdir -p gotowe
CGO_ENABLED=0 GOOS=windows GOARCH=amd64 go build -buildvcs=false -trimpath -ldflags "-s -w -H windowsgui" ${1:-} ${2:-} -o "gotowe/${3:-Skip-Launcher.exe}" .
ls -la gotowe
