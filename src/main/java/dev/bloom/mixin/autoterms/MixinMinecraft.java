package dev.bloom.mixin.autoterms;

import dev.bloom.autoterms.AutoTermsModule;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MixinMinecraft {

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void autoterms$keybinds(CallbackInfo ci) {
        AutoTermsModule mod = AutoTermsModule.active();
        if (mod != null) {
            mod.noGui().onKeybinds((Minecraft) (Object) this);
        }
    }
}
