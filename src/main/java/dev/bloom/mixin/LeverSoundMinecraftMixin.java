package dev.bloom.mixin;

import dev.bloom.LeverSound;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class LeverSoundMinecraftMixin {
	@Inject(method = "startAttack", at = @At("HEAD"))
	private void leversound$onAttack(CallbackInfoReturnable<Boolean> cir) {
		LeverSound.onAttack((Minecraft) (Object) this);
	}
}
