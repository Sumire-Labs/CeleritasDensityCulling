package com.sumirelabs.celeritasdensityculling.client.gui;

import com.sumirelabs.celeritasdensityculling.cull.CullConfig;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig.Mode;
import com.sumirelabs.celeritasdensityculling.cull.DensityCuller;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * The edits of one settings screen until they are saved: the Celeritas page (compat/celeritas) and
 * {@link DensityCullingScreen} both keep their edits here and save them at once (Apply, Done). Saving writes only the
 * settings that were edited into the properties file (DensityCuller.save), which keeps its comments, so a setting the
 * screen never touched keeps the value it has in the file even when the screen shows it differently (a margin that is
 * not a half block, for one).
 */
public final class SettingsDraft {
    /** The settings with the edits applied, null while there are none, and the names of the settings edited. */
    private CullConfig pending;
    private final Set<String> touched = new LinkedHashSet<>();

    public CullConfig current() {
        return pending != null ? pending : DensityCuller.config();
    }

    public boolean edited() {
        return pending != null;
    }

    public void edit(UnaryOperator<CullConfig> change, String... settings) {
        pending = change.apply(current());
        touched.addAll(List.of(settings));
    }

    /**
     * Mode as picked on the file's settings, whatever modes were picked before it: OFF and CUSTOM keep the file's
     * tiers. (A screen that cycles through the modes would otherwise leave OFF with the tiers of the mode before it.)
     */
    public void setMode(Mode mode) {
        CullConfig picked = DensityCuller.config().withMode(mode);
        edit(c -> new CullConfig(picked.enabled(), picked.tiers(), c.perType(), c.onlyLiving(), c.keepNamed(), c.excluded(),
            c.boundaryMargin(), c.updateTicks(), c.debug()), "enabled", "tiers");
    }

    /** The section border margin in half blocks, as the slider shows it. */
    public int marginHalves() {
        return toHalves(current().boundaryMargin());
    }

    /** A margin that isn't a half block stays as it is in the file until the slider is moved off its rounded value. */
    public void setMarginHalves(int halves) {
        if (halves != marginHalves()) edit(c -> c.withBoundaryMargin(halves / 2.0), "boundary_margin");
    }

    /** Writes the edited settings to the file (applied right away) and forgets the edits. */
    public void save() {
        if (pending == null) return;
        Map<String, String> changes = DensityCuller.config().changesTo(pending);
        changes.keySet().retainAll(touched);
        discard();
        DensityCuller.save(changes);
    }

    public void discard() {
        pending = null;
        touched.clear();
    }

    /** The modes to choose from: CUSTOM only while the file has tiers that are neither preset (picking it keeps them). */
    public static Mode[] allowedModes() {
        CullConfig live = DensityCuller.config();
        boolean custom = !live.tiers().equals(CullConfig.HIGH_TIERS) && !live.tiers().equals(CullConfig.LOW_TIERS);
        return custom ? Mode.values() : new Mode[] {Mode.OFF, Mode.LOW, Mode.HIGH};
    }

    /** The lang key suffix of a mode: off, low, high, custom. */
    public static String key(Mode mode) {
        return mode.name().toLowerCase(Locale.ROOT);
    }

    public static int toHalves(double blocks) {
        return (int) Math.round(blocks * 2);
    }

    /** "2", "3.5": half blocks as blocks, for the "%s blocks" label. */
    public static String blocksText(int halfBlocks) {
        return halfBlocks % 2 == 0 ? Integer.toString(halfBlocks / 2) : (halfBlocks / 2) + ".5";
    }
}
