import com.realme.config.ActionSpec;
import com.realme.config.BarPolicy;
import com.realme.config.ConfigData;
import com.realme.config.RotationPolicy;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Pure-Java unit tests for ActionSpec, BarPolicy, RotationPolicy, and Multi-Window eligibility. */
public final class PolicyTest {

    private static int sPassed, sFailed;

    private static void check(String name, boolean cond) {
        if (cond) sPassed++;
        else { sFailed++; System.err.println("FAIL: " + name); }
    }

    public static void main(String[] args) {
        testActionSpec();
        testBarPolicy();
        testRotationPolicy();
        testMultiWindowFilter();
        System.out.println("PolicyTest finished: passed=" + sPassed + ", failed=" + sFailed);
        if (sFailed > 0) System.exit(1);
    }

    private static void testActionSpec() {
        ActionSpec none = ActionSpec.parse(ActionSpec.ACTION_NONE);
        ActionSpec builtin = ActionSpec.parse(ActionSpec.ACTION_GMS_QR_SCANNER);
        ActionSpec app = ActionSpec.parse("app:com.google.android.youtube");
        ActionSpec tile = ActionSpec.parse("tile:com.luckyzyx.luckytool/com.luckyzyx.luckytool.service.tiles.GlobalDCTile");
        ActionSpec sc = ActionSpec.parse("shortcut:com.google.android.gm/compose");
        check("parse valid specs", none != null && none.type == ActionSpec.Type.NONE
                && builtin != null && builtin.type == ActionSpec.Type.BUILTIN
                && app != null && app.type == ActionSpec.Type.APP && "com.google.android.youtube".equals(app.pkg)
                && tile != null && tile.type == ActionSpec.Type.TILE && "com.luckyzyx.luckytool".equals(tile.pkg)
                && sc != null && sc.type == ActionSpec.Type.SHORTCUT && "compose".equals(sc.target)
                && sc.equals(ActionSpec.parse("shortcut:com.google.android.gm/compose")));

        for (String bad : new String[]{null, "", "unknown", "app:", "app:nodot", "app:com.bad;rm",
                "app:com.trailing.", "app:com..double", "app:.leading",
                "tile:com.pkg/", "tile:/Cls", "tile:badpkg/Cls",
                "shortcut:com.pkg/", "shortcut:com.pkg/bad\nid", "shortcut:com.pkg/bad\rid", "shortcut:com.pkg/bad\0id"}) {
            check("reject invalid spec " + bad, ActionSpec.parse(bad) == null && !ActionSpec.isValid(bad));
        }

        StringBuilder s160 = new StringBuilder();
        for (int i = 0; i < 160; i++) s160.append('a');
        StringBuilder s161 = new StringBuilder(s160).append('b');
        StringBuilder cls220 = new StringBuilder("com.");
        while (cls220.length() < 220) cls220.append('c');
        StringBuilder cls221 = new StringBuilder(cls220).append('d');
        StringBuilder pkg160 = new StringBuilder("a.");
        while (pkg160.length() < 160) pkg160.append('p');
        StringBuilder pkg161 = new StringBuilder(pkg160).append('q');
        StringBuilder longSpec = new StringBuilder("tile:a.b/");
        while (longSpec.length() <= ActionSpec.MAX_SPEC_LENGTH) longSpec.append('x');

        ActionSpec innerTile = ActionSpec.parse("tile:com.example.app/com.example.app.Outer$InnerTile");
        check("ActionSpec boundaries & inner class & sanitize",
                innerTile != null && innerTile.type == ActionSpec.Type.TILE
                        && !ActionSpec.isBuiltinAction(ActionSpec.ACTION_NONE)
                        && ActionSpec.isBuiltinAction(ActionSpec.ACTION_GEMINI_FLOAT)
                        && ActionSpec.ACTION_QS_FLASHLIGHT.equals(ActionSpec.sanitize("invalid", ActionSpec.ACTION_QS_FLASHLIGHT))
                        && ActionSpec.ACTION_NONE.equals(ActionSpec.sanitize(ActionSpec.ACTION_NONE, ActionSpec.ACTION_QS_FLASHLIGHT))
                        && ActionSpec.isValidPackageName(pkg160.toString()) && !ActionSpec.isValidPackageName(pkg161.toString())
                        && ActionSpec.isValidClassName(cls220.toString()) && !ActionSpec.isValidClassName(cls221.toString())
                        && ActionSpec.isValid("shortcut:com.a/" + s160) && !ActionSpec.isValid("shortcut:com.a/" + s161)
                        && !ActionSpec.isValid(longSpec.toString()));

        check("trackable foreground filter",
                !ActionSpec.isTrackableForegroundPackage(null) && !ActionSpec.isTrackableForegroundPackage("")
                        && !ActionSpec.isTrackableForegroundPackage("com.android.systemui")
                        && !ActionSpec.isTrackableForegroundPackage("android")
                        && ActionSpec.isTrackableForegroundPackage("com.android.launcher"));
    }

    private static void testBarPolicy() {
        Map<String, Integer> modes = new LinkedHashMap<>();
        modes.put("com.android.launcher", BarPolicy.BAR_PACKED_HIDE_BOTH);
        modes.put("com.example.statusonly", BarPolicy.packBarModes(BarPolicy.BAR_MODE_HIDE, BarPolicy.BAR_MODE_DEFAULT));
        modes.put("com.example.navonly", BarPolicy.packBarModes(BarPolicy.BAR_MODE_DEFAULT, BarPolicy.BAR_MODE_HIDE));
        modes.put("com.example.showboth", BarPolicy.BAR_PACKED_SHOW_BOTH);

        check("global OFF per-app hides",
                BarPolicy.shouldHideStatusBar(false, modes, "com.android.launcher")
                        && BarPolicy.shouldHideNavBar(false, modes, "com.android.launcher")
                        && BarPolicy.shouldHideStatusBar(false, modes, "com.example.statusonly")
                        && !BarPolicy.shouldHideNavBar(false, modes, "com.example.statusonly")
                        && !BarPolicy.shouldHideStatusBar(false, modes, "com.example.navonly")
                        && BarPolicy.shouldHideNavBar(false, modes, "com.example.navonly")
                        && !BarPolicy.shouldHideStatusBar(false, modes, "com.example.other"));
        check("global ON with SHOW override",
                !BarPolicy.shouldHideStatusBar(true, modes, "com.example.showboth")
                        && !BarPolicy.shouldHideNavBar(true, modes, "com.example.showboth")
                        && BarPolicy.shouldHideStatusBar(true, modes, "com.example.other")
                        && BarPolicy.shouldHideNavBar(true, modes, null)
                        && !BarPolicy.shouldHideStatusBar(false, modes, null)
                        && !BarPolicy.shouldHideNavBar(false, modes, "")
                        && BarPolicy.hasPerAppStatusHide(modes) && BarPolicy.hasPerAppNavHide(modes));

        Map<String, Integer> dirty = new LinkedHashMap<>();
        dirty.put("bad pkg", BarPolicy.BAR_PACKED_HIDE_BOTH);
        dirty.put("com.null.val", null);
        dirty.put("com.def.only", BarPolicy.BAR_PACKED_DEFAULT);
        dirty.put("com.show.only", BarPolicy.BAR_PACKED_SHOW_BOTH);
        Map<String, Integer> norm = BarPolicy.normalizeModes(dirty);
        check("BarPolicy normalize & sanitize & empty checks",
                BarPolicy.normalizeModes(null).isEmpty()
                        && norm.size() == 1 && norm.containsKey("com.show.only")
                        && BarPolicy.sanitizeBarMode(-1) == BarPolicy.BAR_MODE_DEFAULT
                        && BarPolicy.sanitizeBarMode(99) == BarPolicy.BAR_MODE_DEFAULT
                        && BarPolicy.packBarModes(99, -5) == BarPolicy.BAR_PACKED_DEFAULT
                        && !BarPolicy.hasPerAppStatusHide(null) && !BarPolicy.hasPerAppNavHide(null)
                        && !BarPolicy.hasPerAppStatusHide(Collections.emptyMap()) && !BarPolicy.hasPerAppNavHide(Collections.emptyMap())
                        && !BarPolicy.hasPerAppStatusHide(norm) && !BarPolicy.hasPerAppNavHide(norm));
    }

    private static void testRotationPolicy() {
        Map<String, Integer> empty = Collections.emptyMap();
        check("master off leaves unset",
                RotationPolicy.resolveForcedAppOrientation(false, empty, "com.example.app", false) == RotationPolicy.SCREEN_ORIENTATION_UNSET
                        && RotationPolicy.resolveForcedAppOrientation(false, empty, "com.android.launcher", true) == RotationPolicy.SCREEN_ORIENTATION_UNSET
                        && !RotationPolicy.shouldResetLandscapeOnHome(false, empty, "com.android.launcher"));
        check("master on defaults",
                RotationPolicy.resolveForcedAppOrientation(true, empty, "com.example.app", false) == RotationPolicy.SCREEN_ORIENTATION_USER
                        && RotationPolicy.resolveForcedAppOrientation(true, empty, "com.android.launcher", true) == RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT
                        && RotationPolicy.shouldAllowLauncher180(true, empty, "com.android.launcher")
                        && RotationPolicy.shouldResetLandscapeOnHome(true, empty, "com.android.launcher"));

        Map<String, Integer> modes = new LinkedHashMap<>();
        modes.put("com.oplus.camera", RotationPolicy.ROTATION_MODE_KEEP);
        modes.put("com.example.forceport", RotationPolicy.ROTATION_MODE_PORTRAIT);
        modes.put("com.example.forceland", RotationPolicy.ROTATION_MODE_LANDSCAPE);
        modes.put("com.android.launcher", RotationPolicy.ROTATION_MODE_FORCE);

        check("per-app overrides",
                RotationPolicy.resolveForcedAppOrientation(true, modes, "com.oplus.camera", false) == RotationPolicy.SCREEN_ORIENTATION_UNSET
                        && RotationPolicy.resolveForcedAppOrientation(true, modes, "com.example.forceport", false) == RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT
                        && RotationPolicy.resolveForcedAppOrientation(true, modes, "com.example.forceland", false) == RotationPolicy.SCREEN_ORIENTATION_USER_LANDSCAPE
                        && !RotationPolicy.shouldResetLandscapeOnHome(true, modes, "com.android.launcher"));
        check("fullscreen landscape preserved in 4-way",
                RotationPolicy.resolveEffectiveActivityOrientation(true, empty, "com.google.android.youtube", false,
                        RotationPolicy.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) == RotationPolicy.SCREEN_ORIENTATION_UNSET
                        && RotationPolicy.resolveEffectiveActivityOrientation(true, modes, "com.example.forceport", false,
                        RotationPolicy.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) == RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT);
        check("cycle & collapse",
                RotationPolicy.nextCycledForceRotationMode(RotationPolicy.ROTATION_MODE_KEEP) == RotationPolicy.ROTATION_MODE_PORTRAIT
                        && RotationPolicy.nextCycledForceRotationMode(RotationPolicy.ROTATION_MODE_PORTRAIT) == RotationPolicy.ROTATION_MODE_LANDSCAPE
                        && RotationPolicy.nextCycledForceRotationMode(RotationPolicy.ROTATION_MODE_LANDSCAPE) == RotationPolicy.ROTATION_MODE_FORCE
                        && RotationPolicy.collapseToStoredRotationMode(RotationPolicy.ROTATION_MODE_PORTRAIT, true) == RotationPolicy.ROTATION_MODE_DEFAULT
                        && RotationPolicy.collapseToStoredRotationMode(RotationPolicy.ROTATION_MODE_FORCE, false) == RotationPolicy.ROTATION_MODE_DEFAULT);
        check("180 choice & repropose",
                RotationPolicy.shouldResetLandscapeOnPortraitRequest(true, empty, "com.google.android.youtube", false, RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT)
                        && !RotationPolicy.shouldResetLandscapeOnPortraitRequest(false, empty, "com.google.android.youtube", false, RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT)
                        && !RotationPolicy.shouldResetLandscapeOnPortraitRequest(true, empty, "com.android.launcher", true, RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT)
                        && !RotationPolicy.shouldResetLandscapeOnPortraitRequest(true, modes, "com.example.forceport", false, RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT)
                        && RotationPolicy.choosePortraitResetRotation(2) == 2 && RotationPolicy.choosePortraitResetRotation(1) == 0
                        && RotationPolicy.resolveHomePortraitResetRotation(true, empty, "com.android.launcher", 2) == 2
                        && RotationPolicy.resolveHomePortraitResetRotation(true, empty, "com.android.launcher", 1) == 0
                        && RotationPolicy.isRotation180ChoiceAllowed(-1, 2) && RotationPolicy.isRotation180ChoiceAllowed(2, 2)
                        && RotationPolicy.isRotation180ChoiceAllowed(3, 2) && RotationPolicy.isRotation180ChoiceAllowed(12, 2)
                        && RotationPolicy.isRotation180ChoiceAllowed(13, 2)
                        && !RotationPolicy.isRotation180ChoiceAllowed(1, 2) && !RotationPolicy.isRotation180ChoiceAllowed(12, 0)
                        && !RotationPolicy.shouldReproposeAfterOrientationUpdate(2, 2, false, true)
                        && !RotationPolicy.shouldReproposeAfterOrientationUpdate(1, 12, true, true)
                        && !RotationPolicy.shouldReproposeAfterOrientationUpdate(1, 12, false, false)
                        && RotationPolicy.shouldReproposeAfterOrientationUpdate(12, 2, false, true));

        Map<String, Integer> homeModes = new LinkedHashMap<>();
        homeModes.put("com.home.keep", RotationPolicy.ROTATION_MODE_KEEP);
        homeModes.put("com.home.land", RotationPolicy.ROTATION_MODE_LANDSCAPE);
        Map<String, Integer> dirtyRot = new LinkedHashMap<>();
        dirtyRot.put("bad pkg", RotationPolicy.ROTATION_MODE_KEEP);
        dirtyRot.put("com.null.rot", null);
        dirtyRot.put("com.out.range", 99);
        dirtyRot.put("com.valid.rot", RotationPolicy.ROTATION_MODE_LANDSCAPE);
        Map<String, Integer> normRot = RotationPolicy.normalizeModes(dirtyRot);
        check("RotationPolicy extended branches",
                RotationPolicy.normalizeModes(null).isEmpty()
                        && normRot.size() == 1 && Integer.valueOf(RotationPolicy.ROTATION_MODE_LANDSCAPE).equals(normRot.get("com.valid.rot"))
                        && RotationPolicy.resolveEffectiveActivityOrientation(true, empty, "com.example.app", false, RotationPolicy.SCREEN_ORIENTATION_UNSET) == RotationPolicy.SCREEN_ORIENTATION_UNSET
                        && RotationPolicy.resolveEffectiveActivityOrientation(true, empty, "com.example.app", false, RotationPolicy.SCREEN_ORIENTATION_USER) == RotationPolicy.SCREEN_ORIENTATION_UNSET
                        && RotationPolicy.resolveEffectiveActivityOrientation(true, empty, "com.example.app", false, RotationPolicy.SCREEN_ORIENTATION_FULL_USER) == RotationPolicy.SCREEN_ORIENTATION_UNSET
                        && RotationPolicy.resolveEffectiveActivityOrientation(true, empty, "com.example.app", false, RotationPolicy.SCREEN_ORIENTATION_LANDSCAPE) == RotationPolicy.SCREEN_ORIENTATION_UNSET
                        && RotationPolicy.resolveEffectiveActivityOrientation(true, empty, "android", false, RotationPolicy.SCREEN_ORIENTATION_PORTRAIT) == RotationPolicy.SCREEN_ORIENTATION_UNSET
                        && RotationPolicy.resolveEffectiveActivityOrientation(true, empty, "com.android.systemui", false, RotationPolicy.SCREEN_ORIENTATION_PORTRAIT) == RotationPolicy.SCREEN_ORIENTATION_UNSET
                        && !RotationPolicy.shouldAllowLauncher180(true, homeModes, "com.home.keep")
                        && !RotationPolicy.shouldAllowLauncher180(true, homeModes, "com.home.land")
                        && RotationPolicy.resolveHomePortraitResetRotation(true, homeModes, "com.home.keep", 2) == 0
                        && RotationPolicy.resolveHomePortraitResetRotation(true, homeModes, "com.home.land", 2) == 0
                        && RotationPolicy.shouldResetLandscapeOnHome(true, homeModes, "com.home.keep")
                        && !RotationPolicy.shouldResetLandscapeOnHome(true, homeModes, "com.home.land"));

        check("Landscape Recents portrait-0 guard for OplusLauncher",
                RotationPolicy.shouldPreserveHomeFixedPortrait0(true, RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT, 1, 0)
                        && RotationPolicy.shouldPreserveHomeFixedPortrait0(true, RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT, 3, 0)
                        && !RotationPolicy.shouldPreserveHomeFixedPortrait0(true, RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT, 2, 0)
                        && !RotationPolicy.shouldPreserveHomeFixedPortrait0(true, RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT, 0, 0)
                        && !RotationPolicy.shouldPreserveHomeFixedPortrait0(true, RotationPolicy.SCREEN_ORIENTATION_USER, 1, 0)
                        && !RotationPolicy.shouldPreserveHomeFixedPortrait0(false, RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT, 1, 0)
                        && !RotationPolicy.shouldPreserveHomeFixedPortrait0(true, RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT, 1, 2)
                        && RotationPolicy.resolveEffectiveActivityOrientation(true, empty, "com.android.launcher", true,
                        RotationPolicy.SCREEN_ORIENTATION_PORTRAIT) == RotationPolicy.SCREEN_ORIENTATION_UNSET
                        && RotationPolicy.resolveEffectiveActivityOrientation(true, empty, "com.android.launcher", true, 5)
                        == RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT
                        && RotationPolicy.resolveEffectiveActivityOrientation(true, empty, "com.example.home", true,
                        RotationPolicy.SCREEN_ORIENTATION_PORTRAIT) == RotationPolicy.SCREEN_ORIENTATION_USER_PORTRAIT);

        check("InputConsumerProxy ROTATION_180 target rotation resolution",
                RotationPolicy.resolveInputConsumerTargetRotation(0, 2, 2) == 2
                        && RotationPolicy.resolveInputConsumerTargetRotation(0, 0, 2) == 0
                        && RotationPolicy.resolveInputConsumerTargetRotation(0, 0, 1) == 0
                        && RotationPolicy.resolveInputConsumerTargetRotation(0, 1, 1) == 0
                        && RotationPolicy.resolveInputConsumerTargetRotation(0, 0, 0) == 0
                        && RotationPolicy.resolveInputConsumerTargetRotation(2, 2, 2) == 2);
    }

    private static void testMultiWindowFilter() {
        check("multi-window target filter",
                !ConfigData.isForceMultiWindowEligibleTarget(null)
                        && !ConfigData.isForceMultiWindowEligibleTarget("")
                        && !ConfigData.isForceMultiWindowEligibleTarget("com.android.systemui")
                        && !ConfigData.isForceMultiWindowEligibleTarget("com.android.systemui/.Main")
                        && !ConfigData.isForceMultiWindowEligibleTarget("com.android.launcher")
                        && !ConfigData.isForceMultiWindowEligibleTarget("com.android.launcher/com.android.launcher3.Launcher")
                        && ConfigData.isForceMultiWindowEligibleTarget("com.example.app")
                        && ConfigData.isForceMultiWindowEligibleTarget("com.example.app/.MainActivity"));
    }
}
