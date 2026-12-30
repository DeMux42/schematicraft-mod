package com.schematicraft.bg2addon.client;

import com.direwolf20.buildinggadgets2.common.worlddata.BG2DataClient;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.schematicraft.bg2addon.SchematiCraftBG2;
import com.schematicraft.bg2addon.core.LoadReceiver;
import com.schematicraft.bg2addon.core.SchematiCraftState;
import com.schematicraft.bg2addon.core.TemplateCopy;
import com.schematicraft.bg2addon.core.UploadableCopies;
import com.schematicraft.bg2addon.integration.BG2GadgetHelper;
import com.schematicraft.bg2addon.network.LoadTemplatePayload;
import com.schematicraft.lib.client.gui.EditorJourney;
import com.schematicraft.lib.client.gui.LibraryScreen;
import com.schematicraft.lib.client.gui.LoadLimits;
import com.schematicraft.lib.client.gui.TargetCatalog;
import com.schematicraft.lib.client.gui.TargetDevice;
import com.schematicraft.lib.client.gui.UploadSource;
import com.schematicraft.lib.client.gui.Words;
import com.schematicraft.lib.core.UploadOutcome;
import com.schematicraft.lib.core.UploadRequest;
import com.schematicraft.lib.network.ServerMode;
import com.schematicraft.upload.EditorUpload;
import com.schematicraft.upload.Parcel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

public final class ClientSetup {
    public static final TargetDevice.Type GADGET_TARGET =
            TargetDevice.Type.of("buildinggadgets2:held_gadget");
    public static final TargetDevice.Type TEMPLATE_TARGET =
            TargetDevice.Type.of("buildinggadgets2:template_manager");

    private static final String GADGET_DEVICE = "Copy/Paste Gadget";
    private static final String TEMPLATE_DEVICE = "Template Manager";

    private ClientSetup() {}

    public static void onClientSetup(FMLClientSetupEvent event) {
        LibraryScreen.setLoadHandler(TEMPLATE_TARGET,
                bg2LoadHandler(BG2GadgetHelper::sendToTemplate));
        LibraryScreen.setLoadHandler(GADGET_TARGET,
                bg2LoadHandler(BG2GadgetHelper::sendToGadget));

        LoadLimits limits = new LoadLimits(
                100_000, 500_000, 8 * 1024 * 1024,
                "Minecraft caps NBT in a packet at 2 MB");
        LibraryScreen.setLoadLimits(GADGET_TARGET, limits);
        LibraryScreen.setLoadLimits(TEMPLATE_TARGET, limits);
        TargetCatalog.register(new TargetCatalog.Entry(
                GADGET_TARGET, GADGET_DEVICE,
                "buildinggadgets2:gadget_copy_paste", "Hold a Copy/Paste or Cut/Paste Gadget",
                "Load into Gadget", "Goes into the gadget you are holding",
                "gadget", "json", "BuildingGadgets"));
        TargetCatalog.register(new TargetCatalog.Entry(
                TEMPLATE_TARGET, TEMPLATE_DEVICE,
                "buildinggadgets2:template_manager", "Open one with paper in slot 1",
                "Load into Template", "Goes into slot 1. No gadget needed.",
                "template", "json", "BuildingGadgets",
                new TargetCatalog.Receiver(
                        () -> BG2GadgetHelper.templateSlotContents(
                                Minecraft.getInstance().player),
                        "Template", "Needs paper")));

        EditorJourney.registerHeldResolver(ClientSetup::resolveHeldJourney);
        ServerMode.registerCapabilityProbe(() -> {
            var connection = Minecraft.getInstance().getConnection();
            return connection != null
                    && connection.hasChannel(LoadTemplatePayload.TYPE.id());
        });
        SchematiCraftBG2.LOGGER.info("Schematicraft BG2 client setup complete");
    }

    @Nullable
    public static EditorJourney resolveHeldJourney(Player player) {
        ItemStack gadget = BG2GadgetHelper.heldGadget(player);
        if (gadget.isEmpty()) return null;

        if (!ServerMode.isDirectModeAvailable()) {
            return new EditorJourney(TargetDevice.blocked(GADGET_TARGET,
                    LoadBlockers.SERVER_LACKS_MOD, null), null, null, null);
        }

        return new EditorJourney(
                TargetDevice.of(GADGET_TARGET, TargetDevice.Mode.SERVER,
                        LoadBlockers.gadget(gadget)),
                new GadgetUploadSource(gadget), null, null);
    }

    public static EditorJourney templateJourney(AbstractContainerScreen<?> manager) {
        return new EditorJourney(
                TargetDevice.of(TEMPLATE_TARGET, TargetDevice.Mode.CLIENT_ONLY,
                        LoadBlockers.template(manager.getMenu())),
                new TemplateUploadSource(manager.getMenu()), manager, null);
    }

    private static LibraryScreen.LoadHandler bg2LoadHandler(
            Function<CompoundTag, CustomPacketPayload> payload) {
        return (target, data, schematicName) -> {
            String blocker = target.loadBlocker();
            if (blocker != null) return LibraryScreen.LoadResult.failure(blocker);

            List<String> droppedTypes = validateBlockNames(data);
            String error = BG2GadgetHelper.loadTemplate(data, payload);
            if (error != null) return LibraryScreen.LoadResult.failure(error);
            return droppedTypes.isEmpty()
                    ? LibraryScreen.LoadResult.dispatched(0)
                    : LibraryScreen.LoadResult.dispatchedPartial(0, droppedTypes);
        };
    }

    private static final class GadgetUploadSource implements UploadSource {
        private final ItemStack icon;

        private GadgetUploadSource(ItemStack gadget) {
            this.icon = gadget.copy();
        }

        @Override public String displayName() { return GADGET_DEVICE; }
        @Override public ItemStack icon() { return icon; }

        @Override
        public List<Candidate> listCandidates() {
            return UploadableCopies.among(SchematiCraftState.get().getClipboard(),
                            GadgetUploadSource::hasBlocks).stream()
                    .map(copy -> new Candidate(copy.getGadgetUuid().toString(),
                            copy.getDisplayName(), copy.getTimeAgo()))
                    .toList();
        }

        @Nullable
        @Override
        public String preferredCandidateId() {
            ItemStack held = BG2GadgetHelper.heldGadget(Minecraft.getInstance().player);
            UUID snapshot = UploadableCopies.snapshotOf(BG2GadgetHelper.copyOf(held),
                    SchematiCraftState.get().getClipboard(), GadgetUploadSource::hasBlocks);
            return snapshot == null ? null : snapshot.toString();
        }

        @Override
        public boolean stillUploadable(String candidateId) {
            return hasBlocks(UUID.fromString(candidateId));
        }

        @Override public String emptyHint() {
            return "Copy or cut a build with this gadget first";
        }

        @Override
        public CompletableFuture<UploadOutcome> submit(UploadRequest request) {
            return sendBlocks(blocksOf(UUID.fromString(request.buildId())), request);
        }

        private static boolean hasBlocks(UUID snapshot) {
            return !isEmpty(blocksOf(snapshot));
        }

        @Nullable
        private static ArrayList<StatePos> blocksOf(UUID snapshot) {
            return ClipboardPreviewRenderer.get().getClientData(snapshot);
        }
    }

    private static final class TemplateUploadSource implements UploadSource {
        private final AbstractContainerMenu manager;

        private TemplateUploadSource(AbstractContainerMenu manager) {
            this.manager = manager;
        }

        @Override public String displayName() { return TEMPLATE_DEVICE; }
        @Override public ItemStack icon() { return slot().copy(); }

        @Override
        public List<Candidate> listCandidates() {
            TemplateCopy inSlot = copyInSlot();
            if (inSlot == null || !stillUploadable(inSlot.id())) return List.of();
            return List.of(new Candidate(inSlot.id(), slot().getHoverName().getString(),
                    blocksOf(inSlot).size() + " blocks"));
        }

        @Nullable
        @Override
        public String preferredCandidateId() {
            TemplateCopy inSlot = copyInSlot();
            return inSlot != null && stillUploadable(inSlot.id()) ? inSlot.id() : null;
        }

        @Override
        public boolean stillUploadable(String candidateId) {
            TemplateCopy wanted = TemplateCopy.parse(candidateId);
            return wanted != null && !isEmpty(blocksOf(wanted))
                    && wanted.isUploadable(BG2DataClient.getCopyUUID(wanted.template()),
                            isManagerOpen(), copyInSlot());
        }

        @Override public String emptyHint() {
            return "Save or load a template into slot 1 first";
        }

        @Override
        public CompletableFuture<UploadOutcome> submit(UploadRequest request) {
            return stillUploadable(request.buildId())
                    ? sendBlocks(blocksOf(TemplateCopy.parse(request.buildId())), request)
                    : EditorUpload.refused(Words.BUILD_UNAVAILABLE);
        }

        private boolean isManagerOpen() {
            return BG2GadgetHelper.isOpen(manager, Minecraft.getInstance().player);
        }

        private ItemStack slot() {
            return isManagerOpen()
                    ? BG2GadgetHelper.templateSlotContents(Minecraft.getInstance().player)
                    : ItemStack.EMPTY;
        }

        @Nullable
        private TemplateCopy copyInSlot() {
            LoadReceiver inSlot = BG2GadgetHelper.receiver(slot());
            return inSlot.id() == null || inSlot.copy() == null
                    ? null : new TemplateCopy(inSlot.id(), inSlot.copy());
        }

        @Nullable
        private static ArrayList<StatePos> blocksOf(TemplateCopy copy) {
            return BG2DataClient.getLookupFromUUID(copy.template());
        }
    }

    private static boolean isEmpty(@Nullable List<StatePos> blocks) {
        return blocks == null || blocks.isEmpty();
    }

    private static CompletableFuture<UploadOutcome> sendBlocks(
            @Nullable ArrayList<StatePos> blocks, UploadRequest request) {
        if (isEmpty(blocks)) return EditorUpload.refused(Words.BUILD_UNAVAILABLE);
        return EditorUpload.send(Parcel.writtenFile(
                target -> BG2GadgetHelper.writeBG2Json(blocks, target),
                ".json", request.images()), request);
    }

    private static List<String> validateBlockNames(byte[] templateData) {
        List<String> dropped = new ArrayList<>();
        try {
            JsonObject root = JsonParser.parseString(new String(templateData))
                    .getAsJsonObject();
            if (!root.has("statePosArrayList")) return dropped;

            CompoundTag nbt = TagParser.parseTag(
                    root.get("statePosArrayList").getAsString());
            ListTag blockstateMap = nbt.getList("blockstatemap", 10);
            for (int i = 0; i < blockstateMap.size(); i++) {
                String name = blockstateMap.getCompound(i).getString("Name");
                if (name.equals("minecraft:air")) continue;
                ResourceLocation id = ResourceLocation.tryParse(name);
                if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) {
                    dropped.add(name);
                }
            }
        } catch (Exception e) {
            SchematiCraftBG2.LOGGER.debug(
                    "Block validation failed: {}", e.getMessage());
        }
        return dropped;
    }
}
