#!/system/bin/sh
SKIPUNZIP=0

ui_print "- Installing RMX3370 Core AIO (realme_aio v2.0.1)..."

# Set clean permissions
chmod 0755 "$MODPATH/profile" "$MODPATH/post-fs-data.sh" "$MODPATH/service.sh" "$MODPATH/uninstall.sh" 2>/dev/null || true
chmod 0644 "$MODPATH/module.prop" "$MODPATH/skip_mount" "$MODPATH/profile/"* 2>/dev/null || true

# Clean up v1.0.0 legacy artifacts
rm -f /data/adb/ksu/bin/realmectl /data/adb/realme_aio/config.conf
rm -rf /data/adb/modules/realme_aio/webroot /data/adb/modules/realme_aio/bin /data/adb/modules/realme_aio/action.sh

DATA="/data/adb/realme_aio"
mkdir -p "$DATA/vintf" "$DATA/o1" "$DATA/audio"
chmod 0755 "$DATA" "$DATA/vintf" "$DATA/o1" "$DATA/audio" 2>/dev/null || true

# Temporarily clear the 6 XML redirects so stock ROM XMLs are always read cleanly
NM="/data/adb/modules/nomount/bin/nm"
[ -x "$NM" ] || NM="/data/adb/ksu/bin/nm"
if [ -x "$NM" ] && "$NM" version >/dev/null 2>&1; then
    for p in \
        /vendor/etc/vintf/manifest.xml \
        /system/etc/vintf/compatibility_matrix.device.xml \
        /my_product/etc/permissions/com.oppo.features_display.xml \
        /my_product/etc/permissions/oplus.product.feature_multimedia_unique.xml \
        /odm/etc/audio_effects.xml \
        /my_product/etc/permissions/oplus.product.features_dolby_stereo.xml; do
        "$NM" rule del "$p" >/dev/null 2>&1 || true
    done
fi

finalize_xml() {
    chown 0:0 "$2" 2>/dev/null || true
    chmod 0644 "$2" || { rm -f "$2"; return 1; }
    chcon "$4" "$2" 2>/dev/null || true
    touch -r "$1" "$2" 2>/dev/null || true
    mv -f "$2" "$3" || { rm -f "$2"; return 1; }
}

strip_soter() {
    src="$1"; dst="$2"; se="$3"; tmp="${dst}.tmp.$$"
    [ -f "$src" ] || return 1
    awk '
        /^[[:space:]]*<hal([[:space:]>]|$)/ {
            in_hal=1; buf=$0 "\n"; hit=($0 ~ /vendor\.qti\.hardware\.soter/)
            if ($0 ~ /<\/hal>/ || $0 ~ /\/>[[:space:]]*$/) { if (!hit) printf "%s", buf; in_hal=0; buf=""; hit=0 }
            next
        }
        in_hal {
            buf=buf $0 "\n"; if ($0 ~ /vendor\.qti\.hardware\.soter/) hit=1
            if ($0 ~ /<\/hal>/) { if (!hit) printf "%s", buf; in_hal=0; buf=""; hit=0 }
            next
        }
        { print }
    ' "$src" > "$tmp" || { rm -f "$tmp"; return 1; }
    [ -s "$tmp" ] || { rm -f "$tmp"; return 1; }
    diff=$(( $(wc -l < "$src") - $(wc -l < "$tmp") ))
    if grep -q "vendor\.qti\.hardware\.soter" "$tmp" || [ "$diff" -lt 4 ] || [ "$diff" -gt 25 ]; then
        rm -f "$tmp"; return 1
    fi
    finalize_xml "$src" "$tmp" "$dst" "$se"
}

O1_RE='oppo\.hdr\.enhance\.brightness\.support|oplus\.software\.display\.hdr_enhance_brightness_support|oplus\.software\.video\.sr_support|oplus\.software\.video\.osie_support'
strip_o1() {
    src="$1"; dst="$2"; tmp="${dst}.tmp.$$"
    [ -f "$src" ] || return 1
    grep -Ev "$O1_RE" "$src" > "$tmp" || { rm -f "$tmp"; return 1; }
    [ -s "$tmp" ] || { rm -f "$tmp"; return 1; }
    diff=$(( $(wc -l < "$src") - $(wc -l < "$tmp") ))
    if grep -qE "$O1_RE" "$tmp" || [ "$diff" -lt 1 ] || [ "$diff" -gt 10 ]; then
        rm -f "$tmp"; return 1
    fi
    finalize_xml "$src" "$tmp" "$dst" "u:object_r:system_file:s0"
}

# Generate clean Soter VINTF, O1 permission, and Dolby/Audio XMLs
strip_soter /vendor/etc/vintf/manifest.xml "$DATA/vintf/vendor_manifest.xml" "u:object_r:vendor_configs_file:s0" || ui_print "! Warn: vendor manifest strip skipped"
strip_soter /system/etc/vintf/compatibility_matrix.device.xml "$DATA/vintf/system_matrix.xml" "u:object_r:system_file:s0" || ui_print "! Warn: system matrix strip skipped"
strip_o1 /my_product/etc/permissions/com.oppo.features_display.xml "$DATA/o1/com.oppo.features_display.xml" || ui_print "! Warn: O1 display xml strip skipped"
strip_o1 /my_product/etc/permissions/oplus.product.feature_multimedia_unique.xml "$DATA/o1/oplus.product.feature_multimedia_unique.xml" || ui_print "! Warn: O1 multimedia xml strip skipped"

cp -f "$MODPATH/profile/audio_effects.xml" "$DATA/audio/audio_effects.xml.tmp.$$" && \
    finalize_xml /odm/etc/audio_effects.xml "$DATA/audio/audio_effects.xml.tmp.$$" "$DATA/audio/audio_effects.xml" "u:object_r:vendor_configs_file:s0" || \
    { rm -f "$DATA/audio/audio_effects.xml.tmp.$$"; ui_print "! Warn: Dolby audio_effects.xml copy skipped"; }
cp -f "$MODPATH/profile/features_dolby.xml" "$DATA/audio/features_dolby.xml.tmp.$$" && \
    finalize_xml /my_product/etc/permissions/oplus.product.features_dolby_stereo.xml "$DATA/audio/features_dolby.xml.tmp.$$" "$DATA/audio/features_dolby.xml" "u:object_r:system_file:s0" || \
    { rm -f "$DATA/audio/features_dolby.xml.tmp.$$"; ui_print "! Warn: Dolby features_dolby.xml copy skipped"; }

# Apply all 33 NoMount VFS rules immediately pre-reboot
"$MODPATH/post-fs-data.sh" || true
ui_print "- RMX3370 Core AIO v2.0.1 ready (reboot to apply cleanly)"
