package ink.sakura.currency;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredItem;

public class CurrencyBagItem extends Item {
    public CurrencyBagItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack bagStack = player.getItemInHand(hand);

        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(
                    new SimpleMenuProvider((containerId, inventory, openingPlayer) -> new CurrencyBagMenu(containerId, inventory, hand),
                            Component.translatable(this.getDescriptionId())),
                    buffer -> buffer.writeEnum(hand));
        }

        return InteractionResultHolder.sidedSuccess(bagStack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltip, tooltipFlag);

        Map<Item, Integer> counts = getStoredCounts(stack);
        int occupiedSlots = 0;

        tooltip.add(Component.translatable("item.currency.currency_bag.tooltip.open").withStyle(ChatFormatting.GRAY));

        for (DeferredItem<Item> currencyItem : Currency.CURRENCY_ITEMS) {
            Item item = currencyItem.get();
            int count = counts.getOrDefault(item, 0);
            if (count > 0) {
                occupiedSlots++;
            }
            tooltip.add(Component.literal("- ")
                    .append(Component.translatable(item.getDescriptionId()))
                    .append(Component.literal(": " + count))
                    .withStyle(ChatFormatting.YELLOW));
        }

        tooltip.add(Component.translatable("item.currency.currency_bag.tooltip.slots", occupiedSlots, CurrencyBagMenu.BAG_SLOT_COUNT)
                .withStyle(ChatFormatting.GOLD));
    }

    private static Map<Item, Integer> getStoredCounts(ItemStack bagStack) {
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (DeferredItem<Item> currencyItem : Currency.CURRENCY_ITEMS) {
            counts.put(currencyItem.get(), 0);
        }

        ItemContainerContents contents = bagStack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        for (ItemStack storedStack : contents.nonEmptyItems()) {
            if (Currency.isCurrency(storedStack.getItem())) {
                counts.merge(storedStack.getItem(), storedStack.getCount(), Integer::sum);
            }
        }

        return counts;
    }
}
