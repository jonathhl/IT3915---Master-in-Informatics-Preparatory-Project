#!/bin/sh

set -eu

# The released 0.7.6 binary ignores --bind and --port and always listens on 127.0.0.1:3000
# (fixed upstream after the release, cozodb/cozo#222), so socat exposes it on port 9070.
socat TCP-LISTEN:9070,fork,reuseaddr TCP:127.0.0.1:3000 &

exec cozo server --engine rocksdb --path /data/cozo.db --bind 127.0.0.1 --port 3000
