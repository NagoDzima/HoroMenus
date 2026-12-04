package io.github.horonet.lan;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import io.github.horonet.terminal.HoroRegistry;

/**
 * The network blocks: router, repeater, DHCP server, DNS server. A right-click shows what the block does for
 * its network (the router opens its settings); sneak + right-click with an empty hand shows the whole network.
 */
public class NetBlock extends Block implements EntityBlock {
    public final NetIndex.Kind kind;

    public NetBlock(Properties properties, NetIndex.Kind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(p -> new NetBlock(p, kind));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return kind == NetIndex.Kind.ROUTER ? new RouterBlockEntity(pos, state) : new NetNodeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || kind != NetIndex.Kind.ROUTER || type != HoroRegistry.ROUTER_BE.get()) {
            return null;
        }
        return (BlockEntityTicker<T>) (BlockEntityTicker<RouterBlockEntity>) RouterBlockEntity::serverTick;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player p && level.getBlockEntity(pos) instanceof RouterBlockEntity r) {
            r.setOwner(p);
            r.scan();
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResult.CONSUME;
        }
        RouterBlockEntity router = level.getBlockEntity(pos) instanceof RouterBlockEntity r ? r : NetIndex.covering(level, pos);
        if (player.isShiftKeyDown()) {
            if (router == null) {
                sp.displayClientMessage(Component.translatable("horonet.net.no_network"), true);
            } else {
                NetView.toggle(sp, router);
            }
            return InteractionResult.CONSUME;
        }
        if (router == null) {
            sp.displayClientMessage(Component.translatable("horonet.net.no_network"), true);
            return InteractionResult.CONSUME;
        }
        switch (kind) {
            case ROUTER -> NetActions.openSettings(sp, router);
            case REPEATER -> sp.displayClientMessage(Component.translatable(
                    router.repeaters().contains(pos) ? "horonet.net.repeater_on" : "horonet.net.repeater_off",
                    router.ssid()), true);
            case DHCP -> sp.displayClientMessage(Component.translatable("horonet.net.dhcp_status",
                    router.ssid(), countAddressed(router)), true);
            case DNS -> sp.displayClientMessage(Component.translatable("horonet.net.dns_status", router.ssid()), true);
        }
        return InteractionResult.CONSUME;
    }

    private static int countAddressed(RouterBlockEntity r) {
        int n = 0;
        for (RouterBlockEntity.Device d : r.devices()) {
            if (d.ip > 0) {
                n++;
            }
        }
        return n;
    }
}
