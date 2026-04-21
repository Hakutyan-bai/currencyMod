package ink.sakura.currency;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class TradeOfferScreen extends Screen {
    private EditBox priceBox;

    public TradeOfferScreen() {
        super(Component.translatable("screen.currency.trade_offer"));
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        this.priceBox = this.addRenderableWidget(new EditBox(this.font, centerX - 70, centerY - 10, 140, 20,
                Component.translatable("screen.currency.trade_offer.price")));
        this.priceBox.setMaxLength(6);
        this.priceBox.setFilter(value -> value.isEmpty() || value.chars().allMatch(Character::isDigit));
        this.priceBox.setHint(Component.translatable("screen.currency.trade_offer.price_hint"));
        this.setInitialFocus(this.priceBox);

        this.addRenderableWidget(Button.builder(Component.translatable("screen.currency.trade_offer.publish"), button -> publishOffer())
                .bounds(centerX - 100, centerY + 24, 95, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.currency.trade_offer.clear"), button -> clearOffer())
                .bounds(centerX + 5, centerY + 24, 95, 20)
                .build());
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        int centerX = this.width / 2;
        int centerY = this.height / 2;
        ItemStack itemInHand = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getMainHandItem() : ItemStack.EMPTY;

        guiGraphics.drawCenteredString(this.font, this.title, centerX, centerY - 56, 0xFFFFFF);
        guiGraphics.drawCenteredString(this.font, Component.translatable("screen.currency.trade_offer.desc"), centerX, centerY - 40, 0xAFAFAF);
        guiGraphics.drawCenteredString(this.font, Component.translatable("screen.currency.trade_offer.current_item"), centerX, centerY - 22, 0xFFFFFF);

        if (!itemInHand.isEmpty()) {
            guiGraphics.renderItem(itemInHand, centerX - 8, centerY - 74);
            guiGraphics.renderItemDecorations(this.font, itemInHand, centerX - 8, centerY - 74);
            guiGraphics.drawCenteredString(this.font, itemInHand.getHoverName(), centerX, centerY - 88, 0xFFE082);
        } else {
            guiGraphics.drawCenteredString(this.font, Component.translatable("message.currency.trade.need_item"), centerX, centerY - 88, 0xFF7777);
        }

        guiGraphics.drawCenteredString(this.font, Component.translatable("screen.currency.trade_offer.price"), centerX, centerY - 26, 0xFFFFFF);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    private void publishOffer() {
        String value = this.priceBox.getValue();
        int price = value.isEmpty() ? 0 : Integer.parseInt(value);
        PacketDistributor.sendToServer(new CurrencyNetwork.SetTradeOfferPayload(price));
        this.onClose();
    }

    private void clearOffer() {
        PacketDistributor.sendToServer(new CurrencyNetwork.ClearTradeOfferPayload());
        this.onClose();
    }
}
