#!/usr/bin/env bash
# Spisuje, jak wygladaja w danej wersji gry klasy, z ktorych korzysta Skip Client. $1 = gdzie zapisac, potem dodatkowe klasy
cp=$(cat build/cp.txt); cel=$1; shift; : > "$cel/klasy-w-grze.txt"
for j in ${cp//:/ }; do case "$j" in *minecraft*|*fabric*|*mojang*) unzip -Z1 "$j" '*.class' 2>/dev/null | grep -v '\$' ;; esac; done | sed 's|/|.|g; s|\.class$||' | sort -u > "$cel/klasy-w-grze.txt"
for k in $( [ -f klasy.txt ] && cat klasy.txt || cat ../klasy.txt ) "$@"; do
	echo "=== $k"
	if grep -qxF "$k" "$cel/klasy-w-grze.txt"; then javap -protected -cp "$cp" "$k" | grep -v "^Compiled"
	else echo "NIE MA. Podobne:"; grep -E "\.${k##*.}$" "$cel/klasy-w-grze.txt"; fi
done > "$cel/api.txt" 2>&1
# wiecej.txt: argumenty dla javap, np. "-p -c net.minecraft.client.renderer.SkyRenderer". To juz szczegoly kodu gry,
# wiec do publicznej galezi idzie tylko zaszyfrowany podglad do pisania mixinow
if [ -f wiecej.txt ]; then
	while read -r l; do [ -n "$l" ] && { echo "=== $l"; javap -cp "$cp" $l 2>&1 | grep -v "^Compiled"; }; done < wiecej.txt > /tmp/wiecej.txt
	# zasoby.txt: pliki z jara gry do obejrzenia (np. format shaderow)
	[ -f zasoby.txt ] && while read -r z; do for j in $(tr ':' '\n' < build/cp.txt | grep -i minecraft); do unzip -l "$j" "$z" > /dev/null 2>&1 && { echo "=== $z"; unzip -p "$j" "$z"; echo; break; }; done; done < zasoby.txt >> /tmp/wiecej.txt
	gzip -9 < /tmp/wiecej.txt \
		| openssl smime -encrypt -aes256 -binary -outform DER -out "$cel/wiecej.enc" ../podglad.crt
fi
true
