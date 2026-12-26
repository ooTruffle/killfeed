package com.ootruffle.killfeed.mixins;

import com.ootruffle.killfeed.KillTracker;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Reads chat messages (S02PacketChat; type 2 is the action bar, which is skipped). Injected after
 * checkThreadAndEnqueue so each message is only seen once, on the main thread.
 */
@Mixin(NetHandlerPlayClient.class)
public abstract class NetHandlerPlayClientMixin {

    private static final byte ACTION_BAR = 2;
    private static final String CHECK_THREAD =
            "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V";

    @Inject(method = "handleChat", at = @At(value = "INVOKE", target = CHECK_THREAD, shift = At.Shift.AFTER))
    private void killfeed$onHandleChat(S02PacketChat packetIn, CallbackInfo ci) {
        IChatComponent message = packetIn.getChatComponent();
        if (message == null || packetIn.getType() == ACTION_BAR) {
            return;
        }
        try {
            KillTracker.onMessage(message.getFormattedText());
        } catch (Throwable t) {
            System.err.println("[Kill Feed] Failed to read a chat message: " + t);
        }
    }
}
