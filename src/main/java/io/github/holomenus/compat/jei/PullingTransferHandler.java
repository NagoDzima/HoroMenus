package io.github.holomenus.compat.jei;

import io.github.holomenus.client.ClientPull;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * Wraps JEI's normal "+" transfer. If items are missing but your pinned chests have them, the button stays usable;
 * pressing it first brings the missing items into your inventory, then runs JEI's own transfer.
 */
final class PullingTransferHandler<C extends AbstractContainerMenu, R> implements IRecipeTransferHandler<C, R> {
    private static final IRecipeTransferError HINT = new IRecipeTransferError() {
        @Override
        public Type getType() {
            return Type.COSMETIC; // transfer still allowed, just shows the tooltip
        }

        @Override
        public List<Component> getTooltip() {
            return List.of(Component.translatable("holomenus.pull.hint").withStyle(ChatFormatting.GOLD));
        }

        @Override
        public int getButtonHighlightColor() {
            return 0x80FFD040;
        }
    };

    private final IRecipeTransferHandler<C, R> delegate;

    PullingTransferHandler(IRecipeTransferHandler<C, R> delegate) {
        this.delegate = delegate;
    }

    @Override
    public Class<? extends C> getContainerClass() {
        return delegate.getContainerClass();
    }

    @Override
    public Optional<MenuType<C>> getMenuType() {
        return delegate.getMenuType();
    }

    @Override
    public RecipeType<R> getRecipeType() {
        return delegate.getRecipeType();
    }

    @Override
    public IRecipeTransferError transferRecipe(C menu, R recipe, IRecipeSlotsView view, Player player,
                                               boolean maxTransfer, boolean doTransfer) {
        IRecipeTransferError error = delegate.transferRecipe(menu, recipe, view, player, maxTransfer, false);
        if (error == null || error.getType().allowsTransfer) {
            return doTransfer ? delegate.transferRecipe(menu, recipe, view, player, maxTransfer, true) : error;
        }
        if (error.getType() != IRecipeTransferError.Type.USER_FACING || !ClientPull.enabled()) {
            return error;
        }
        List<List<ItemStack>> inputs = inputs(view);
        if (!ClientPull.canCover(inputs)) {
            return error;
        }
        if (!doTransfer) {
            return HINT;
        }
        ClientPull.request(inputs, maxTransfer ? 64 : 1,
                () -> delegate.transferRecipe(menu, recipe, view, player, maxTransfer, true));
        return null;
    }

    private static List<List<ItemStack>> inputs(IRecipeSlotsView view) {
        List<List<ItemStack>> out = new ArrayList<>();
        for (IRecipeSlotView slot : view.getSlotViews(RecipeIngredientRole.INPUT)) {
            List<ItemStack> alts = slot.getItemStacks().filter(s -> !s.isEmpty()).toList();
            if (!alts.isEmpty()) {
                out.add(alts);
            }
        }
        return out;
    }
}
