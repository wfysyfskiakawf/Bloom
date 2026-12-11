package dev.bloom.mixin.autoterms;

import dev.bloom.autoterms.AutoTermsModule;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
public class MixinConnection {

    @Inject(
            method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V",
            at = @At("HEAD"))
    private void autoterms$read(ChannelHandlerContext context, Packet<?> packet, CallbackInfo ci) {
        AutoTermsModule mod = AutoTermsModule.instance();
        if (mod == null || ((Connection) (Object) this).getReceiving() != PacketFlow.CLIENTBOUND) {
            return;
        }
        if (packet instanceof ClientboundPingPacket) {

            mod.clock().onPing(System.nanoTime());
        }
        if (mod.config().enabled()) {
            mod.autoTerms().onPacketReceived(packet);
        }
    }

    @Inject(
            method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;Z)V",
            at = @At("HEAD"))
    private void autoterms$send(Packet<?> packet, ChannelFutureListener listener, boolean flush, CallbackInfo ci) {
        AutoTermsModule mod = AutoTermsModule.instance();
        if (mod != null && mod.config().enabled()
                && ((Connection) (Object) this).getReceiving() == PacketFlow.CLIENTBOUND) {
            mod.autoTerms().onPacketSend(packet);
        }
    }
}
