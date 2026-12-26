#!/bin/bash
set -euo pipefail

# The fork hides and excludes several protocols to keep ThroneCore.aar smaller.
# Apply the same exclusions to the core's Go build tags after checking it out.
CORE_DIR="${1:?usage: strip_core_tags.sh <core repo>}"
GO_CORE="$CORE_DIR/script/go_core.sh"
test -f "$GO_CORE"

sed -i \
    -e 's/,with_openvpn//g' \
    -e 's/,with_openconnect//g' \
    -e 's/,with_ikev2//g' \
    -e 's/,with_sstp//g' \
    -e 's/,with_naive_outbound//g' \
    "$GO_CORE"

if [ -f "$CORE_DIR/script/gen_schema.sh" ]; then
    sed -i -e 's/,with_naive_outbound//g' "$CORE_DIR/script/gen_schema.sh"
fi

if grep -Eq 'with_(openvpn|openconnect|ikev2|sstp|naive_outbound)' "$GO_CORE"; then
    echo "removed protocol tags are still present in $GO_CORE" >&2
    exit 1
fi
echo "Core tags without removed protocols:"
grep -E '^(CORE_TAGS|CORE_ANDROID_TAGS|CORE_DESKTOP_TAGS)=' "$GO_CORE"
