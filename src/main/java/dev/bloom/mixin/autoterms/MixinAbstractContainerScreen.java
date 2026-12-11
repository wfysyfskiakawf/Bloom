package dev.bloom.mixin.autoterms;

import dev.bloom.autoterms.AutoTermsModule;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public class MixinAbstractContainerScreen {

    @Inject(
            method =
                    "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void autoterms$blockManual(Slot slot, int slotId, int button, ContainerInput type, CallbackInfo ci) {
        AutoTermsModule mod = AutoTermsModule.active();
        if (mod != null && mod.autoTerms().blocksManualClick((AbstractContainerScreen<?>) (Object) this)) {
            ci.cancel();
        }
    }

    @Inject(method = "extractSlot", at = @At("HEAD"))
    private void autoterms$tint(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        AutoTermsModule mod = AutoTermsModule.active();
        if (mod != null) {
            mod.autoTerms().paintSlot(graphics, slot);
        }
    }
}
