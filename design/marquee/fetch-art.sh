#!/usr/bin/env bash
# Fetches the Cinemeta artwork the Marquee mockups use into design/marquee/img (not committed).
# Usage: design/marquee/fetch-art.sh
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p img
ids="tt15239678 tt14452776 tt11280740 tt2788316 tt9253284 tt3581920 tt7660850 tt15398776 tt14230458 tt13238346 tt1877830 tt5537002 tt1856101 tt2543164 tt17009710 tt7160372"
for id in $ids; do
  curl -sfL "https://images.metahub.space/background/medium/$id/img" -o "img/background-$id.raw"
  curl -sfL "https://images.metahub.space/poster/medium/$id/img" -o "img/poster-$id.raw"
  curl -sfL "https://images.metahub.space/logo/medium/$id/img" -o "img/logo-$id.raw"
  sips -s format jpeg -s formatOptions 74 --resampleWidth 1280 "img/background-$id.raw" --out "img/background-$id.jpg" >/dev/null
  sips -s format jpeg -s formatOptions 80 --resampleWidth 342 "img/poster-$id.raw" --out "img/poster-$id.jpg" >/dev/null
  sips -s format png "img/logo-$id.raw" --out "img/logo-$id.png" >/dev/null
done
for e in 1 2 3 4 5 6; do
  curl -sfL "https://episodes.metahub.space/tt11280740/2/$e/w780.jpg" -o "img/ep-tt11280740-2-$e.raw"
  sips -s format jpeg -s formatOptions 78 --resampleWidth 480 "img/ep-tt11280740-2-$e.raw" --out "img/ep-tt11280740-2-$e.jpg" >/dev/null
done
rm -f img/*.raw
echo "Artwork in design/marquee/img. Open design/marquee/marquee.html in a browser."
