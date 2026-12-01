package io.github.holomenus.network;

import io.github.holomenus.client.ClientPanels;
import io.github.holomenus.client.ClientPins;
import io.github.holomenus.client.ClientPull;
import io.github.holomenus.server.MenuTracker;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Network {
    private Network() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("8");

        // Client handlers live in client-only classes; a lambda body is only linked when it
        // actually runs, which never happens on a dedicated server.
        registrar.playToClient(MenuViewPayload.TYPE, MenuViewPayload.STREAM_CODEC,
                (payload, context) -> ClientPanels.handle(payload));
        registrar.playToClient(PinViewPayload.TYPE, PinViewPayload.STREAM_CODEC,
                (payload, context) -> ClientPins.handleView(payload));
        registrar.playToClient(ActiveStatePayload.TYPE, ActiveStatePayload.STREAM_CODEC,
                (payload, context) -> ClientPins.handleActive(payload));

        registrar.playToClient(PullDonePayload.TYPE, PullDonePayload.STREAM_CODEC,
                (payload, context) -> ClientPull.handleDone(payload));

        registrar.playToServer(PullRequestPayload.TYPE, PullRequestPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        MenuTracker.onPull(player, payload.token(), payload.sets(), payload.inputs());
                    }
                });
        registrar.playToServer(InventoryOpenPayload.TYPE, InventoryOpenPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        MenuTracker.onInventoryScreen(player, payload.open());
                    }
                });
        registrar.playToServer(PinSlotPayload.TYPE, PinSlotPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        MenuTracker.onPinSlot(player, payload.pinId(), payload.slot(), payload.button(), payload.shift());
                    }
                });
        registrar.playToClient(LinkSessionPayload.TYPE, LinkSessionPayload.STREAM_CODEC,
                (payload, context) -> io.github.holomenus.client.LinkHighlight.handle(payload));
        registrar.playToClient(BoundManagerPayload.TYPE, BoundManagerPayload.STREAM_CODEC,
                (payload, context) -> io.github.holomenus.client.ClientBinding.handle(payload));
        // both ways: client -> server "open my manager", server -> client "could not, open the inventory"
        registrar.playBidirectional(OpenBoundPayload.TYPE, OpenBoundPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        io.github.holomenus.manager.Binding.openBound(player);
                    } else {
                        io.github.holomenus.client.ClientBinding.refused();
                    }
                });
        registrar.playToServer(ManagerLayoutPayload.TYPE, ManagerLayoutPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player
                            && player.containerMenu instanceof io.github.holomenus.manager.ManagerMenu menu
                            && menu.containerId == payload.containerId()) {
                        menu.applyLayout(player, payload.sides(), payload.ranks());
                    }
                });
        registrar.playToServer(PinActionPayload.TYPE, PinActionPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        MenuTracker.onPinAction(player, payload.action(), payload.pinId());
                    }
                });
    }
}
