import com.realme.config.ActionSpec;
import com.realme.config.BarPolicy;
import com.realme.config.ConfigData;
import com.realme.config.RotationPolicy;
import java.util.LinkedHashMap;
import java.util.Map;

/** Unit tests for ConfigData schema, JSON codec, COW invariants, clamping, and caps. */
public final class ConfigDataTest {

    private static int sPassed, sFailed;

    private static void check(String name, boolean cond) {
        if (cond) sPassed++;
        else { sFailed++; System.err.println("FAIL: " + name); }
    }

    public static void main(String[] args) {
        testDefaults();
        testRoundTripAllFeatures();
        testFrozenCowAndUnfreeze();
        testAppBarModesAndCaps();
        testMalformedAndClamping();
        System.out.println("ConfigDataTest finished: passed=" + sPassed + ", failed=" + sFailed);
        if (sFailed > 0) System.exit(1);
    }

    private static void testDefaults() {
        ConfigData d = new ConfigData();
        check("defaults off", !d.cornerLeftEnabled && !d.cornerRightEnabled && !d.isAnyCornerEnabled()
                && !d.dockSearchLongPressEnabled && ActionSpec.ACTION_CIRCLE_TO_SEARCH.equals(d.dockSearchLongPressAction)
                && !d.multiAppAudioEnabled && !d.gtLongPressBatterySaver
                && !d.unlimitedFloatingWindows && !d.forceAllAppsMultiWindow
                && !d.shouldHideStatusBar("com.example.app") && !d.shouldHideNavBar("com.example.app")
                && !d.redFirstClockDigit && !d.otaCardBgEnabled && !d.otaCardHideText && d.otaCardBgVersion == 0L
                && !d.collapsePageIndicatorGap && !d.collapseTopStatusGap
                && d.dockSearchWidthPx == -1 && d.dockSearchBottomMarginPx == -1 && d.dockSearchScalePercent == 100
                && !d.rotationSuggestion180);
    }

    private static void testRoundTripAllFeatures() {
        ConfigData c = new ConfigData();
        c.cornerLeftEnabled = true;
        c.cornerLeftAction = ActionSpec.ACTION_WALLET_POPUP;
        c.cornerRightEnabled = true;
        c.cornerRightAction = ActionSpec.PREFIX_TILE + "com.luckyzyx.luckytool/com.luckyzyx.luckytool.service.tiles.BypassPowerModeTile";
        c.powerLongPressEnabled = true;
        c.powerLongPressAction = ActionSpec.PREFIX_SHORTCUT + "com.google.android.youtube/search";
        c.qsSearchEnabled = true;
        c.qsSearchAction = ActionSpec.PREFIX_APP + "com.android.settings";
        c.dockSearchLongPressEnabled = true;
        c.dockSearchLongPressAction = ActionSpec.ACTION_GEMINI_FLOAT;
        c.multiAppAudioEnabled = true;
        c.gtLongPressBatterySaver = true;
        c.unlimitedFloatingWindows = true;
        c.forceAllAppsMultiWindow = true;
        c.hideStatusBar = true;
        c.hideNavBar = true;
        Map<String, Integer> bars = new LinkedHashMap<>();
        bars.put("com.example.chat", BarPolicy.BAR_PACKED_SHOW_BOTH);
        bars.put("com.android.launcher", BarPolicy.packBarModes(BarPolicy.BAR_MODE_HIDE, BarPolicy.BAR_MODE_DEFAULT));
        c.setAppBarModes(bars);
        c.redFirstClockDigit = true;
        c.otaCardBgEnabled = true;
        c.otaCardHideText = true;
        c.otaCardBgVersion = 1796365000000L;
        c.collapsePageIndicatorGap = true;
        c.collapseTopStatusGap = true;
        c.dockSearchWidthPx = 920;
        c.dockSearchBottomMarginPx = 12;
        c.dockSearchScalePercent = 112;
        c.rotationSuggestion180 = true;
        Map<String, Integer> rot = new LinkedHashMap<>();
        rot.put("com.oplus.camera", RotationPolicy.ROTATION_MODE_KEEP);
        rot.put("com.example.game", RotationPolicy.ROTATION_MODE_LANDSCAPE);
        c.setAppRotationModes(rot);

        ConfigData copy = c.copy();
        check("copy preserves fields", copy.dockSearchLongPressEnabled && copy.collapsePageIndicatorGap
                && copy.collapseTopStatusGap && copy.dockSearchWidthPx == 920 && copy.dockSearchBottomMarginPx == 12
                && copy.dockSearchScalePercent == 112 && copy.forceAllAppsMultiWindow && copy.rotationSuggestion180
                && copy.getRotationCustomizedAppCount() == 2);

        ConfigData p = ConfigData.parseValidatedJson(c.toJsonString());
        check("roundtrip parsed", p != null);
        if (p == null) return;
        check("actions roundtrip", p.cornerLeftEnabled && ActionSpec.ACTION_WALLET_POPUP.equals(p.cornerLeftAction)
                && p.cornerRightEnabled && c.cornerRightAction.equals(p.cornerRightAction)
                && p.powerLongPressEnabled && c.powerLongPressAction.equals(p.powerLongPressAction)
                && p.qsSearchEnabled && c.qsSearchAction.equals(p.qsSearchAction)
                && p.dockSearchLongPressEnabled && ActionSpec.ACTION_GEMINI_FLOAT.equals(p.dockSearchLongPressAction));
        check("booleans & geom roundtrip", p.multiAppAudioEnabled && p.gtLongPressBatterySaver
                && p.unlimitedFloatingWindows && p.forceAllAppsMultiWindow && p.redFirstClockDigit
                && p.otaCardBgEnabled && p.otaCardHideText && p.otaCardBgVersion == 1796365000000L
                && p.collapsePageIndicatorGap && p.collapseTopStatusGap
                && p.dockSearchWidthPx == 920 && p.dockSearchBottomMarginPx == 12 && p.dockSearchScalePercent == 112);
        check("bars & rotation roundtrip", p.hideStatusBar && p.hideNavBar
                && !p.shouldHideStatusBar("com.example.chat") && !p.shouldHideNavBar("com.example.chat")
                && p.shouldHideStatusBar("com.android.launcher")
                && p.rotationSuggestion180 && p.getRotationCustomizedAppCount() == 2
                && p.resolveEffectiveActivityOrientation("com.example.game", false, RotationPolicy.SCREEN_ORIENTATION_PORTRAIT)
                == RotationPolicy.SCREEN_ORIENTATION_USER_LANDSCAPE);

        ConfigData unknown = ConfigData.parseValidatedJson("{\"unknownFlag\":true,\"multiAppAudioEnabled\":true,\"barsExcludedApps\":[\"com.old.app\"]}");
        check("unknown & legacy keys ignored", unknown != null && unknown.multiAppAudioEnabled && !unknown.forceAllAppsMultiWindow);
    }

    private static void testFrozenCowAndUnfreeze() {
        ConfigData base = new ConfigData();
        Map<String, Integer> bars = new LinkedHashMap<>();
        bars.put("com.example.a", BarPolicy.packBarModes(BarPolicy.BAR_MODE_HIDE, BarPolicy.BAR_MODE_DEFAULT));
        base.setAppBarModes(bars);

        ConfigData parsed = ConfigData.parseValidatedJson(base.toJsonString());
        check("parsed not null", parsed != null);
        if (parsed == null) return;
        check("frozen status hide cached", parsed.hasAnyStatusHideRule() && !parsed.hasAnyNavHideRule());

        boolean threwBar = false, threwRot = false;
        try { parsed.appBarModes.put("com.x.y", BarPolicy.BAR_PACKED_HIDE_BOTH); } catch (UnsupportedOperationException e) { threwBar = true; }
        try { parsed.appRotationModes.put("com.x.y", RotationPolicy.ROTATION_MODE_KEEP); } catch (UnsupportedOperationException e) { threwRot = true; }
        check("frozen maps reject direct mutation", threwBar && threwRot);

        ConfigData copyFromFrozen = parsed.copy();
        copyFromFrozen.appBarModes.put("com.copy.only", BarPolicy.BAR_PACKED_HIDE_BOTH);
        copyFromFrozen.appRotationModes.put("com.copy.only", RotationPolicy.ROTATION_MODE_KEEP);
        check("copy of frozen is mutable & independent",
                copyFromFrozen.appBarModes.containsKey("com.copy.only")
                        && !parsed.appBarModes.containsKey("com.copy.only")
                        && !parsed.appRotationModes.containsKey("com.copy.only"));

        ConfigData nullMaps = new ConfigData();
        nullMaps.appBarModes = null;
        nullMaps.appRotationModes = null;
        ConfigData nullCopy = nullMaps.copy();
        nullMaps.setAppBarModes(null);
        nullMaps.setAppRotationModes(null);
        check("null maps handled safely",
                nullCopy.appBarModes != null && nullCopy.appBarModes.isEmpty()
                        && nullCopy.appRotationModes != null && nullCopy.appRotationModes.isEmpty()
                        && nullMaps.getCustomizedAppCount() == 0 && nullMaps.getRotationCustomizedAppCount() == 0);

        Map<String, Integer> rot = new LinkedHashMap<>();
        rot.put("com.example.rot", RotationPolicy.ROTATION_MODE_PORTRAIT);
        parsed.setAppRotationModes(rot);
        boolean unfreezeOk = true;
        try {
            parsed.appBarModes.put("com.example.b", BarPolicy.BAR_PACKED_SHOW_BOTH);
            parsed.appRotationModes.put("com.example.b", RotationPolicy.ROTATION_MODE_LANDSCAPE);
        } catch (UnsupportedOperationException e) { unfreezeOk = false; }
        check("unfreeze makes all maps mutable", unfreezeOk && !parsed.hasAnyNavHideRule() && parsed.hasAnyStatusHideRule());
    }

    private static void testAppBarModesAndCaps() {
        ConfigData p = ConfigData.parseValidatedJson(
                "{\"hideStatusBar\":false,\"hideNavBar\":false,"
                        + "\"appBarModes\":{\"com.a.b\":9,\"bad pkg\":{\"s\":2,\"n\":2},\"com.out.range\":{\"s\":99,\"n\":-1}}}");
        check("packed appBarModes parsed", p != null && !p.shouldHideStatusBar("com.a.b")
                && p.shouldHideNavBar("com.a.b") && p.hasAnyNavHideRule() && !p.hasAnyStatusHideRule()
                && p.getCustomizedAppCount() == 1);

        Map<String, Integer> manyBars = new LinkedHashMap<>(), manyRot = new LinkedHashMap<>();
        for (int i = 0; i < 600; i++) {
            manyBars.put("com.example.pkg" + i, BarPolicy.BAR_PACKED_HIDE_BOTH);
            manyRot.put("com.example.pkg" + i, RotationPolicy.ROTATION_MODE_KEEP);
        }
        ConfigData capped = new ConfigData();
        capped.setAppBarModes(manyBars);
        capped.setAppRotationModes(manyRot);
        check("rules capped at MAX_APP_BAR_RULES",
                capped.getCustomizedAppCount() == ConfigData.MAX_APP_BAR_RULES
                        && capped.getRotationCustomizedAppCount() == ConfigData.MAX_APP_BAR_RULES);

        ConfigData m0 = new ConfigData();
        check("hasAnyBarHideRule matrix",
                !m0.hasAnyBarHideRule() && !m0.hasAnyStatusHideRule() && !m0.hasAnyNavHideRule());
        m0.hideStatusBar = true;
        check("hasAnyBarHideRule global status", m0.hasAnyBarHideRule() && m0.hasAnyStatusHideRule() && !m0.hasAnyNavHideRule());
        m0.hideStatusBar = false;
        m0.hideNavBar = true;
        check("hasAnyBarHideRule global nav", m0.hasAnyBarHideRule() && !m0.hasAnyStatusHideRule() && m0.hasAnyNavHideRule());
        m0.hideNavBar = false;
        Map<String, Integer> showOnly = new LinkedHashMap<>();
        showOnly.put("com.only.show", BarPolicy.BAR_PACKED_SHOW_BOTH);
        m0.setAppBarModes(showOnly);
        check("hasAnyBarHideRule SHOW-only false", !m0.hasAnyBarHideRule());
        showOnly.put("com.only.hide", BarPolicy.packBarModes(BarPolicy.BAR_MODE_HIDE, BarPolicy.BAR_MODE_DEFAULT));
        m0.setAppBarModes(showOnly);
        check("hasAnyBarHideRule per-app status hide", m0.hasAnyBarHideRule() && m0.hasAnyStatusHideRule() && !m0.hasAnyNavHideRule());
    }

    private static void testMalformedAndClamping() {
        check("reject invalid json", ConfigData.parseValidatedJson(null) == null
                && ConfigData.parseValidatedJson("") == null && ConfigData.parseValidatedJson("{bad") == null);
        StringBuilder huge = new StringBuilder("{\"x\":\"");
        for (int i = 0; i < ConfigData.MAX_JSON_LENGTH + 10; i++) huge.append('a');
        huge.append("\"}");
        check("reject oversized json", ConfigData.parseValidatedJson(huge.toString()) == null);

        ConfigData s = ConfigData.parseValidatedJson(
                "{\"cornerLeftAction\":\"evil;cmd\",\"dockSearchLongPressAction\":\"invalid spec\","
                        + "\"otaCardBgVersion\":-42,\"dockSearchWidthPx\":100,\"dockSearchBottomMarginPx\":9999,\"dockSearchScalePercent\":250}");
        check("sanitized & clamped high", s != null
                && ActionSpec.ACTION_GEMINI_FLOAT.equals(s.cornerLeftAction)
                && ActionSpec.ACTION_CIRCLE_TO_SEARCH.equals(s.dockSearchLongPressAction)
                && s.otaCardBgVersion == 0L && s.dockSearchWidthPx == 400
                && s.dockSearchBottomMarginPx == 600 && s.dockSearchScalePercent == 140);

        ConfigData lo = ConfigData.parseValidatedJson("{\"dockSearchWidthPx\":0,\"dockSearchBottomMarginPx\":-5,\"dockSearchScalePercent\":20}");
        check("clamped low / auto", lo != null && lo.dockSearchWidthPx == -1 && lo.dockSearchBottomMarginPx == -1 && lo.dockSearchScalePercent == 70);

        ConfigData hi = ConfigData.parseValidatedJson("{\"dockSearchWidthPx\":9999,\"dockSearchBottomMarginPx\":0,\"dockSearchScalePercent\":100}");
        check("clamped width max & zero bottom preserved",
                hi != null && hi.dockSearchWidthPx == 1600 && hi.dockSearchBottomMarginPx == 0);

        ConfigData outClamp = new ConfigData();
        outClamp.dockSearchWidthPx = 2400;
        outClamp.dockSearchBottomMarginPx = 999;
        String outJson = outClamp.toJsonString();
        check("toJsonString clamps dock geom",
                outJson.contains("\"dockSearchWidthPx\":1600") && outJson.contains("\"dockSearchBottomMarginPx\":600"));
    }
}
