#!/system/bin/sh
MODDIR="${0%/*}"
[ -f "$MODDIR/post-fs-data.sh" ] && sh "$MODDIR/post-fs-data.sh" clear >/dev/null 2>&1 || true
rm -rf /data/adb/realme_aio /data/adb/ksu/bin/realmectl
exit 0
