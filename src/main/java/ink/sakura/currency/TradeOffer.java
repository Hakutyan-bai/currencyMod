package ink.sakura.currency;

import net.minecraft.world.item.ItemStack;

public record TradeOffer(ItemStack item, int price) {
    public TradeOffer {
        item = item.copyWithCount(1);
    }
}
