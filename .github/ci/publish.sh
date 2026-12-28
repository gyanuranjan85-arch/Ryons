#!/usr/bin/env bash
# Pushes logs and small screenshots to the ci-results branch.
out=$(mktemp -d)
cp ci-out/*.txt "$out"/ 2>/dev/null
python3 -m pip install -q --break-system-packages pillow
python3 - "$out" <<'PY'
import glob, os, sys
from PIL import Image
for f in glob.glob('ci-out/*.png'):
    if os.path.getsize(f):
        im = Image.open(f).convert('RGB'); im.thumbnail((960, 960))
        im.save(os.path.join(sys.argv[1], os.path.basename(f)[:-4] + '.jpg'), quality=80)
PY
[ -f build.log ] && { tail -n 80 build.log > "$out/build.txt"; grep -E "^e: |error:|What went wrong" -A4 build.log | head -150 > "$out/errors.txt"; }
[ -f test.log ] && tail -n 40 test.log > "$out/test.txt"
cp app/build/outputs/apk/debug/app-debug.apk "$out/ryons-debug.apk"
cd "$out"
git init -q
git checkout -q -b ci-results
git add -A
git -c user.name=ci -c user.email=ci@users.noreply.github.com commit -qm "Results for $GITHUB_SHA"
git push -qf "https://x-access-token:$TOKEN@github.com/$GITHUB_REPOSITORY" ci-results
