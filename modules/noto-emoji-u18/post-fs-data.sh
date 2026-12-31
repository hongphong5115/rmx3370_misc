#!/system/bin/sh
# Noto Color Emoji Unicode 18.0 + EmojiCompat — NoMount v2.4.0 VFS redirection
NM="/data/adb/modules/nomount/bin/nm"
[ -x "$NM" ] || NM="/data/adb/ksu/bin/nm"
[ -x "$NM" ] && "$NM" version >/dev/null 2>&1 || exit 0

DATA="/data/adb/noto_emoji_u18"
NL="
"
LIST="${NL}$("$NM" rule list 2>/dev/null)${NL}"

nm_del() {
    case "$LIST" in
        *"${NL}$1 (whiteout)${NL}"*|*"${NL}$1 -> "*)
            "$NM" rule del "$1" >/dev/null 2>&1 || true ;;
    esac
}

nm_rd() {
    if [ ! -s "$2" ]; then
        nm_del "$1"
        return 0
    fi
    case "$LIST" in *"${NL}$1 -> $2${NL}"*) return 0 ;; esac
    nm_del "$1"
    "$NM" rule add "$1" "$2" >/dev/null 2>&1 || true
}

if [ "$1" = "clear" ]; then
    printf '%s\n' "$LIST" | while IFS= read -r line; do
        case "$line" in
            *" -> $DATA/"*)
                src="${line%% -> *}"
                [ -n "$src" ] && "$NM" rule del "$src" >/dev/null 2>&1 || true
                ;;
        esac
    done
    exit 0
fi

# 1. Redirect system emoji fonts (COLRv1, Flags, Legacy CBDT)
nm_rd /system/fonts/NotoColorEmoji.ttf "$DATA/NotoColorEmoji.ttf"
nm_rd /system/fonts/NotoColorEmojiFlags.ttf "$DATA/NotoColorEmojiFlags.ttf"
nm_rd /system/fonts/NotoColorEmojiLegacy.ttf "$DATA/NotoColorEmojiLegacy.ttf"

# 2. Override Android 12+/13 FontManagerService updatable emoji font in /data/fonts/files
for f in /data/fonts/files/*/NotoColorEmoji.ttf; do
    [ -f "$f" ] || continue
    nm_rd "$f" "$DATA/NotoColorEmoji.ttf"
done

# 3. Override Google Play Services (GMS) downloadable EmojiCompat & NoFlags fonts (Gboard / Emoji2 apps)
for f in /data/data/com.google.android.gms/files/fonts/opentype/Noto_COLR_Emoji_Compat*.ttf; do
    [ -f "$f" ] || continue
    nm_rd "$f" "$DATA/NotoColorEmojiCompat.ttf"
done
for f in /data/data/com.google.android.gms/files/fonts/opentype/Noto_COLR_Emoji_No_Flags*.ttf; do
    [ -f "$f" ] || continue
    nm_rd "$f" "$DATA/NotoColorEmoji.ttf"
done

exit 0
