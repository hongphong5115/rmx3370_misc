#!/system/bin/sh
# RMX3370 Core AIO v2.0.1 — 33 NoMount v2.4.0 VFS rules + 16 MUST_KEEP guards
NM="/data/adb/modules/nomount/bin/nm"
[ -x "$NM" ] || NM="/data/adb/ksu/bin/nm"
[ -x "$NM" ] && "$NM" version >/dev/null 2>&1 || exit 0

DATA="/data/adb/realme_aio"
NL="
"
LIST="${NL}$("$NM" rule list 2>/dev/null)${NL}"

nm_del() {
    case "$LIST" in
        *"${NL}$1 (whiteout)${NL}"*|*"${NL}$1 -> "*)
            "$NM" rule del "$1" >/dev/null 2>&1 || true ;;
    esac
}
nm_wo() {
    case "$LIST" in *"${NL}$1 (whiteout)${NL}"*) return 0 ;; esac
    nm_del "$1"
    "$NM" rule add --whiteout "$1" >/dev/null 2>&1 || true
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
    nm_wo() { nm_del "$1"; }
    nm_rd() { nm_del "$1"; }
fi

# --- MUST_KEEP guards (16): Soter/Dolby client stubs, AC3/EAC3/AC4 codecs, Iris HAL, OZO, OmxVpp ---
for a in lib lib64; do
    for p in \
        "/vendor/$a/vendor.qti.hardware.soter@1.0.so" \
        "/odm/$a/vendor.dolby_v3_6.hardware.dms360@2.0.so" \
        "/vendor/$a/libpwirishalwrapper.so" \
        "/vendor/$a/libpwirisfeature.so" \
        "/odm/$a/soundfx/libozoprocessing.so" \
        "/vendor/$a/libOmxVpp.so"; do
        nm_del "$p"
    done
done
for p in \
    /odm/etc/media_codecs_dolby_audio.xml \
    /odm/lib/libstagefrightdolby.so \
    /odm/lib/libstagefright_soft_ddpdec_v3_6.so \
    /odm/lib/libstagefright_soft_ac4dec_v3_6.so; do
    nm_del "$p"
done

# --- 1. Soter Remover (6 whiteouts + 2 VINTF redirects) ---
for p in \
    /system_ext/app/SoterService \
    /vendor/bin/hw/vendor.qti.hardware.soter@1.0-service \
    /vendor/bin/vendor.qti.hardware.soter@1.0-provision \
    /vendor/etc/init/vendor.qti.hardware.soter@1.0-service.rc \
    /vendor/lib/hw/vendor.qti.hardware.soter@1.0-impl.so \
    /vendor/lib64/hw/vendor.qti.hardware.soter@1.0-impl.so; do
    nm_wo "$p"
done
nm_rd /vendor/etc/vintf/manifest.xml "$DATA/vintf/vendor_manifest.xml"
nm_rd /system/etc/vintf/compatibility_matrix.device.xml "$DATA/vintf/system_matrix.xml"

# --- 2. O1 Ultra Vision / VPP Remover (3 whiteouts + 2 permission redirects) ---
for p in \
    /vendor/etc/init/vppservice_osie_sr.rc \
    /vendor/etc/vintf/manifest/manifest_oplus_osiesr.xml \
    /vendor/bin/vppservice; do
    nm_wo "$p"
done
nm_rd /my_product/etc/permissions/com.oppo.features_display.xml "$DATA/o1/com.oppo.features_display.xml"
nm_rd /my_product/etc/permissions/oplus.product.feature_multimedia_unique.xml "$DATA/o1/oplus.product.feature_multimedia_unique.xml"

# --- 3. Dolby Atmos Remover (18 whiteouts + 2 audio/feature redirects) ---
for p in \
    /product/app/AudioEffectCenter \
    /my_product/app/AudioEffectCenter \
    /odm/bin/hw/vendor.dolby_v3_6.hardware.dms360@2.0-service \
    /odm/etc/init/vendor.dolby_v3_6.hardware.dms360@2.0-service.rc \
    /odm/etc/vintf/manifest/manifest_dax_dolby_v3_6.xml \
    /odm/etc/dolby; do
    nm_wo "$p"
done
for a in lib lib64; do
    for p in \
        "/odm/$a/vendor.dolby_v3_6.hardware.dms360@2.0-impl.so" \
        "/odm/$a/libdlbdsservice_v3_6.so" \
        "/odm/$a/libdapparamstorage_v3_6.so" \
        "/odm/$a/soundfx/libhwdap_v3_6.so" \
        "/odm/$a/soundfx/libswdap_v3_6.so" \
        "/odm/$a/soundfx/libswgamedap_v3_6.so"; do
        nm_wo "$p"
    done
done
nm_rd /odm/etc/audio_effects.xml "$DATA/audio/audio_effects.xml"
nm_rd /my_product/etc/permissions/oplus.product.features_dolby_stereo.xml "$DATA/audio/features_dolby.xml"

# --- Native daemon stops ---
[ "$1" = "clear" ] && exit 0
for s in soter-1-0 vendor.vppservice dms-v36-hal-2-0; do
    setprop ctl.stop "$s" 2>/dev/null || true
    stop "$s" 2>/dev/null || true
done
exit 0
