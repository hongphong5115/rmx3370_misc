#!/system/bin/sh
# Apply GMS CE-storage emoji redirects after user 0 unlocks (bounded wait, no daemon).
# AOSP UserController sets sys.user.0.ce_available=true once FBE CE storage unlocks.
MODDIR="${0%/*}"
GMS_DIR="/data/data/com.google.android.gms/files/fonts/opentype"

i=0
while [ "$i" -lt 60 ]; do
    case "$(getprop sys.user.0.ce_available 2>/dev/null)" in
        true|1)
            if [ -d "$GMS_DIR" ] && [ -r "$GMS_DIR" ]; then
                break
            fi
            [ "$i" -ge 5 ] && break
            ;;
    esac
    sleep 2
    i=$((i + 1))
done

[ -f "$MODDIR/post-fs-data.sh" ] && sh "$MODDIR/post-fs-data.sh"
exit 0
