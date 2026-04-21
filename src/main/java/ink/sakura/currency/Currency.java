package ink.sakura.currency;

import java.util.List;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Currency.MODID)
public class Currency {
    public static final String MODID = "currency";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(Registries.MENU, MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredItem<Item> CURRENCY_1 = ITEMS.registerSimpleItem("currency_1");
    public static final DeferredItem<Item> CURRENCY_5 = ITEMS.registerSimpleItem("currency_5");
    public static final DeferredItem<Item> CURRENCY_10 = ITEMS.registerSimpleItem("currency_10");
    public static final DeferredItem<Item> CURRENCY_100 = ITEMS.registerSimpleItem("currency_100");
    public static final DeferredItem<Item> CURRENCY_BAG = ITEMS.register("currency_bag", () -> new CurrencyBagItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<MenuType<?>, MenuType<CurrencyBagMenu>> CURRENCY_BAG_MENU = MENU_TYPES.register("currency_bag",
            () -> IMenuTypeExtension.create((containerId, inventory, data) -> new CurrencyBagMenu(containerId, inventory, data.readEnum(InteractionHand.class))));

    public static final List<DeferredItem<Item>> CURRENCY_ITEMS = List.of(CURRENCY_1, CURRENCY_5, CURRENCY_10, CURRENCY_100);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CURRENCY_TAB = CREATIVE_MODE_TABS.register("currency", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.currency"))
            .withTabsBefore(CreativeModeTabs.INGREDIENTS)
            .icon(() -> CURRENCY_100.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(CURRENCY_1.get());
                output.accept(CURRENCY_5.get());
                output.accept(CURRENCY_10.get());
                output.accept(CURRENCY_100.get());
                output.accept(CURRENCY_BAG.get());
            })
            .build());

    public Currency(IEventBus modEventBus, ModContainer modContainer) {
        ITEMS.register(modEventBus);
        MENU_TYPES.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
        modEventBus.addListener(CurrencyNetwork::register);
        NeoForge.EVENT_BUS.addListener(CurrencyTradeManager::onPlayerLogin);
        NeoForge.EVENT_BUS.addListener(CurrencyTradeManager::onPlayerLogout);
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    public static boolean isCurrency(Item item) {
        return item == CURRENCY_1.get()
                || item == CURRENCY_5.get()
                || item == CURRENCY_10.get()
                || item == CURRENCY_100.get();
    }
}
