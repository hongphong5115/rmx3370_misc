#!/system/bin/sh
MODDIR="${0%/*}"
[ -f "$MODDIR/post-fs-data.sh" ] && sh "$MODDIR/post-fs-data.sh" clear >/dev/null 2>&1 || true
rm -rf /data/adb/noto_emoji_u18
exit 0
