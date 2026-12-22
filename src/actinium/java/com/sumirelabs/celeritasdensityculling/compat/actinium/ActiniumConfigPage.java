package com.sumirelabs.celeritasdensityculling.compat.actinium;

import com.sumirelabs.celeritasdensityculling.CeleritasDensityCulling;
import com.sumirelabs.celeritasdensityculling.client.gui.ExcludedEntitiesScreen;
import com.sumirelabs.celeritasdensityculling.client.gui.SettingsDraft;
import com.sumirelabs.celeritasdensityculling.cull.CullConfig.Mode;
import dhj.embeddedt.embeddium.api.options.OptionIdentifier;
import dhj.embeddedt.embeddium.api.options.control.ExternalButtonControl;
import dhj.embeddedt.embeddium.api.options.control.SliderControl;
import dhj.embeddedt.embeddium.api.options.control.TickBoxControl;
import dhj.embeddedt.embeddium.api.options.structure.OptionGroup;
import dhj.embeddedt.embeddium.api.options.structure.OptionImpl;
import dhj.embeddedt.embeddium.api.options.structure.OptionPage;
import dhj.embeddedt.embeddium.api.options.structure.OptionStorage;
import dhj.embeddedt.embeddium.impl.gui.framework.TextComponent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

/**
 * The settings page in Actinium's video settings: the same page as compat.celeritas.CeleritasConfigPage (every
 * setting but update_ticks and debug, with enabled and tiers merged into Mode), built against Actinium's copy of
 * Celeritas's settings API, which has the same shape under the dhj.embeddedt.embeddium packages.
 *
 * <p>Actinium keeps an option's edit until Apply, then hands each changed value to its binding and calls the
 * storage's {@link #save} once. The bindings collect the edits in a {@link SettingsDraft}, which {@link #save} writes:
 * only the settings that changed, into the properties file. One instance per settings screen.
 */
final class ActiniumConfigPage implements OptionStorage<ActiniumConfigPage> {
    static final String MOD = CeleritasDensityCulling.MOD_ID;

    private final SettingsDraft draft = new SettingsDraft();

    OptionPage build() {
        ActiniumModeOption mode = new ActiniumModeOption(this, SettingsDraft.allowedModes(), () -> draft.current().mode(), draft::setMode);
        // the other settings are greyed out while Mode, as currently edited on the screen, is OFF
        java.util.function.BooleanSupplier cullingOn = () -> mode.getValue() != Mode.OFF;

        List<OptionGroup> groups = new ArrayList<>();
        groups.add(OptionGroup.createBuilder()
            .setId(OptionIdentifier.create(MOD, "culling"))
            .add(mode)
            .build());

        groups.add(OptionGroup.createBuilder()
            .setId(OptionIdentifier.create(MOD, "entities"))
            .add(OptionImpl.createBuilder(boolean.class, this)
                .setId(OptionIdentifier.create(MOD, "per_type", boolean.class))
                .setName(text("per_type"))
                .setTooltip(text("per_type.tooltip"))
                .setControl(TickBoxControl::new)
                .setEnabledPredicate(cullingOn)
                .setBinding((s, v) -> draft.edit(c -> c.withPerType(v), "per_type"), s -> draft.current().perType())
                .build())
            .add(OptionImpl.createBuilder(boolean.class, this)
                .setId(OptionIdentifier.create(MOD, "only_living", boolean.class))
                .setName(text("only_living"))
                .setTooltip(text("only_living.tooltip"))
                .setControl(TickBoxControl::new)
                .setEnabledPredicate(cullingOn)
                .setBinding((s, v) -> draft.edit(c -> c.withOnlyLiving(v), "only_living"), s -> draft.current().onlyLiving())
                .build())
            .add(OptionImpl.createBuilder(boolean.class, this)
                .setId(OptionIdentifier.create(MOD, "keep_named", boolean.class))
                .setName(text("keep_named"))
                .setTooltip(text("keep_named.tooltip"))
                .setControl(TickBoxControl::new)
                .setEnabledPredicate(cullingOn)
                .setBinding((s, v) -> draft.edit(c -> c.withKeepNamed(v), "keep_named"), s -> draft.current().keepNamed())
                .build())
            // opens ExcludedEntitiesScreen, which saves on its own; the option has no value. Actinium's own external button:
            // its screen only draws its own controls, and another Control class would take the video settings down
            .add(OptionImpl.createBuilder(Void.class, this)
                .setId(OptionIdentifier.create(MOD, "excluded_entities", Void.class))
                .setName(text("excluded_entities"))
                .setTooltip(text("excluded_entities.tooltip"))
                .setControl(o -> new ExternalButtonControl(o, parent -> Minecraft.getMinecraft().displayGuiScreen(new ExcludedEntitiesScreen(parent))))
                .setEnabledPredicate(cullingOn)
                .setBinding((s, v) -> { }, s -> null)
                .build())
            .build());

        groups.add(OptionGroup.createBuilder()
            .setId(OptionIdentifier.create(MOD, "sections"))
            // in half blocks: 0 to 8 blocks
            .add(OptionImpl.createBuilder(int.class, this)
                .setId(OptionIdentifier.create(MOD, "boundary_margin", int.class))
                .setName(text("boundary_margin"))
                .setTooltip(text("boundary_margin.tooltip"))
                .setControl(o -> new SliderControl(o, 0, 16, 1, v -> TextComponent.translatable(MOD + ".options.blocks", SettingsDraft.blocksText(v))))
                .setEnabledPredicate(cullingOn)
                // a margin from the file that isn't a half block stays as it is until the slider is moved
                .setBinding((s, v) -> draft.setMarginHalves(v), s -> draft.marginHalves())
                .build())
            .build());

        return new OptionPage(OptionIdentifier.create(MOD, "page"), TextComponent.translatable(MOD + ".options.page"), groups);
    }

    @Override
    public ActiniumConfigPage getData() {
        return this;
    }

    /** Actinium calls this once after applying the changed options. */
    @Override
    public void save() {
        draft.save();
    }

    static TextComponent text(String key) {
        return TextComponent.translatable(MOD + ".options." + key);
    }
}
