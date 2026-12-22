package com.sumirelabs.celeritasdensityculling.compat.actinium;

import com.sumirelabs.celeritasdensityculling.client.gui.SettingsDraft;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig.Mode;
import dhj.embeddedt.embeddium.api.options.OptionIdentifier;
import dhj.embeddedt.embeddium.api.options.control.Control;
import dhj.embeddedt.embeddium.api.options.control.CyclingControl;
import dhj.embeddedt.embeddium.api.options.structure.Option;
import dhj.embeddedt.embeddium.api.options.structure.OptionFlag;
import dhj.embeddedt.embeddium.api.options.structure.OptionImpact;
import dhj.embeddedt.embeddium.api.options.structure.OptionStorage;
import dhj.embeddedt.embeddium.impl.gui.framework.TextComponent;
import java.util.Collection;
import java.util.Collections;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The Mode setting. Its own {@link Option} rather than an OptionImpl because the tooltip follows the selected value
 * (each mode explains itself, as on the original's Sodium page) and OptionImpl's tooltip is fixed; Actinium asks
 * {@link #getTooltip} each time it draws one. Otherwise it behaves like OptionImpl: the edit is kept until Apply.
 *
 * <p>Actinium builds the page once per game (Celeritas builds it for each screen), so the modes offered are those of
 * the file at startup: CUSTOM only if it had custom tiers then. Actinium's screen shows a mode outside the list (the
 * file got custom tiers later) by its name and cycles on from the first one.
 */
final class ActiniumModeOption implements Option<Mode> {
    private static final OptionIdentifier<Mode> ID = OptionIdentifier.create(ActiniumConfigPage.MOD, "mode", Mode.class);

    private final OptionStorage<?> storage;
    private final Supplier<Mode> getter;
    private final Consumer<Mode> setter;
    private final Control<Mode> control;
    private Mode modified;

    ActiniumModeOption(OptionStorage<?> storage, Mode[] allowed, Supplier<Mode> getter, Consumer<Mode> setter) {
        this.storage = storage;
        this.getter = getter;
        this.setter = setter;
        TextComponent[] names = new TextComponent[allowed.length];
        for (int i = 0; i < allowed.length; i++) names[i] = ActiniumConfigPage.text("mode." + SettingsDraft.key(allowed[i]));
        // Actinium's screen only draws its own controls: another Control class would take the video settings down
        this.control = new CyclingControl<>(this, allowed, names);
    }

    @Override
    public OptionIdentifier<Mode> getId() {
        return ID;
    }

    @Override
    public TextComponent getName() {
        return ActiniumConfigPage.text("mode");
    }

    @Override
    public TextComponent getTooltip() {
        return ActiniumConfigPage.text("mode." + SettingsDraft.key(getValue()) + ".tooltip");
    }

    @Override
    public OptionImpact getImpact() {
        return null;
    }

    @Override
    public Control<Mode> getControl() {
        return control;
    }

    @Override
    public Mode getValue() {
        return modified != null ? modified : getter.get();
    }

    /** The value in the file, without the edit (Actinium's Option has this on top of Celeritas's). */
    @Override
    public Mode getAppliedValue() {
        return getter.get();
    }

    @Override
    public void setValue(Mode value) {
        modified = value;
    }

    @Override
    public void reset() {
        modified = null;
    }

    @Override
    public OptionStorage<?> getStorage() {
        return storage;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public boolean hasChanged() {
        return modified != null && modified != getter.get();
    }

    @Override
    public void applyChanges() {
        if (modified != null) {
            setter.accept(modified);
            modified = null;
        }
    }

    @Override
    public Collection<OptionFlag> getFlags() {
        return Collections.emptySet();
    }
}
