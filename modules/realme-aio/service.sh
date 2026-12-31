#!/system/bin/sh
for s in soter-1-0 vendor.vppservice dms-v36-hal-2-0; do
    setprop ctl.stop "$s" 2>/dev/null || true
    stop "$s" 2>/dev/null || true
done
exit 0
