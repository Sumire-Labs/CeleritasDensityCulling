package com.sumirelabs.celeritasdensityculling.compat.pintonium;

import com.sumirelabs.celeritasdensityculling.client.gui.SettingsDraft;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig.Mode;
import java.util.Collection;
import java.util.Collections;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.text.ITextComponent;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.Control;
import org.taumc.celeritas.api.options.control.ControlElement;
import org.taumc.celeritas.api.options.structure.Option;
import org.taumc.celeritas.api.options.structure.OptionFlag;
import org.taumc.celeritas.api.options.structure.OptionImpact;
import org.taumc.celeritas.api.options.structure.OptionStorage;
import org.taumc.celeritas.impl.gui.compat.GuiGraphics;
import org.taumc.celeritas.impl.util.Dim2i;

/**
 * The Mode setting, as on the Celeritas page: its tooltip follows the selected value, and the edit is kept until
 * Apply. Pintonium's cycling control offers either every constant or no names of our own, so the control is ours:
 * it cycles through the allowed modes only (CUSTOM just when the file has custom tiers) and draws like Pintonium's.
 */
final class PintoniumModeOption implements Option<Mode> {
    private static final OptionIdentifier<Mode> ID = OptionIdentifier.create(PintoniumConfigPage.MOD, "mode", Mode.class);

    private final OptionStorage<?> storage;
    private final Supplier<Mode> getter;
    private final Consumer<Mode> setter;
    private final Control<Mode> control;
    private Mode modified;

    PintoniumModeOption(OptionStorage<?> storage, Mode[] allowed, Supplier<Mode> getter, Consumer<Mode> setter) {
        this.storage = storage;
        this.getter = getter;
        this.setter = setter;
        this.control = new ModeControl(this, allowed);
    }

    @Override
    public OptionIdentifier<Mode> getId() {
        return ID;
    }

    @Override
    public ITextComponent getName() {
        return PintoniumConfigPage.text("mode");
    }

    @Override
    public ITextComponent getTooltip() {
        return PintoniumConfigPage.text("mode." + SettingsDraft.key(getValue()) + ".tooltip");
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

    private record ModeControl(Option<Mode> option, Mode[] allowed) implements Control<Mode> {
        @Override
        public Option<Mode> getOption() {
            return option;
        }

        @Override
        public ControlElement<Mode> createElement(Dim2i dim) {
            return new Element(option, dim, allowed);
        }

        @Override
        public int getMaxWidth() {
            return 70;
        }
    }

    private static final class Element extends ControlElement<Mode> {
        private final Mode[] allowed;

        Element(Option<Mode> option, Dim2i dim, Mode[] allowed) {
            super(option, dim);
            this.allowed = allowed;
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            super.render(graphics, mouseX, mouseY, delta);
            ITextComponent name = PintoniumConfigPage.text("mode." + SettingsDraft.key(option.getValue()));
            drawString(graphics, name, dim.getLimitX() - getStringWidth(name) - 6, dim.getCenterY() - 4, 0xFFFFFFFF);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!option.isAvailable() || button != 0 || !dim.containsCursor(mouseX, mouseY)) return false;
            cycle(GuiScreen.isShiftKeyDown());
            playClickSound();
            return true;
        }

        @Override
        public boolean keyPressed(int key) {
            if (!option.isAvailable() || !isFocused() || !keySelected(key)) return false;
            cycle(GuiScreen.isShiftKeyDown());
            playClickSound();
            return true;
        }

        private void cycle(boolean backwards) {
            int index = java.util.Arrays.asList(allowed).indexOf(option.getValue());
            option.setValue(allowed[Math.floorMod(index + (backwards ? -1 : 1), allowed.length)]);
        }
    }
}
