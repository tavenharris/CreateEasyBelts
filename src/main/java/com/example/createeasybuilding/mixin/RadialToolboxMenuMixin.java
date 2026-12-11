package com.example.createeasybuilding.mixin;

import com.example.createeasybuilding.client.ModKeyMappings;
import com.example.createeasybuilding.client.RadialToolboxMenuHotbarBridge;
import com.example.createeasybuilding.network.LoadToolboxHotbarPayload;
import com.mojang.blaze3d.platform.InputConstants;
import com.simibubi.create.content.equipment.toolbox.RadialToolboxMenu;
import com.simibubi.create.content.equipment.toolbox.ToolboxBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Reuses Create's native {@link RadialToolboxMenu} UI when opened with the
 * Load Toolbox to Hotbar keybind, equipping all 8 compartments into slots 1..8 on selection.
 */
@Mixin(value = RadialToolboxMenu.class, remap = false)
public abstract class RadialToolboxMenuMixin {

    @Shadow
    private RadialToolboxMenu.State state;

    @Shadow
    private int hoveredSlot;

    @Shadow
    private boolean scrollMode;

    @Shadow
    private int scrollSlot;

    @Shadow
    private List<ToolboxBlockEntity> toolboxes;

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void createeasybuilding$selectToolboxForHotbar(
            double mouseX,
            double mouseY,
            int button,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!RadialToolboxMenuHotbarBridge.hotbarLoadMode || state != RadialToolboxMenu.State.SELECT_BOX) {
            return;
        }
        if (button != 0) {
            return;
        }

        int selected = scrollMode ? scrollSlot : hoveredSlot;
        if (selected >= 0 && selected < toolboxes.size()) {
            LoadToolboxHotbarPayload.sendToServer(toolboxes.get(selected).getBlockPos());
            ((RadialToolboxMenu) (Object) this).onClose();
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "keyReleased", at = @At("HEAD"), cancellable = true)
    private void createeasybuilding$releaseHotbarKey(
            int keyCode,
            int scanCode,
            int modifiers,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!RadialToolboxMenuHotbarBridge.hotbarLoadMode) {
            return;
        }
        InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
        if (!ModKeyMappings.TOOLBOX_HOTBAR.isActiveAndMatches(key)) {
            return;
        }

        int selected = scrollMode ? scrollSlot : hoveredSlot;
        if (state == RadialToolboxMenu.State.SELECT_BOX && selected >= 0 && selected < toolboxes.size()) {
            LoadToolboxHotbarPayload.sendToServer(toolboxes.get(selected).getBlockPos());
        }
        ((RadialToolboxMenu) (Object) this).onClose();
        cir.setReturnValue(true);
    }

    @Inject(method = "removed", at = @At("TAIL"))
    private void createeasybuilding$clearHotbarMode(CallbackInfo ci) {
        RadialToolboxMenuHotbarBridge.hotbarLoadMode = false;
    }
}
