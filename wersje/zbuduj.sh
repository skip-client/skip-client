#!/usr/bin/env bash
# Odpala podana komende Gradle do skutku, bo Maven Central czasem odmawia pobrania ("Too Many Requests"). Kolejne proby biora pliki z jego kopii
# u Google. Blad w kodzie nie jest powtarzany.
lustro=()
for i in 1 2 3 4; do
	"$@" "${lustro[@]}" 2>&1 | tee /tmp/zbuduj.log; [ "${PIPESTATUS[0]}" = 0 ] && exit 0
	grep -qE "Could not (resolve|GET|HEAD|download)|status code (429|5[0-9][0-9])|Failed to download" /tmp/zbuduj.log || exit 1
	echo "== pobieranie sie nie udalo, proba $i"; sleep $((i * 20))
	lustro=(--init-script "$(cd "$(dirname "$0")" && pwd)/lustro.gradle")
done
exit 1
