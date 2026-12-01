package net.ringsofash.world;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Le registre des mines a gobelins creusees dans le monde.
 *
 * On le garde dans la sauvegarde du monde, et pas en memoire, parce qu'il
 * sert a une regle qui doit tenir apres un redemarrage : un gobelin
 * n'apparait que dans une mine. Sans ce registre, recharger la partie
 * rendrait le monde entier habitable pour eux.
 */
public class GoblinMines extends SavedData {
    private static final String NOM = "ringsofash_goblin_mines";
    /** la moitie du cote de la salle, plus une marge : un gobelin peut rentrer dans ce cube */
    public static final int PORTEE = 30;

    private final List<BlockPos> mines = new ArrayList<>();

    public static SavedData.Factory<GoblinMines> factory() {
        return new SavedData.Factory<>(GoblinMines::new, GoblinMines::lire, null);
    }

    private static GoblinMines lire(CompoundTag tag, HolderLookup.Provider p) {
        GoblinMines g = new GoblinMines();
        ListTag l = tag.getList("Mines", 4);          // 4 = long
        for (int i = 0; i < l.size(); i++) g.mines.add(BlockPos.of(((net.minecraft.nbt.LongTag) l.get(i)).getAsLong()));
        return g;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider p) {
        ListTag l = new ListTag();
        for (BlockPos b : mines) l.add(net.minecraft.nbt.LongTag.valueOf(b.asLong()));
        tag.put("Mines", l);
        return tag;
    }

    public static GoblinMines de(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(factory(), NOM);
    }

    public void ajouter(BlockPos b) {
        mines.add(b);
        setDirty();
    }

    public boolean dedans(BlockPos p) {
        for (BlockPos m : mines)
            if (Math.abs(m.getX() - p.getX()) <= PORTEE
                    && Math.abs(m.getZ() - p.getZ()) <= PORTEE
                    && Math.abs(m.getY() - p.getY()) <= 22) return true;
        return false;
    }

    public List<BlockPos> toutes() { return mines; }

    /** vrai si ce point est dans une mine : c'est la condition d'apparition d'un gobelin */
    public static boolean enMine(LevelReader l, BlockPos p) {
        if (!(l instanceof ServerLevel sl)) {
            if (l.getLevel() instanceof ServerLevel s2) sl = s2;
            else return false;
        }
        return de(sl).dedans(p);
    }
}
