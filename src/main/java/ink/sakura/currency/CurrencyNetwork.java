package ink.sakura.currency;

import java.util.UUID;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class CurrencyNetwork {
    private static final String VERSION = "1";

    private CurrencyNetwork() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Currency.MODID, path));
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(Currency.MODID).versioned(VERSION);
        registrar.playToServer(SetTradeOfferPayload.TYPE, SetTradeOfferPayload.STREAM_CODEC, CurrencyNetwork::handleSetOffer);
        registrar.playToServer(AcceptTradeOfferPayload.TYPE, AcceptTradeOfferPayload.STREAM_CODEC, CurrencyNetwork::handleAcceptOffer);
        registrar.playToServer(ClearTradeOfferPayload.TYPE, ClearTradeOfferPayload.STREAM_CODEC, CurrencyNetwork::handleClearOffer);
        registrar.playToClient(SyncTradeOfferPayload.TYPE, SyncTradeOfferPayload.STREAM_CODEC, CurrencyNetwork::handleSyncOffer);
    }

    public static void syncOfferToAll(UUID sellerId, TradeOffer offer) {
        PacketDistributor.sendToAllPlayers(new SyncTradeOfferPayload(sellerId, offer.item(), offer.price()));
    }

    public static void clearOfferToAll(UUID sellerId) {
        PacketDistributor.sendToAllPlayers(new SyncTradeOfferPayload(sellerId, ItemStack.EMPTY, 0));
    }

    public static void syncOfferToPlayer(ServerPlayer player, UUID sellerId, TradeOffer offer) {
        PacketDistributor.sendToPlayer(player, new SyncTradeOfferPayload(sellerId, offer.item(), offer.price()));
    }

    private static void handleSetOffer(SetTradeOfferPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                CurrencyTradeManager.setOffer(serverPlayer, payload.price());
            }
        });
    }

    private static void handleAcceptOffer(AcceptTradeOfferPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                CurrencyTradeManager.acceptOffer(serverPlayer, payload.sellerId());
            }
        });
    }

    private static void handleClearOffer(ClearTradeOfferPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                CurrencyTradeManager.clearOffer(serverPlayer, true);
            }
        });
    }

    private static void handleSyncOffer(SyncTradeOfferPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> CurrencyClient.handleOfferSync(payload));
    }

    public record SetTradeOfferPayload(int price) implements CustomPacketPayload {
        public static final Type<SetTradeOfferPayload> TYPE = CurrencyNetwork.type("set_trade_offer");
        public static final StreamCodec<RegistryFriendlyByteBuf, SetTradeOfferPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT,
                SetTradeOfferPayload::price,
                SetTradeOfferPayload::new);

        @Override
        public Type<SetTradeOfferPayload> type() {
            return TYPE;
        }
    }

    public record AcceptTradeOfferPayload(UUID sellerId) implements CustomPacketPayload {
        public static final Type<AcceptTradeOfferPayload> TYPE = CurrencyNetwork.type("accept_trade_offer");
        public static final StreamCodec<RegistryFriendlyByteBuf, AcceptTradeOfferPayload> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC,
                AcceptTradeOfferPayload::sellerId,
                AcceptTradeOfferPayload::new);

        @Override
        public Type<AcceptTradeOfferPayload> type() {
            return TYPE;
        }
    }

    public record ClearTradeOfferPayload() implements CustomPacketPayload {
        public static final Type<ClearTradeOfferPayload> TYPE = CurrencyNetwork.type("clear_trade_offer");
        public static final StreamCodec<RegistryFriendlyByteBuf, ClearTradeOfferPayload> STREAM_CODEC = StreamCodec.unit(new ClearTradeOfferPayload());

        @Override
        public Type<ClearTradeOfferPayload> type() {
            return TYPE;
        }
    }

    public record SyncTradeOfferPayload(UUID sellerId, ItemStack item, int price) implements CustomPacketPayload {
        public static final Type<SyncTradeOfferPayload> TYPE = CurrencyNetwork.type("sync_trade_offer");
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncTradeOfferPayload> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC,
                SyncTradeOfferPayload::sellerId,
                ItemStack.OPTIONAL_STREAM_CODEC,
                SyncTradeOfferPayload::item,
                ByteBufCodecs.VAR_INT,
                SyncTradeOfferPayload::price,
                SyncTradeOfferPayload::new);

        @Override
        public Type<SyncTradeOfferPayload> type() {
            return TYPE;
        }
    }
}
