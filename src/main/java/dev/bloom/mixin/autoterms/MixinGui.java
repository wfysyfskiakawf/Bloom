package dev.bloom.mixin.autoterms;

import dev.bloom.autoterms.AutoTermsModule;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class MixinGui {

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void autoterms$refuse(Screen screen, CallbackInfo ci) {
        AutoTermsModule mod = AutoTermsModule.active();
        if (screen != null && mod != null && mod.noGui().refuses(screen)) {
            ci.cancel();
        }
    }
}
