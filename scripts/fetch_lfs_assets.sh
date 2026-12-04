#!/usr/bin/env bash
# Replaces Git LFS pointer files in this repo with the real binaries from upstream Sketchware Pro,
# verifying each file's SHA-256 against the oid recorded in the pointer. Fails loudly on mismatch.
set -euo pipefail
UPSTREAM="https://github.com/Sketchware-Pro/Sketchware-Pro.git"
WORK="$(mktemp -d)"
git lfs install --skip-repo
git clone --depth 1 "$UPSTREAM" "$WORK/up"
mapfile -t POINTERS < <(grep -rl --include='*.zip' '^version https://git-lfs.github.com/spec/v1' app/src/main/assets || true)
if [ ${#POINTERS[@]} -eq 0 ]; then echo "No LFS pointers found; nothing to do."; exit 0; fi
for f in "${POINTERS[@]}"; do
  want="$(sed -n 's/^oid sha256://p' "$f")"
  src="$WORK/up/$f"
  if [ ! -f "$src" ]; then echo "Missing upstream file: $f" >&2; exit 1; fi
  got="$(sha256sum "$src" | cut -d' ' -f1)"
  if [ "$got" != "$want" ]; then
    echo "Checksum mismatch for $f (pointer $want, upstream HEAD $got)." >&2
    echo "Upstream changed since this source snapshot; pin UPSTREAM_REF to the matching commit." >&2
    exit 1
  fi
  cp "$src" "$f"; echo "Restored $f"
done
