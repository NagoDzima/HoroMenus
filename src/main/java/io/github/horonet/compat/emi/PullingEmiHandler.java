package io.github.horonet.compat.emi;

import dev.emi.emi.api.recipe.EmiPlayerInventory;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Widget;
import io.github.horonet.client.ClientPull;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/**
 * Wraps one of EMI's normal fill handlers. EMI sees your pinned chests as part of your inventory, so recipes
 * become fillable; when you fill, the missing items are first brought into your inventory, then EMI's own
 * handler does the real work with your real inventory.
 */
final class PullingEmiHandler<T extends AbstractContainerMenu> implements EmiRecipeHandler<T> {
    final StandardRecipeHandler<T> delegate;

    PullingEmiHandler(StandardRecipeHandler<T> delegate) {
        this.delegate = delegate;
    }

    @Override
    public EmiPlayerInventory getInventory(AbstractContainerScreen<T> screen) {
        EmiPlayerInventory base = delegate.getInventory(screen);
        if (!ClientPull.enabled()) {
            return base;
        }
        List<ItemStack> pinned = ClientPull.extraStacks(); // pinned chests + the network
        if (pinned.isEmpty()) {
            return base;
        }
        List<EmiStack> all = new ArrayList<>(base.inventory.size() + pinned.size());
        for (EmiStack s : base.inventory.values()) {
            all.add(s.copy());
        }
        for (ItemStack s : pinned) {
            all.add(EmiStack.of(s));
        }
        return new EmiPlayerInventory(all);
    }

    @Override
    public boolean supportsRecipe(EmiRecipe recipe) {
        return delegate.supportsRecipe(recipe);
    }

    @Override
    public boolean alwaysDisplaySupport(EmiRecipe recipe) {
        return delegate.alwaysDisplaySupport(recipe);
    }

    @Override
    public boolean canCraft(EmiRecipe recipe, EmiCraftContext<T> context) {
        return delegate.canCraft(recipe, context);
    }

    private EmiCraftContext<T> real(EmiCraftContext<T> context, int amount) {
        AbstractContainerScreen<T> screen = context.getScreen();
        return new EmiCraftContext<>(screen, delegate.getInventory(screen), context.getType(),
                context.getDestination(), amount);
    }

    /** True if your own inventory is not enough but pinned chests make up the difference. */
    private boolean needsPull(EmiRecipe recipe, EmiCraftContext<T> context) {
        return ClientPull.enabled() && !delegate.canCraft(recipe, real(context, context.getAmount()))
                && delegate.canCraft(recipe, context);
    }

    @Override
    public boolean craft(EmiRecipe recipe, EmiCraftContext<T> context) {
        if (!needsPull(recipe, context)) {
            return delegate.craft(recipe, real(context, context.getAmount()));
        }
        List<List<ItemStack>> inputs = new ArrayList<>();
        for (EmiIngredient ingredient : recipe.getInputs()) {
            if (ingredient.isEmpty()) {
                continue;
            }
            List<ItemStack> alts = new ArrayList<>();
            for (EmiStack s : ingredient.getEmiStacks()) {
                ItemStack is = s.getItemStack();
                if (!is.isEmpty()) {
                    alts.add(is);
                }
            }
            if (alts.isEmpty()) {
                continue;
            }
            long times = Math.max(1, Math.min(64, ingredient.getAmount()));
            for (long i = 0; i < times; i++) {
                inputs.add(alts);
            }
        }
        int wanted = context.getAmount();
        ClientPull.request(inputs, wanted, () -> {
            // craft as many as the real inventory now allows (a chest may have changed meanwhile)
            for (int n = wanted; n > 0; n--) {
                EmiCraftContext<T> ctx = real(context, n);
                if (delegate.canCraft(recipe, ctx)) {
                    delegate.craft(recipe, ctx);
                    return;
                }
            }
        });
        return true;
    }

    @Override
    public List<ClientTooltipComponent> getTooltip(EmiRecipe recipe, EmiCraftContext<T> context) {
        List<ClientTooltipComponent> list = new ArrayList<>(delegate.getTooltip(recipe, context));
        if (needsPull(recipe, context)) {
            list.add(ClientTooltipComponent.create(Component.translatable("horonet.pull.hint")
                    .withStyle(ChatFormatting.GOLD).getVisualOrderText()));
        }
        return list;
    }

    @Override
    public void render(EmiRecipe recipe, EmiCraftContext<T> context, List<Widget> widgets, GuiGraphics graphics) {
        delegate.render(recipe, context, widgets, graphics);
    }
}
