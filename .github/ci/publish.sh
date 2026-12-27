#!/usr/bin/env bash
# Pushes logs and small screenshots to the ci-results branch.
out=$(mktemp -d)
cp ci-out/*.txt "$out"/ 2>/dev/null
for f in ci-out/*.png; do [ -s "$f" ] && convert "$f" -resize '960x960>' -quality 80 "$out/$(basename "${f%.png}").jpg"; done
[ -f build.log ] && { tail -n 80 build.log > "$out/build.txt"; grep -E "^e: |error:|What went wrong" -A4 build.log | head -150 > "$out/errors.txt"; }
[ -f test.log ] && tail -n 40 test.log > "$out/test.txt"
cd "$out"
git init -q
git checkout -q -b ci-results
git add -A
git -c user.name=ci -c user.email=ci@users.noreply.github.com commit -qm "Results for $GITHUB_SHA"
git push -qf "https://x-access-token:$TOKEN@github.com/$GITHUB_REPOSITORY" ci-results
