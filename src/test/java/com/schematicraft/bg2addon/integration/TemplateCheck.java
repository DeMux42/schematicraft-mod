package com.schematicraft.bg2addon.integration;

import com.direwolf20.buildinggadgets2.common.worlddata.BG2Data;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.schematicraft.Checks;
import com.schematicraft.lib.client.preview.TemplateBlocks;
import com.schematicraft.lib.client.preview.TemplateReader;
import com.schematicraft.lib.core.CellBox;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.loading.LoadingModList;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TemplateCheck {
    private static final Checks CHECKS = new Checks("TemplateCheck");
    private static final String UNKNOWN_BLOCKS = "{\"statePosArrayList\":\"{blockstatemap:["
            + "{Name:\\\"absent:machine\\\"},{Name:\\\"minecraft:stone\\\"},"
            + "{Name:\\\"minecraft:air\\\"}],startpos:{X:0,Y:0,Z:-3},endpos:{X:1,Y:1,Z:-3},"
            + "statelist:[I;0,1,2,1]}\"}";

    public static void main(String[] args) throws Exception {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        readsWhatTheGadgetWrote();
        unknownBlocksStayEmpty();
        otherFilesAreNoTemplate();
        impossibleTemplatesAreRefused();
        CHECKS.finish();
    }

    private static CompoundTag read(String json) {
        return TemplateReader.read("json", json.getBytes(StandardCharsets.UTF_8));
    }

    private static Map<BlockPos, BlockState> previewed(CompoundTag template) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        TemplateBlocks.of(template).blocks()
                .forEach(block -> blocks.put(block.pos(), block.state()));
        return blocks;
    }

    private static Map<BlockPos, BlockState> loaded(CompoundTag template) {
        ArrayList<StatePos> all = BG2Data.statePosListFromNBTMapArray(template);
        int x = all.stream().mapToInt(block -> block.pos.getX()).min().orElse(0);
        int y = all.stream().mapToInt(block -> block.pos.getY()).min().orElse(0);
        int z = all.stream().mapToInt(block -> block.pos.getZ()).min().orElse(0);
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        for (StatePos block : all) {
            if (!block.state.isAir()) blocks.put(block.pos.offset(-x, -y, -z), block.state);
        }
        return blocks;
    }

    private static void readsWhatTheGadgetWrote() throws IOException {
        BlockState stairs = Blocks.OAK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.EAST);
        ArrayList<StatePos> copied = new ArrayList<>();
        for (int y = 0; y < 3; y++) {
            for (int z = -4; z <= 0; z++) {
                for (int x = 0; x < 2; x++) {
                    BlockState state = y == 0 ? Blocks.STONE.defaultBlockState()
                            : x == 1 && z == -4 ? stairs : Blocks.AIR.defaultBlockState();
                    copied.add(new StatePos(state, new BlockPos(x, y, z)));
                }
            }
        }
        Path file = Files.createTempFile("template_check_", ".json");
        CompoundTag template;
        try {
            BG2GadgetHelper.writeBG2Json(copied, file);
            template = TemplateReader.read("json", Files.readAllBytes(file));
        } finally {
            Files.delete(file);
        }
        CHECKS.eq("the size", new CellBox(2, 3, 5), TemplateBlocks.of(template).box());
        CHECKS.eq("air is left out", 12, previewed(template).size());
        CHECKS.eq("air is not counted", 12, CopiedBlocks.countWithoutAir(copied));
        CHECKS.eq("nor after the trip", 12, CopiedBlocks.countWithoutAir(
                BG2Data.statePosListFromNBTMapArray(template)));
        CHECKS.eq("the stairs keep their place and facing", stairs,
                previewed(template).get(new BlockPos(1, 1, 0)));
        CHECKS.eq("the preview shows what the gadget loads",
                loaded(template), previewed(template));
    }

    private static void unknownBlocksStayEmpty() {
        CompoundTag template = read(UNKNOWN_BLOCKS);
        CHECKS.eq("only the known blocks", 2, previewed(template).size());
        CHECKS.eq("where the gadget puts them", loaded(template), previewed(template));
    }

    private static void otherFilesAreNoTemplate() {
        CHECKS.eq("a Create file", null, TemplateReader.read("nbt", new byte[] {10, 0, 0}));
        for (String other : List.of("", "not json", "[]", "{}", "{\"statePosArrayList\":\"{\"}",
                "{\"statePosArrayList\":\"{statelist:[I;0]}\"}",
                "{\"statePosArrayList\":null}")) {
            CHECKS.eq("not a template: " + other, null, read(other));
        }
    }

    private static void impossibleTemplatesAreRefused() {
        CHECKS.fails("fewer blocks than the size says", () -> TemplateBlocks.of(
                read(UNKNOWN_BLOCKS.replace("0,1,2,1]", "0,1]"))));
        CHECKS.fails("a block that is not listed", () -> TemplateBlocks.of(
                read(UNKNOWN_BLOCKS.replace("0,1,2,1]", "0,1,2,9]"))));
        int side = 33;
        CHECKS.fails("more blocks than a preview holds", () -> TemplateBlocks.of(
                read(UNKNOWN_BLOCKS.replace("{X:1,Y:1,Z:-3}", "{X:32,Y:32,Z:29}")
                        .replace("0,1,2,1]", "1,".repeat(side * side * side - 1) + "1]"))));
    }
}
