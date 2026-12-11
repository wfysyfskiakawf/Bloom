package dev.bloom.mixin;

import dev.bloom.DeathTick;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {
	@Inject(method = "handleSetTime", at = @At("HEAD"))
	private void bloom$onTime(ClientboundSetTimePacket packet, CallbackInfo ci) {
		if (Minecraft.getInstance().isSameThread()) DeathTick.onTimeUpdate(packet.gameTime());
	}
}
