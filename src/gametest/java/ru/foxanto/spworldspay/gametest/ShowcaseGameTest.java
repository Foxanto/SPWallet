package ru.foxanto.spworldspay.gametest;

import com.mojang.datafixers.util.Pair;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.levelgen.Heightmap;
import ru.foxanto.spworldspay.api.Card;
import ru.foxanto.spworldspay.api.Transaction;
import ru.foxanto.spworldspay.client.SPWorldsPayClient;
import ru.foxanto.spworldspay.config.PanelSide;
import ru.foxanto.spworldspay.config.SPWorldsPayConfig;
import ru.foxanto.spworldspay.config.Theme;
import ru.foxanto.spworldspay.gui.Icons;
import ru.foxanto.spworldspay.gui.WalletScreen;
import ru.foxanto.spworldspay.gui.component.BankCard;
import ru.foxanto.spworldspay.storage.HistoryStorage;
import ru.foxanto.spworldspay.storage.HistoryStorage.Entry;
import ru.foxanto.spworldspay.storage.HistoryStorage.Kind;
import ru.foxanto.spworldspay.storage.TemplateStorage;
import ru.foxanto.spworldspay.util.CardInfoCache;
import ru.foxanto.spworldspay.util.DebugData;
import ru.foxanto.spworldspay.util.SPServer;
import ru.foxanto.spworldspay.util.TransferMode;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Presentation shots, not a test: run only with {@code -Dspworldspay.showcase=true}, when every other
 * test steps aside. A real world at golden hour, the showcase cards, 1920×1080, in Russian.
 */
public class ShowcaseGameTest implements FabricClientGameTest {
    private static final int WIDTH = 1920;
    private static final int HEIGHT = 1080;
    private static final long TIME = 11_600;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!DebugData.showcase()) return;

        context.getInput().resizeWindow(WIDTH, HEIGHT);
        context.runOnClient(client -> {
            client.options.guiScale().set(3);
            client.options.renderDistance().set(12);
            client.options.fov().set(80);
            SPWorldsPayConfig config = SPWorldsPayConfig.get();
            config.forceGuiScale = false;
            config.sidePanelCollapsed = false;
            config.theme = Theme.DARK;
            config.inventoryPanelSide = PanelSide.LEFT;
            config.orePanelSide = PanelSide.RIGHT;
            config.cardAmountFormat = ru.foxanto.spworldspay.config.AmountFormat.TOTAL;
        });
        setLanguage(context, "ru_ru");

        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(state -> state.setSeed("spworldspay"))
                .create()) {
            world.getServer().runCommand("gamemode creative @a");
            world.getServer().runCommand("weather clear 1000000");

            BlockPos spot = world.getServer().computeOnServer(server -> {
                ServerLevel level = server.overworld();
                Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(
                        biome -> biome.is(Biomes.CHERRY_GROVE), BlockPos.ZERO, 6400, 32, 64);
                return found == null ? BlockPos.ZERO : found.getFirst();
            });
            world.getServer().runCommand("tp @a " + spot.getX() + " 200 " + spot.getZ());
            context.waitTicks(40);
            int[] view = world.getServer().computeOnServer(server -> lookout(server.overworld(), spot));
            world.getServer().runCommand("tp @a " + view[0] + ".5 " + view[1] + " " + view[2] + ".5 " + view[3] + " 12");
            fillInventory(world);
            seedWallet(context);
            // Fetches the receiver's skin ahead, so the first shot of it already has it.
            context.setScreen(() -> new WalletScreen(SPServer.SP, "Foxanto", 250, "за алмазы"));
            context.runOnClient(client -> client.player.getInventory().setSelectedSlot(3));
            context.waitTicks(300);
            context.setScreen(() -> null);
            context.waitTicks(40);
            try {
                world.getClientWorld().waitForChunksRender();
            } catch (AssertionError slow) {
                // A big view takes long to build; whatever is there after a while will do.
                context.waitTicks(200);
            }
            context.waitTicks(60);

            // 1. The landscape with the HUD: favourite balances and money coming in.
            quiet(context, world, false);
            context.runOnClient(client -> {
                Card main = card("show-main");
                CardInfoCache.balanceChanged(main, 1_754);
                CardInfoCache.balanceFetched(main, 2_004, System.currentTimeMillis() + 1);
            });
            context.waitTicks(12);
            shoot(context, "01_hud_incoming");

            // 2. The wallet over the world.
            quiet(context, world, true);
            context.setScreen(() -> new WalletScreen(SPServer.SP));
            context.waitTicks(20);
            shoot(context, "02_wallet");

            // 3. A transfer by nickname, with the receiver's skin.
            context.setScreen(() -> new WalletScreen(SPServer.SP, "Foxanto", 250, "за алмазы"));
            context.waitTicks(80);
            shoot(context, "03_wallet_nickname");

            // 4. History.
            context.setScreen(() -> new WalletScreen(SPServer.SP));
            context.waitTicks(10);
            Ui.click(context, component -> component instanceof io.wispforest.owo.ui.component.LabelComponent label
                    && label.text().getString().endsWith("История"), "the History tab");
            context.waitTicks(10);
            shoot(context, "04_wallet_history");

            // 5. The card menu.
            context.setScreen(() -> new WalletScreen(SPServer.SP));
            context.waitTicks(10);
            context.runOnClient(client -> openCardMenu(client, "show-savings"));
            context.waitTicks(10);
            shoot(context, "05_card_menu");

            // 6. The light theme.
            context.runOnClient(client -> SPWorldsPayConfig.get().theme = Theme.LIGHT);
            context.setScreen(() -> new WalletScreen(SPServer.SP));
            context.waitTicks(20);
            shoot(context, "06_wallet_light");
            context.setScreen(() -> new WalletScreen(SPServer.SP, "Foxanto", 250, "за алмазы"));
            context.waitTicks(40);
            shoot(context, "07_wallet_light_nickname");
            context.runOnClient(client -> SPWorldsPayConfig.get().theme = Theme.DARK);

            // 7. The inventory: favourite cards on one side, the ore count on the other.
            context.setScreen(() -> null);
            world.getServer().runCommand("gamemode survival @a");
            context.waitTicks(10);
            quiet(context, world, false);
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(10);
            shoot(context, "08_inventory_panels");
            context.runOnClient(client -> SPWorldsPayConfig.get().theme = Theme.LIGHT);
            context.waitTicks(5);
            shoot(context, "09_inventory_panels_light");
            context.runOnClient(client -> SPWorldsPayConfig.get().theme = Theme.DARK);
            context.setScreen(() -> null);

            world.getServer().runCommand("gamemode creative @a");
            context.waitTicks(10);

            // 8. A shop stall with a payment sign, then the wallet it opens.
            buildStall(world);
            context.waitTicks(40);
            quiet(context, world, false);
            context.waitTicks(10);
            shoot(context, "10_shop_sign");
            context.setScreen(() -> new WalletScreen(SPServer.SP, new Transaction("Foxanto", 64, "Алмазы")));
            context.waitTicks(60);
            quiet(context, world, true);
            shoot(context, "11_wallet_from_sign");
            context.setScreen(() -> null);

            // 9. A chest full of ore and the ender chest.
            openChest(world);
            context.waitTicks(15);
            shoot(context, "12_chest_ores");
            context.setScreen(() -> null);
        }
    }

    /** The highest ground within 48 blocks of {@code centre}, and the way its horizon falls lowest: x, y, z, yaw. */
    private static int[] lookout(ServerLevel level, BlockPos centre) {
        int bestX = centre.getX(), bestZ = centre.getZ(), bestY = Integer.MIN_VALUE;
        for (int dx = -48; dx <= 48; dx += 4) {
            for (int dz = -48; dz <= 48; dz += 4) {
                int x = centre.getX() + dx, z = centre.getZ() + dz;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (y > bestY && open(level, x, y, z) && level.getBiome(new BlockPos(x, y, z)).is(Biomes.CHERRY_GROVE)) {
                    bestX = x; bestZ = z; bestY = y;
                }
            }
        }
        if (bestY == Integer.MIN_VALUE) bestY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bestX, bestZ);

        int yaw = 0;
        double lowest = Double.MAX_VALUE;
        for (int step = 0; step < 16; step++) {
            double angle = Math.toRadians(step * 22.5);
            double sum = 0;
            for (int d = 24; d <= 72; d += 8) {
                int x = bestX + (int) Math.round(-Math.sin(angle) * d);
                int z = bestZ + (int) Math.round(Math.cos(angle) * d);
                sum += level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            }
            if (sum < lowest) {
                lowest = sum;
                yaw = (int) Math.round(step * 22.5);
            }
        }
        return new int[] {bestX, bestY, bestZ, yaw};
    }

    /** Nothing taller than a step within two blocks, so the camera is not in a tree. */
    private static boolean open(ServerLevel level, int x, int y, int z) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz) > y + 1) return false;
            }
        }
        return true;
    }

    private static Card card(String id) {
        return SPWorldsPayClient.cards().cards(SPServer.SP).stream()
                .filter(card -> card.id().equals(id)).findFirst().orElseThrow();
    }

    private static void seedWallet(ClientGameTestContext context) {
        context.runOnClient(client -> {
            for (String id : List.of("show-main", "show-savings", "show-shop")) {
                if (!SPWorldsPayClient.cards().isFavourite(id)) SPWorldsPayClient.cards().toggleFavourite(id);
            }

            Card main = card("show-main");
            Card shop = card("show-shop");
            long now = System.currentTimeMillis();
            HistoryStorage history = SPWorldsPayClient.history();
            history.add(new Entry(now - 2 * 86_400_000L, "sp", main.id(), main.name(), Kind.IN, 640, null, null, null, 2_394, true));
            history.add(new Entry(now - 86_400_000L, "sp", main.id(), main.name(), Kind.OUT, 138, "12345", "Kirill", "аренда за ноябрь", 2_256, false));
            history.add(new Entry(now - 20 * 3_600_000L, "sp", shop.id(), shop.name(), Kind.IN, 96, null, null, null, 4_242, false));
            history.add(new Entry(now - 5 * 3_600_000L, "sp", main.id(), main.name(), Kind.OUT, 64, "00777", "Lumi", "алмазы", 2_192, false));
            history.add(new Entry(now - 3_600_000L, "sp", main.id(), main.name(), Kind.OUT, 438, "31337", "Foxanto", "незеритовая кирка", 1_754, false));

            TemplateStorage templates = SPWorldsPayClient.templates();
            if (templates.templates(SPServer.SP).isEmpty()) {
                templates.add(new TemplateStorage.Template("Аренда", "sp", TransferMode.NICKNAME, "Kirill", null, 138, "аренда"));
                templates.add(new TemplateStorage.Template("Налог", "sp", TransferMode.NUMBER, "00001", "00001", 16, "налог города"));
            }
        });
    }

    private static void fillInventory(TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Inventory inventory = player.getInventory();
                inventory.clearContent();
                inventory.setItem(0, new ItemStack(Items.NETHERITE_PICKAXE));
                inventory.setItem(1, new ItemStack(Items.DIAMOND_SWORD));
                inventory.setItem(2, new ItemStack(Items.CHERRY_SAPLING, 16));
                inventory.setItem(3, new ItemStack(Items.LANTERN, 8));
                inventory.setItem(4, new ItemStack(Items.ENDER_CHEST));
                inventory.setItem(5, new ItemStack(Items.SPYGLASS));
                inventory.setItem(6, new ItemStack(Items.GOLDEN_CARROT, 48));
                inventory.setItem(7, new ItemStack(Items.FIREWORK_ROCKET, 64));
                inventory.setItem(8, new ItemStack(Items.ELYTRA));
                inventory.setItem(9, new ItemStack(Items.DEEPSLATE_DIAMOND_ORE, 64));
                inventory.setItem(10, new ItemStack(Items.DEEPSLATE_DIAMOND_ORE, 64));
                inventory.setItem(11, new ItemStack(Items.DIAMOND_ORE, 37));
                ItemStack box = new ItemStack(Items.PINK_SHULKER_BOX);
                box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(
                        new ItemStack(Items.DEEPSLATE_DIAMOND_ORE, 64), new ItemStack(Items.DEEPSLATE_DIAMOND_ORE, 64),
                        new ItemStack(Items.DIAMOND_ORE, 64))));
                inventory.setItem(12, box);
                inventory.setItem(18, new ItemStack(Items.CHERRY_LOG, 64));
                inventory.setItem(19, new ItemStack(Items.CHERRY_PLANKS, 64));
                inventory.setItem(20, new ItemStack(Items.PINK_PETALS, 32));
                inventory.setItem(27, new ItemStack(Items.TORCH, 64));
                inventory.setItem(28, new ItemStack(Items.COOKED_BEEF, 32));
                inventory.setSelectedSlot(3);
            }
        });
    }

    /** A barrel with the payment sign on top, a chest and lanterns, two blocks in front of the player. */
    private static void buildStall(TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ServerLevel level = server.overworld();
            BlockPos feet = player.blockPosition();
            BlockPos stand = feet.north(3);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = 0; dy <= 3; dy++) level.setBlockAndUpdate(stand.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(stand.offset(dx, -1, dz), Blocks.CHERRY_PLANKS.defaultBlockState());
                }
            }
            level.setBlockAndUpdate(stand, Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(stand.west(), Blocks.CHEST.defaultBlockState());
            level.setBlockAndUpdate(stand.east(), Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(stand.west().above(), Blocks.LANTERN.defaultBlockState());
            level.setBlockAndUpdate(stand.east().above(), Blocks.DIAMOND_BLOCK.defaultBlockState());
            BlockPos signPos = stand.above();
            level.setBlockAndUpdate(signPos, Blocks.CHERRY_SIGN.defaultBlockState());
            if (level.getBlockEntity(signPos) instanceof SignBlockEntity sign) {
                Component[] lines = {Component.literal("==-Шоп-=="), Component.literal("Алмазы : 64 АР"),
                        Component.literal("Foxanto"), Component.literal("==-Шоп-==")};
                sign.setText(new SignText(lines, lines, DyeColor.BLACK, true), true);
            }
            player.connection.teleport(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, 180F, 8F);
        });
    }

    private static void openChest(TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            BlockPos pos = player.blockPosition().north(3).west();
            if (player.level().getBlockEntity(pos) instanceof ChestBlockEntity chest) {
                ItemStack box = new ItemStack(Items.PURPLE_SHULKER_BOX);
                box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(
                        new ItemStack(Items.DEEPSLATE_DIAMOND_ORE, 64), new ItemStack(Items.DIAMOND_ORE, 32))));
                chest.setItem(0, new ItemStack(Items.DIAMOND_ORE, 64));
                chest.setItem(1, new ItemStack(Items.DEEPSLATE_DIAMOND_ORE, 64));
                chest.setItem(2, new ItemStack(Items.DEEPSLATE_DIAMOND_ORE, 23));
                chest.setItem(4, box);
                chest.setItem(9, new ItemStack(Items.EMERALD, 12));
                chest.setItem(13, new ItemStack(Items.CHERRY_SAPLING, 8));
                player.openMenu(chest);
            }
        });
    }

    private static void openCardMenu(Minecraft client, String id) {
        UIComponent found = Ui.find(client, component -> component instanceof BankCard card && card.card.id().equals(id));
        if (!(found instanceof BankCard card)) throw new AssertionError("no card " + id);
        try {
            Method open = WalletScreen.class.getDeclaredMethod("openCardMenu", BankCard.class, int[].class);
            open.setAccessible(true);
            open.invoke(client.screen, card, new int[] {card.x() + card.width() - 8, card.y() + 10});
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    /** Golden hour again, no chat, no toasts; {@code hideHud} for shots of a screen alone. */
    private static void quiet(ClientGameTestContext context, TestSingleplayerContext world, boolean hideHud) {
        world.getServer().runOnServer(server -> server.overworld().setDayTime(TIME));
        context.runOnClient(client -> {
            client.gui.getChat().clearMessages(false);
            client.getToastManager().clear();
            client.options.hideGui = hideHud;
        });
        context.waitTicks(2);
    }

    private static void shoot(ClientGameTestContext context, String name) {
        context.takeScreenshot(TestScreenshotOptions.of("showcase_" + name).withSize(WIDTH, HEIGHT));
    }

    private static void setLanguage(ClientGameTestContext context, String code) {
        CompletableFuture<Void> reload = context.computeOnClient(client -> {
            client.getLanguageManager().setSelected(code);
            client.options.languageCode = code;
            return client.reloadResourcePacks();
        });
        context.waitFor(client -> reload.isDone() && client.getOverlay() == null, 1200);
        context.waitTicks(5);
    }
}
