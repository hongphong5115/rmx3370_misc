#!/system/bin/sh
SKIPUNZIP=0

ui_print "- Installing Noto Color Emoji v2.057.2 (Unicode 18.0 + EmojiCompat, NoMount VFS)..."

chmod 0755 "$MODPATH/fonts" "$MODPATH/post-fs-data.sh" "$MODPATH/boot-completed.sh" "$MODPATH/uninstall.sh" 2>/dev/null || true
chmod 0644 "$MODPATH/module.prop" "$MODPATH/skip_mount" "$MODPATH/fonts/"* 2>/dev/null || true

DATA="/data/adb/noto_emoji_u18"
mkdir -p "$DATA"
chmod 0755 "$DATA" 2>/dev/null || true

# Temporarily clear existing emoji redirects so stock mtimes are read cleanly and inodes refresh
NM="/data/adb/modules/nomount/bin/nm"
[ -x "$NM" ] || NM="/data/adb/ksu/bin/nm"
if [ -x "$NM" ] && "$NM" version >/dev/null 2>&1; then
    sh "$MODPATH/post-fs-data.sh" clear >/dev/null 2>&1 || true
    for p in \
        /system/fonts/NotoColorEmoji.ttf \
        /system/fonts/NotoColorEmojiFlags.ttf \
        /system/fonts/NotoColorEmojiLegacy.ttf; do
        "$NM" rule del "$p" >/dev/null 2>&1 || true
    done
fi

install_font() {
    src="$1"
    sys_ref="$2"
    dst="$3"
    tmp="${dst}.tmp.$$"
    [ -s "$src" ] || return 1
    cp -f "$src" "$tmp" || { rm -f "$tmp"; return 1; }
    chown 0:0 "$tmp" 2>/dev/null || true
    chmod 0644 "$tmp" || { rm -f "$tmp"; return 1; }
    chcon u:object_r:system_file:s0 "$tmp" 2>/dev/null || true
    [ -f "$sys_ref" ] && touch -r "$sys_ref" "$tmp" 2>/dev/null || true
    mv -f "$tmp" "$dst" || { rm -f "$tmp"; return 1; }
}

install_font "$MODPATH/fonts/NotoColorEmoji.ttf" /system/fonts/NotoColorEmoji.ttf "$DATA/NotoColorEmoji.ttf" || abort "! Failed to stage NotoColorEmoji.ttf"
install_font "$MODPATH/fonts/NotoColorEmojiCompat.ttf" /system/fonts/NotoColorEmoji.ttf "$DATA/NotoColorEmojiCompat.ttf" || abort "! Failed to stage NotoColorEmojiCompat.ttf"
install_font "$MODPATH/fonts/NotoColorEmojiFlags.ttf" /system/fonts/NotoColorEmojiFlags.ttf "$DATA/NotoColorEmojiFlags.ttf" || abort "! Failed to stage NotoColorEmojiFlags.ttf"
install_font "$MODPATH/fonts/NotoColorEmojiLegacy.ttf" /system/fonts/NotoColorEmojiLegacy.ttf "$DATA/NotoColorEmojiLegacy.ttf" || abort "! Failed to stage NotoColorEmojiLegacy.ttf"

rm -rf "$MODPATH/fonts"

"$MODPATH/post-fs-data.sh" || true
ui_print "- Noto Color Emoji Unicode 18.0 + EmojiCompat ready! Reboot to apply."
