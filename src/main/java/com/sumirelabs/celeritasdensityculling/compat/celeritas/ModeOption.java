package com.sumirelabs.celeritasdensityculling.compat.celeritas;

import com.sumirelabs.celeritasdensityculling.client.gui.SettingsDraft;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig.Mode;
import java.util.Collection;
import java.util.Collections;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.Control;
import org.taumc.celeritas.api.options.control.CyclingControl;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionFlag;
import org.taumc.celeritas.api.options.structure.OptionImpact;
import org.taumc.celeritas.api.options.structure.OptionStorage;

/**
 * The Mode setting. Its own {@link Option} rather than an OptionImpl because the tooltip follows the selected value
 * (each mode explains itself, as on the original's Sodium page) and OptionImpl's tooltip is fixed; Celeritas asks
 * {@link #getTooltip} each time it draws one. Otherwise it behaves like OptionImpl: the edit is kept until Apply.
 */
final class ModeOption implements Option<Mode> {
    private static final OptionIdentifier<Mode> ID = OptionIdentifier.create(CeleritasConfigPage.MOD, "mode", Mode.class);

    private final OptionStorage<?> storage;
    private final Supplier<Mode> getter;
    private final Consumer<Mode> setter;
    private final Control<Mode> control;
    private Mode modified;

    ModeOption(OptionStorage<?> storage, Mode[] allowed, Supplier<Mode> getter, Consumer<Mode> setter) {
        this.storage = storage;
        this.getter = getter;
        this.setter = setter;
        TextComponent[] names = new TextComponent[allowed.length];
        for (int i = 0; i < allowed.length; i++) names[i] = CeleritasConfigPage.text("mode." + SettingsDraft.key(allowed[i]));
        this.control = new CyclingControl<>(this, allowed, names);
    }

    @Override
    public OptionIdentifier<Mode> getId() {
        return ID;
    }

    @Override
    public TextComponent getName() {
        return CeleritasConfigPage.text("mode");
    }

    @Override
    public TextComponent getTooltip() {
        return CeleritasConfigPage.text("mode." + SettingsDraft.key(getValue()) + ".tooltip");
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
