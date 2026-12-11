package dev.bloom.mixin.autoterms;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.bloom.autoterms.AutoTermsModule;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Hud.class)
public class MixinHud {

    @WrapOperation(
            method =
                    "extractItemHotbar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;getSelectedSlot()I"))
    private int autoterms$shownSlot(Inventory inventory, Operation<Integer> original) {
        int selected = original.call(inventory);
        AutoTermsModule mod = AutoTermsModule.active();
        return mod == null ? selected : mod.noGui().shownSlot(selected);
    }
}
