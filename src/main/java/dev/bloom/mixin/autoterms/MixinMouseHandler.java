package dev.bloom.mixin.autoterms;

import dev.bloom.autoterms.AutoTermsModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MixinMouseHandler {

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void autoterms$scroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        AutoTermsModule mod = AutoTermsModule.active();
        if (mod != null && Minecraft.getInstance().gui.screen() == null && mod.noGui().scroll(xOffset, yOffset)) {
            ci.cancel();
        }
    }
}
