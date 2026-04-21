package ink.sakura.currency;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class CurrencyTradeManager {
    private static final int MAX_TRADE_DISTANCE_SQR = 16;
    private static final Map<UUID, TradeOffer> OFFERS = new LinkedHashMap<>();

    private CurrencyTradeManager() {
    }

    public static void setOffer(ServerPlayer seller, int price) {
        ItemStack itemInHand = seller.getMainHandItem();
        if (itemInHand.isEmpty()) {
            seller.displayClientMessage(Component.translatable("message.currency.trade.need_item"), true);
            return;
        }

        if (price <= 0) {
            seller.displayClientMessage(Component.translatable("message.currency.trade.invalid_price"), true);
            return;
        }

        TradeOffer offer = new TradeOffer(itemInHand, price);
        OFFERS.put(seller.getUUID(), offer);
        CurrencyNetwork.syncOfferToAll(seller.getUUID(), offer);
        seller.displayClientMessage(Component.translatable("message.currency.trade.offer_created", offer.item().getHoverName(), price), true);
    }

    public static void clearOffer(ServerPlayer seller, boolean notify) {
        if (OFFERS.remove(seller.getUUID()) != null) {
            CurrencyNetwork.clearOfferToAll(seller.getUUID());
            if (notify) {
                seller.displayClientMessage(Component.translatable("message.currency.trade.offer_cleared"), true);
            }
        }
    }

    public static void acceptOffer(ServerPlayer buyer, UUID sellerId) {
        if (buyer.getUUID().equals(sellerId)) {
            return;
        }

        ServerPlayer seller = buyer.server.getPlayerList().getPlayer(sellerId);
        if (seller == null || seller.level() != buyer.level() || buyer.distanceToSqr(seller) > MAX_TRADE_DISTANCE_SQR) {
            buyer.displayClientMessage(Component.translatable("message.currency.trade.too_far"), true);
            return;
        }

        TradeOffer offer = OFFERS.get(sellerId);
        if (offer == null) {
            buyer.displayClientMessage(Component.translatable("message.currency.trade.no_offer"), true);
            return;
        }

        if (getTotalCurrencyValue(buyer.getInventory()) < offer.price()) {
            buyer.displayClientMessage(Component.translatable("message.currency.trade.not_enough_money"), true);
            return;
        }

        if (!removeOfferedItem(seller, offer.item())) {
            clearOffer(seller, false);
            buyer.displayClientMessage(Component.translatable("message.currency.trade.sold_out"), true);
            seller.displayClientMessage(Component.translatable("message.currency.trade.offer_cleared"), true);
            return;
        }

        int totalCurrency = removeAllCurrencyValue(buyer.getInventory());
        giveCurrencyValue(buyer, totalCurrency - offer.price());
        giveCurrencyValue(seller, offer.price());

        ItemStack soldItem = offer.item().copy();
        buyer.getInventory().add(soldItem);
        if (!soldItem.isEmpty()) {
            buyer.drop(soldItem, false);
        }

        buyer.displayClientMessage(Component.translatable("message.currency.trade.success_buy", offer.item().getHoverName(), offer.price()), true);
        seller.displayClientMessage(Component.translatable("message.currency.trade.success_sell", offer.item().getHoverName(), offer.price(), buyer.getName()), true);

        if (!hasMatchingItem(seller.getInventory(), offer.item())) {
            clearOffer(seller, false);
        }
    }

    public static void sendAllOffersTo(ServerPlayer player) {
        for (Map.Entry<UUID, TradeOffer> entry : OFFERS.entrySet()) {
            CurrencyNetwork.syncOfferToPlayer(player, entry.getKey(), entry.getValue());
        }
    }

    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            sendAllOffersTo(serverPlayer);
        }
    }

    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            clearOffer(serverPlayer, false);
        }
    }

    private static boolean removeOfferedItem(ServerPlayer seller, ItemStack offerStack) {
        Inventory inventory = seller.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (ItemStack.isSameItemSameComponents(stack, offerStack) && stack.getCount() > 0) {
                stack.shrink(1);
                if (stack.isEmpty()) {
                    inventory.setItem(slot, ItemStack.EMPTY);
                }
                inventory.setChanged();
                return true;
            }
        }
        return false;
    }

    private static boolean hasMatchingItem(Inventory inventory, ItemStack offerStack) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (ItemStack.isSameItemSameComponents(stack, offerStack) && stack.getCount() > 0) {
                return true;
            }
        }
        return false;
    }

    private static int getTotalCurrencyValue(Inventory inventory) {
        int total = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && Currency.isCurrency(stack.getItem())) {
                total += stack.getCount() * getCurrencyValue(stack.getItem());
            }
        }
        return total;
    }

    private static int removeAllCurrencyValue(Inventory inventory) {
        int total = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && Currency.isCurrency(stack.getItem())) {
                total += stack.getCount() * getCurrencyValue(stack.getItem());
                inventory.setItem(slot, ItemStack.EMPTY);
            }
        }
        inventory.setChanged();
        return total;
    }

    private static void giveCurrencyValue(ServerPlayer player, int value) {
        if (value <= 0) {
            return;
        }

        for (CurrencyAmount amount : CurrencyAmount.ORDERED) {
            while (value >= amount.value()) {
                int count = Math.min(64, value / amount.value());
                ItemStack stack = new ItemStack(amount.item().get(), count);
                player.getInventory().add(stack);
                if (!stack.isEmpty()) {
                    player.drop(stack, false);
                }
                value -= count * amount.value();
            }
        }

        player.getInventory().setChanged();
    }

    private static int getCurrencyValue(Item item) {
        if (item == Currency.CURRENCY_100.get()) {
            return 100;
        }
        if (item == Currency.CURRENCY_10.get()) {
            return 10;
        }
        if (item == Currency.CURRENCY_5.get()) {
            return 5;
        }
        return 1;
    }

    private record CurrencyAmount(net.neoforged.neoforge.registries.DeferredItem<Item> item, int value) {
        private static final CurrencyAmount[] ORDERED = new CurrencyAmount[] {
                new CurrencyAmount(Currency.CURRENCY_100, 100),
                new CurrencyAmount(Currency.CURRENCY_10, 10),
                new CurrencyAmount(Currency.CURRENCY_5, 5),
                new CurrencyAmount(Currency.CURRENCY_1, 1)
        };
    }
}
