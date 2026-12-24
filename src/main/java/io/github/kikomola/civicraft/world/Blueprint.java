package io.github.kikomola.civicraft.world;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import io.github.kikomola.civicraft.CiviCraft;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Edificio de aldea de Minecraft listo para colocar: sin aire, con la puerta hacia un lado conocido y
 * con {@code y = 0} a la altura de los pies de quien entra.
 */
record Blueprint(int width, int depth, Direction front, List<Piece> pieces) {
    record Piece(BlockPos pos, BlockState state) {
    }

    /** @param paint cambia los bloques del edificio */
    static Blueprint read(StructureTemplate template, UnaryOperator<BlockState> paint) {
        CompoundTag tag = template.save(new CompoundTag());
        HolderGetter<Block> lookup = BuiltInRegistries.BLOCK.asLookup();
        List<BlockState> palette = new ArrayList<>();
        ListTag states = tag.contains("palettes") ? tag.getList("palettes", Tag.TAG_LIST).getList(0)
                : tag.getList("palette", Tag.TAG_COMPOUND);
        for (int i = 0; i < states.size(); i++) {
            palette.add(NbtUtils.readBlockState(lookup, states.getCompound(i)));
        }
        Direction front = Direction.SOUTH;
        int floor = 0; // las tiendas no marcan la entrada y se apoyan en el suelo
        List<Piece> raw = new ArrayList<>();
        for (Tag entry : tag.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag block = (CompoundTag) entry;
            ListTag at = block.getList("pos", Tag.TAG_INT);
            BlockPos pos = new BlockPos(at.getInt(0), at.getInt(1), at.getInt(2));
            BlockState state = palette.get(block.getInt("state"));
            if (state.is(Blocks.JIGSAW)) {
                // Los puzles marcan la entrada y guardan el bloque que va en su sitio.
                CompoundTag jigsaw = block.getCompound("nbt");
                if (jigsaw.getString("name").equals("minecraft:building_entrance")) {
                    front = JigsawBlock.getFrontFacing(state);
                    floor = pos.getY();
                }
                state = parse(jigsaw.getString("final_state"));
            }
            if (!state.isAir() && !state.is(Blocks.STRUCTURE_VOID)) {
                raw.add(new Piece(pos, paint.apply(state)));
            }
        }
        int entranceY = floor;
        return new Blueprint(template.getSize().getX(), template.getSize().getZ(), front,
                raw.stream().map(p -> new Piece(p.pos.below(entranceY), p.state)).toList());
    }

    private static BlockState parse(String state) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), state, false).blockState();
        } catch (CommandSyntaxException e) {
            CiviCraft.LOGGER.warn("Bloque desconocido en un edificio de aldea: {}", state);
            return Blocks.AIR.defaultBlockState();
        }
    }

    /** El mismo edificio girado para que la puerta mire hacia {@code direction}. */
    Blueprint facing(Direction direction) {
        Rotation rotation = Rotation.NONE;
        for (Rotation candidate : Rotation.values()) {
            if (candidate.rotate(front) == direction) {
                rotation = candidate;
            }
        }
        if (rotation == Rotation.NONE) {
            return this;
        }
        Rotation turn = rotation;
        BlockPos corner = StructureTemplate.transform(new BlockPos(width - 1, 0, depth - 1), Mirror.NONE, turn, BlockPos.ZERO);
        BlockPos shift = new BlockPos(Math.max(0, -corner.getX()), 0, Math.max(0, -corner.getZ()));
        boolean sideways = turn != Rotation.CLOCKWISE_180;
        return new Blueprint(sideways ? depth : width, sideways ? width : depth, direction, pieces.stream()
                .map(p -> new Piece(StructureTemplate.transform(p.pos, Mirror.NONE, turn, BlockPos.ZERO).offset(shift),
                        p.state.rotate(turn)))
                .toList());
    }
}
