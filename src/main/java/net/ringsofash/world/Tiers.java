package net.ringsofash.world;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Les blocs des mods du pack, et ce qu'on pose a leur place quand ils ne sont pas la.
 *
 * Le mod doit marcher seul. On ne peut donc pas compiler contre Dusty Decorations ni le
 * declarer en dependance : on demande son bloc au registre par son nom, au moment de batir,
 * et s'il n'y est pas on retombe sur un bloc de Minecraft. Une maison meublee de cruches
 * devient une maison meublee d'un pot de fleurs, pas une maison vide ni un plantage.
 *
 * Les proprietes se reglent par leur nom, pour la meme raison : « face=floor » plutot que
 * SkullBlock.FACE, dont la classe n'existe pas de notre cote.
 */
public final class Tiers {
    /** le registre est consulte une fois par nom ; la generation tourne sur plusieurs fils */
    private static final Map<String, Optional<Block>> VUS = new ConcurrentHashMap<>();

    private Tiers() {}

    private static Optional<Block> cherche(String id) {
        return VUS.computeIfAbsent(id, k -> {
            ResourceLocation rl = ResourceLocation.tryParse(k);
            return rl == null ? Optional.empty() : BuiltInRegistries.BLOCK.getOptional(rl);
        });
    }

    /** vrai si ce mod est charge */
    public static boolean la(String modid) {
        return net.neoforged.fml.ModList.get().isLoaded(modid);
    }

    /** le bloc nomme, ou le repli */
    public static BlockState ou(String id, BlockState repli) {
        return cherche(id).map(Block::defaultBlockState).orElse(repli);
    }

    /** le bloc nomme, ou le repli */
    public static BlockState ou(String id, Block repli) {
        return ou(id, repli.defaultBlockState());
    }

    /** le bloc nomme avec une propriete reglee, ou le repli */
    public static BlockState ou(String id, String propriete, String valeur, BlockState repli) {
        return cherche(id).map(b -> regle(b.defaultBlockState(), propriete, valeur)).orElse(repli);
    }

    /** le bloc nomme avec une propriete reglee, ou le repli */
    public static BlockState ou(String id, String propriete, String valeur, Block repli) {
        return ou(id, propriete, valeur, repli.defaultBlockState());
    }

    /** regle une propriete par son nom ; sans effet si le bloc ne l'a pas ou refuse la valeur */
    public static BlockState regle(BlockState st, String nom, String valeur) {
        Property<?> p = st.getBlock().getStateDefinition().getProperty(nom);
        return p == null ? st : pose(st, p, valeur);
    }

    private static <T extends Comparable<T>> BlockState pose(BlockState st, Property<T> p, String v) {
        return p.getValue(v).map(x -> st.setValue(p, x)).orElse(st);
    }
}
