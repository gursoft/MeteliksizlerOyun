#!/usr/bin/env bash
# Derleme kayıtlarını ayrı bir dala yazar; böylece Actions sayfasına girmeden
# `git fetch origin <dal>` ile okunabilir. Uygulama koduna dokunmaz.
set -u
BRANCH="$1"
OUT="$(mktemp -d)"
mkdir -p ci-logs
cp -R ci-logs/. "$OUT/" 2>/dev/null || true
{
  echo "status: ${JOB_STATUS:-unknown}"
  echo "commit: ${GITHUB_SHA}"
  echo "ref: ${GITHUB_REF}"
  echo "run: ${GITHUB_SERVER_URL}/${GITHUB_REPOSITORY}/actions/runs/${GITHUB_RUN_ID}"
} > "$OUT/status.txt"
# Hata satırlarını kısa bir özet dosyasına çıkar.
grep -hE '^e: |error:|ERROR|FAILURE|What went wrong|\*\* ARCHIVE FAILED|Unresolved reference' "$OUT"/*.log 2>/dev/null | head -n 400 > "$OUT/errors.txt" || true
# Büyük kayıtların yalnız sonunu tut.
for f in "$OUT"/*.log; do
  [ -f "$f" ] || continue
  if [ "$(wc -c < "$f")" -gt 2000000 ]; then tail -c 2000000 "$f" > "$f.tmp" && mv "$f.tmp" "$f"; fi
done
cd "$OUT"
git init -q
git checkout -q -b "$BRANCH"
git add -A
git -c user.name="ci" -c user.email="ci@users.noreply.github.com" commit -qm "logs for ${GITHUB_SHA}"
git push -q -f "https://x-access-token:${GITHUB_TOKEN}@github.com/${GITHUB_REPOSITORY}.git" "$BRANCH" || echo "Kayıt dalı yazılamadı."
