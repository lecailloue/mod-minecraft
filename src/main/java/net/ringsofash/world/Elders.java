package net.ringsofash.world;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.ringsofash.RingsOfAsh;
import net.ringsofash.data.ContractLog;
import net.ringsofash.data.People;
import net.ringsofash.entity.ModEntities;
import net.ringsofash.entity.PeopleEntity;

/**
 * L'ancien du village.
 *
 * C'est lui qui tient le registre des contrats et qui donne l'indice du chapitre en cours ;
 * sans lui le systeme de quetes n'a personne a qui parler. Or un seul batiment de la Comte en
 * posait un : partout ailleurs les villages etaient pleins de civils et de gardes, et d'aucun
 * ancien. Plutot que d'en glisser un dans chaque plan de maison — ce qui ne reparerait pas les
 * mondes deja joues — on le garantit ici : des qu'un joueur entre dans un village et que son
 * centre est charge, on verifie qu'un ancien s'y tient, et on en pose un sinon.
 *
 * Il porte son nom au-dessus de la tete et ne s'eloigne jamais de douze blocs du centre, pour
 * qu'on le trouve sans fouiller la ville.
 */
public final class Elders {
    private Elders() {}

    /** on ne cherche pas plus loin que cela autour du centre : l'ancien y est attache */
    private static final int RAYON = 40;

    public static void register(IEventBus bus) {
        NeoForge.EVENT_BUS.addListener(Elders::onTick);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 100 != 0) return;
        if (!(p.level() instanceof ServerLevel sl)) return;
        String ville = Towns.key(p.getBlockX(), p.getBlockZ());
        if (ville == null) return;
        assure(sl, ville);
    }

    /** pose l'ancien du village s'il n'y en a pas ; ne fait rien si le centre n'est pas charge */
    public static PeopleEntity assure(ServerLevel sl, String ville) {
        int[] c = MapData.place(ville);
        if (c == null) return null;
        BlockPos centre = new BlockPos(c[0], sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c[0], c[1]), c[1]);
        if (!sl.isLoaded(centre)) return null;

        AABB autour = new AABB(centre).inflate(RAYON);
        for (PeopleEntity pe : sl.getEntitiesOfClass(PeopleEntity.class, autour))
            if (pe.role() == PeopleEntity.ELDER) return pe;

        BlockPos ou = placeLibre(sl, centre);
        People peuple = Towns.owner(c[0], c[1]);
        EntityType<PeopleEntity> type = switch (peuple == null ? People.HUMAN : peuple) {
            case ELF -> ModEntities.ELF.get();
            case DWARF -> ModEntities.DWARF.get();
            case HALFLING -> ModEntities.HALFLING.get();
            default -> ModEntities.HUMAN.get();
        };
        PeopleEntity pe = type.create(sl);
        if (pe == null) return null;
        pe.moveTo(ou.getX() + 0.5, ou.getY(), ou.getZ() + 0.5, sl.random.nextFloat() * 360F, 0F);
        pe.finalizeSpawn(sl, sl.getCurrentDifficultyAt(ou), MobSpawnType.STRUCTURE, null);
        pe.setRole(PeopleEntity.ELDER);
        pe.setPersistenceRequired();
        pe.restrictTo(ou, 12);
        pe.setCustomName(Component.literal("Ancien de " + ContractLog.nom(ville)));
        pe.setCustomNameVisible(true);
        sl.addFreshEntity(pe);
        RingsOfAsh.LOGGER.info("[ANCIEN] " + ville + " : ancien pose en " + ou);
        return pe;
    }

    /** un pas de porte ou une place : deux blocs d'air au-dessus d'un sol dur, au plus pres du centre */
    private static BlockPos placeLibre(ServerLevel sl, BlockPos centre) {
        for (int r = 0; r <= 24; r += 2) {
            for (int a = 0; a < (r == 0 ? 1 : 12); a++) {
                double t = a * Math.PI / 6;
                int x = centre.getX() + (int) (Math.cos(t) * r), z = centre.getZ() + (int) (Math.sin(t) * r);
                if (!sl.isLoaded(new BlockPos(x, centre.getY(), z))) continue;
                int y = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos p = new BlockPos(x, y, z);
                if (sl.getBlockState(p).isAir() && sl.getBlockState(p.above()).isAir()
                        && sl.getBlockState(p.below()).isSolid()) return p;
            }
        }
        return centre;
    }
}
