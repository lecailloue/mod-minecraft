package net.ringsofash.item;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.ringsofash.entity.ModEntities;
import net.ringsofash.gen.Reg;

/**
 * Les peaux a tanner.
 *
 * Sept betes, sept peaux, plus le cuir parfait qui naît des sept reunies.
 * Chacune se recupere en abattant la bete : on passe par l'evenement de
 * butin plutot que par des tables de loot, parce que trois de ces betes
 * sont des betes vanilla qu'on ne veut pas remplacer.
 */
@EventBusSubscriber(modid = "ringsofash")
public final class Hides {
    private Hides() { }

    public enum Hide {
        HORSE("horse", 0),
        SPIDER("spider", 1),
        DEER("deer", 2),
        FOX("fox", 3),
        TROLL("troll", 4),
        BOAR("boar", 5),
        RABBIT("rabbit", 6),
        PERFECT("perfect", 7);

        public final String id;
        public final int rang;

        Hide(String id, int rang) { this.id = id; this.rang = rang; }

        public Item item() {
            return switch (this) {
                case HORSE -> Reg.HORSE_HIDE.get();
                case SPIDER -> Reg.GIANT_SPIDER_HIDE.get();
                case DEER -> Reg.DEER_HIDE.get();
                case FOX -> Reg.FOX_HIDE.get();
                case TROLL -> Reg.TROLL_HIDE.get();
                case BOAR -> Reg.BOAR_HIDE.get();
                case RABBIT -> Reg.RABBIT_HIDE.get();
                case PERFECT -> Reg.PERFECT_LEATHER.get();
            };
        }

        /** la cle de traduction du nom de la peau, pour l'infobulle de l'armure */
        public String cle() { return "hide.ringsofash." + id; }
    }

    public static Hide of(ItemStack s) {
        for (Hide h : Hide.values()) if (s.is(h.item())) return h;
        return null;
    }

    public static Hide parId(String id) {
        for (Hide h : Hide.values()) if (h.id.equals(id)) return h;
        return null;
    }

    /** la peau que laisse une bete, ou null si elle n'en laisse pas */
    private static Hide depouille(LivingEntity e) {
        var t = e.getType();
        if (t == net.minecraft.world.entity.EntityType.HORSE
                || t == net.minecraft.world.entity.EntityType.DONKEY
                || t == net.minecraft.world.entity.EntityType.MULE) return Hide.HORSE;
        if (t == net.minecraft.world.entity.EntityType.FOX) return Hide.FOX;
        if (t == net.minecraft.world.entity.EntityType.RABBIT) return Hide.RABBIT;
        if (t == ModEntities.GIANT_SPIDER.get()) return Hide.SPIDER;
        if (t == ModEntities.DEER.get() || t == ModEntities.ROE_DEER.get()
                || t == ModEntities.STAG.get()) return Hide.DEER;
        if (t == ModEntities.WAR_BOAR.get()) return Hide.BOAR;
        if (t == ModEntities.CAVE_TROLL.get() || t == ModEntities.STONE_TROLL.get()
                || t == ModEntities.TROLL_CHIEF.get()) return Hide.TROLL;
        return null;
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        Hide h = depouille(e.getEntity());
        if (h == null) return;
        LivingEntity bete = e.getEntity();
        // une peau se gate : il faut une lame propre, et un peu de chance
        int chance = 55 + e.getLootingLevel() * 15;
        if (bete.getRandom().nextInt(100) >= chance) return;
        int n = 1 + (h == Hide.TROLL ? bete.getRandom().nextInt(2) : 0);
        e.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(
                bete.level(), bete.getX(), bete.getY(), bete.getZ(),
                new ItemStack(h.item(), n)));
    }
}
