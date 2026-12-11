package dev.bloom.mixin;

import dev.bloom.DeathTick;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public class ClientCommonPacketListenerImplMixin {
	@Inject(method = "handlePing", at = @At("HEAD"))
	private void bloom$onPing(ClientboundPingPacket packet, CallbackInfo ci) {

		if (Minecraft.getInstance().isSameThread()) DeathTick.onServerTick();
	}
}
