#!/usr/bin/env bash
# Gera um patch novo do Renut (patches/renut/NNNN-*.patch) a partir das alteracoes feitas a mao no submodulo
# external/mgr-nx-deko: o diff de cada ficheiro dado contra o estado "commit do submodulo + todos os outros patches".
# Se o patch de saida ja existe, e refeito (os outros patches continuam a base) e o cabecalho dele e mantido.
#
# Uso (a partir de qualquer pasta):
#   bash tools/renut-mkpatch.sh patches/renut/0212-nome.patch app/src/renut_engine/gpu/render/draw.cpp [...]
# Os ficheiros sao relativos a external/mgr-nx-deko. Um patch novo leva um cabecalho "Dragon Fury renut/NNNN: ..."
# (ver os outros); confirma com: bash tools/apply-renut-patches.sh --check
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SUB="$ROOT/external/mgr-nx-deko"
[ $# -ge 2 ] || { sed -n '2,9p' "$0"; exit 1; }
OUT="$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"; shift
mkdir -p "$ROOT/out/tmp"
T="$(mktemp -d "$ROOT/out/tmp/mkpatch.XXXXXX")"
trap 'rm -rf "$T"' EXIT

PATCHES=()
for P in "$ROOT"/patches/renut/[0-9][0-9][0-9][0-9]-*.patch; do
  [ "$P" != "$OUT" ] && PATCHES+=("$P")
done
cd "$SUB"
mapfile -t FILES < <(sed -n 's#^+++ b/\([^\t]*\).*#\1#p' "${PATCHES[@]}" | sort -u; printf '%s\n' "$@")
for f in "${FILES[@]}"; do
  mkdir -p "$T/base/$(dirname "$f")"
  git show "HEAD:$f" > "$T/base/$f" 2>/dev/null || rm -f "$T/base/$f"
done
for P in "${PATCHES[@]}"; do
  (cd "$T/base" && patch -p1 --forward --silent --no-backup-if-mismatch < "$P") > /dev/null
done

# O cabecalho (texto antes do primeiro "--- a/") de um patch que ja existe.
HEAD=""
[ -f "$OUT" ] && HEAD="$(awk '/^--- a\//{exit} {print}' "$OUT")"
{
  [ -n "$HEAD" ] && printf '%s\n\n' "$HEAD"
  for f in "$@"; do
    (cd "$T/base" && diff -u "$f" "$SUB/$f" --label "a/$f" --label "b/$f" || true)
  done
} > "$T/out.patch"
mv "$T/out.patch" "$OUT"
echo "$(grep -c '^@@' "$OUT") blocos em ${OUT#"$ROOT"/}"
