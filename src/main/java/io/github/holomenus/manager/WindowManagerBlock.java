package io.github.holomenus.manager;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Window Manager: a block that links nearby storages and machines and shows all of them in one window,
 * with real slots side by side. Sneak + right-click with an empty hand starts / ends linking mode
 * (handled in {@link Linking}); a normal right-click opens it.
 */
public class WindowManagerBlock extends Block implements EntityBlock {
    public static final MapCodec<WindowManagerBlock> CODEC = simpleCodec(WindowManagerBlock::new);

    public WindowManagerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WindowManagerBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof WindowManagerBlockEntity be) {
            ManagerMenu.open(sp, be);
        }
        return InteractionResult.CONSUME;
    }
}
