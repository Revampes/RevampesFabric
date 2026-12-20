package xyz.revampes.Revamp.mixin;

import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.server.network.EventLoopGroupHolder;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.revampes.Revamp.Revampes;
import xyz.revampes.Revamp.commands.Command;
import xyz.revampes.Revamp.commands.CommandManager;
import xyz.revampes.Revamp.events.impl.*;
import xyz.revampes.Revamp.modules.ModuleManager;
import xyz.revampes.Revamp.utility.Utils;

import java.net.InetSocketAddress;
import java.util.Iterator;

@Mixin(Connection.class)
public abstract class ConnectionMixin {
    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;genericsFtw(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;)V", shift = At.Shift.BEFORE), cancellable = true)
    private void onHandlePacket(ChannelHandlerContext channelHandlerContext, Packet<?> packet, CallbackInfo ci) {
        if (packet instanceof ClientboundBundlePacket bundle) {
            for (Iterator<Packet<? super ClientGamePacketListener>> it = bundle.subPackets().iterator(); it.hasNext(); ) {
                if (Revampes.EVENT_BUS.post(new ReceivePacketEvent(it.next(), (Connection) (Object) this)).isCancelled())
                    it.remove();
            }
        } else if (Revampes.EVENT_BUS.post(new ReceivePacketEvent(packet, (Connection) (Object) this)).isCancelled())
            ci.cancel();
    }

    @Inject(method = "connect(Ljava/net/InetSocketAddress;Lnet/minecraft/server/network/EventLoopGroupHolder;Lnet/minecraft/network/Connection;)Lio/netty/channel/ChannelFuture;", at = @At("HEAD"))
    private static void onConnect(InetSocketAddress address, EventLoopGroupHolder eventLoopGroupHolder, Connection connection, CallbackInfoReturnable<ChannelFuture> cir) {
        Revampes.EVENT_BUS.post(ServerConnectEndEvent.get(address));
    }

    @Inject(at = @At("HEAD"), method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V", cancellable = true)
    private void onSendPacketHead(Packet<?> packet, @Nullable ChannelFutureListener channelFutureListener, CallbackInfo ci) {
        if (Revampes.EVENT_BUS.post(new SendPacketEvent(packet, (Connection) (Object) this)).isCancelled()) {
            ci.cancel();
        }

        // A '/'-prefixed line is turned by the client into ServerboundChatCommandPacket (the leading
        // slash is stripped), so it never shows up here as a chat packet -- that is why /revampes
        // used to be sent to the server untouched. It is handled below ahead of the Commands check
        // because the menu must stay reachable while that module is off.
        if (packet instanceof ServerboundChatCommandPacket commandPacket) {
            String command = commandPacket.command();
            // Only intercept names that opted in; anything else must reach the server.
            if (CommandManager.resolve(CommandManager.SLASH_PREFIX + command) != null) {
                if (commandAllowedWhileCommandsDisabled(command)) {
                    handleCommand(command);
                    ci.cancel();
                    return;
                }
                if (ModuleManager.commands.isEnabled()) {
                    handleCommand(command);
                    ci.cancel();
                }
                return;
            }
            if (!ModuleManager.commands.isEnabled()) {
                return;
            }
            // A mistyped client command (/revampe instead of /revampes) used to be forwarded to the
            // server, which rejects it silently: the player saw *nothing* and assumed the client was
            // broken. Only report near-misses, so real server commands (/l, /is, ...) are untouched.
            String nearMiss = CommandManager.findSlashNearMiss(command);
            if (nearMiss != null) {
                Utils.addChatMessage("§cUnknown command. Did you mean §e/" + nearMiss + "§c?");
                ci.cancel();
            }
            return;
        }

        if (!ModuleManager.commands.isEnabled()) {
            return;
        }

        // ';' commands arrive as ordinary chat and never survive the module being off: that prefix
        // exists only as part of the command layer.
        if (packet instanceof ServerboundChatPacket chat) {
            String message = chat.message();
            if (message.startsWith(CommandManager.PREFIX)) {
                handleCommand(message.substring(CommandManager.PREFIX.length()));
                ci.cancel();
            }
        }
    }

    /**
     * Whether {@code input} names the one slash command that also works while the {@code Commands}
     * module is switched off. Kept separate from {@link CommandManager#resolve} so the exemption
     * lives with the command that opted in, not here.
     */
    @Unique
    private static boolean commandAllowedWhileCommandsDisabled(String input) {
        Command always = CommandManager.alwaysAvailableWithSlash();
        if (always == null) {
            return false;
        }
        String name = input.split(" ", 2)[0];
        return name.equalsIgnoreCase(always.getName())
                || (always.getAliases() != null && always.getAliases().equalsIgnoreCase(name));
    }

    @Unique
    private void handleCommand(String input) {
        String[] parts = input.split(" ");
        if (parts.length == 0) return;

        String commandName = parts[0];
        String[] args = new String[parts.length - 1];
        System.arraycopy(parts, 1, args, 0, args.length);

        Command command = CommandManager.getCommandByName(commandName.toLowerCase());

        if (command != null) {
            try {
                command.execute(args);
            } catch (Exception e) {
                Utils.addChatMessage("§cError executing command: " + e.getMessage());
            }
        } else {
            Utils.addChatMessage("§cUnknown command: " + commandName);
        }
    }
}