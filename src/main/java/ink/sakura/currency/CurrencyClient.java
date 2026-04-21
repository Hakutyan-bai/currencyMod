package ink.sakura.currency;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

@Mod(value = Currency.MODID, dist = Dist.CLIENT)
public class CurrencyClient {
    private static final String KEY_CATEGORY = "key.categories.currency";
    private static final KeyMapping OPEN_TRADE_KEY = new KeyMapping("key.currency.open_trade", GLFW.GLFW_KEY_O, KEY_CATEGORY);
    private static final KeyMapping ACCEPT_TRADE_KEY = new KeyMapping("key.currency.accept_trade", GLFW.GLFW_KEY_R, KEY_CATEGORY);
    private static final Map<UUID, TradeOffer> CLIENT_OFFERS = new HashMap<>();

    public CurrencyClient(IEventBus modEventBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modEventBus.addListener(CurrencyClient::registerMenuScreens);
        modEventBus.addListener(CurrencyClient::registerKeyMappings);
        NeoForge.EVENT_BUS.addListener(CurrencyClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(CurrencyClient::onRenderNameTag);
    }

    public static void handleOfferSync(CurrencyNetwork.SyncTradeOfferPayload payload) {
        if (payload.item().isEmpty() || payload.price() <= 0) {
            CLIENT_OFFERS.remove(payload.sellerId());
        } else {
            CLIENT_OFFERS.put(payload.sellerId(), new TradeOffer(payload.item(), payload.price()));
        }
    }

    private static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(Currency.CURRENCY_BAG_MENU.get(), CurrencyBagScreen::new);
    }

    private static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_TRADE_KEY);
        event.register(ACCEPT_TRADE_KEY);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null) {
            return;
        }

        while (OPEN_TRADE_KEY.consumeClick()) {
            if (minecraft.player.getMainHandItem().isEmpty()) {
                minecraft.player.displayClientMessage(Component.translatable("message.currency.trade.need_item"), true);
            } else {
                minecraft.setScreen(new TradeOfferScreen());
            }
        }

        while (ACCEPT_TRADE_KEY.consumeClick()) {
            Player target = getTargetedPlayer(minecraft);
            if (target == null) {
                minecraft.player.displayClientMessage(Component.translatable("message.currency.trade.look_at_player"), true);
                continue;
            }

            if (!CLIENT_OFFERS.containsKey(target.getUUID())) {
                minecraft.player.displayClientMessage(Component.translatable("message.currency.trade.no_offer"), true);
                continue;
            }

            PacketDistributor.sendToServer(new CurrencyNetwork.AcceptTradeOfferPayload(target.getUUID()));
        }
    }

    private static void onRenderNameTag(RenderNameTagEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        TradeOffer offer = CLIENT_OFFERS.get(player.getUUID());
        if (offer == null) {
            return;
        }

        Component content = event.getOriginalContent().copy()
                .append(Component.literal(" | "))
                .append(Component.translatable("message.currency.trade.tag", offer.item().getHoverName(), offer.price()));
        event.setContent(content);
    }

    private static Player getTargetedPlayer(Minecraft minecraft) {
        if (minecraft.hitResult instanceof EntityHitResult entityHitResult && entityHitResult.getEntity() instanceof Player player) {
            return player;
        }
        if (minecraft.crosshairPickEntity instanceof Player player) {
            return player;
        }
        return null;
    }

    private static class CurrencyBagScreen extends AbstractContainerScreen<CurrencyBagMenu> {
        private static final ResourceLocation CONTAINER_BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");

        private CurrencyBagScreen(CurrencyBagMenu menu, Inventory inventory, Component title) {
            super(menu, inventory, title);
            this.imageHeight = 132;
            this.inventoryLabelY = this.imageHeight - 94;
        }

        @Override
        protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
            int left = this.leftPos;
            int top = this.topPos;
            guiGraphics.blit(CONTAINER_BACKGROUND, left, top, 0, 0, this.imageWidth, 35);
            guiGraphics.blit(CONTAINER_BACKGROUND, left, top + 35, 0, 126, this.imageWidth, 96);
        }
    }
}
