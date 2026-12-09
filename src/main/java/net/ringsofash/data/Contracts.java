package net.ringsofash.data;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.ringsofash.gen.Reg;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Les contrats que les anciens des villages confient aux voyageurs.
 *
 * Un contrat est pris chez l'ancien d'un village et rendu chez un autre : c'est ce qui fait
 * circuler le joueur d'un bout de la Hautemarche a l'autre. Chacun porte un rang (1 a 3) :
 * les premiers sont des corvees de voisinage, les derniers envoient dans les tanieres, les
 * mines a gobelins et jusqu'aux marches du Mordor. Un rang ne s'ouvre qu'avec la reputation
 * et les contrats deja rendus, de sorte qu'un village se decouvre dans l'ordre.
 *
 * Ce fichier ne contient que le catalogue et les regles de deblocage ; le suivi des objectifs
 * et la remise vivent dans ContractState.
 */
public final class Contracts {
    private Contracts() {}

    public enum Kind {
        /** abattre n creatures d'un type donne */
        TUER,
        /** remettre n exemplaires d'un objet : compte sur l'inventaire, consomme a la remise */
        RAPPORTER,
        /** aller parler a l'ancien d'un autre village */
        PARLER,
        /** se rendre sur un lieu de la carte */
        EXPLORER,
        /**
         * Mettre la main sur un objet precis cache dans le monde. A l'acceptation le mod batit
         * la cache pour de bon (voir world.Caches) et pose un repere sur la carte du joueur ;
         * l'objectif se compte ensuite comme un « rapporter », sur l'inventaire.
         */
        TROUVER,
        /** Jalon de la quete principale : le vieux compteur PlayerLore.quest a atteint ce palier. */
        JALON
    }

    /** cible : identifiant d'entite, d'objet, ou cle de lieu selon le genre ; cache : la cle de la cache pour TROUVER */
    public record Obj(Kind kind, String cible, int n, String texte, String cache) {}

    public record Contrat(String id, String ville, String rendu, People peuple, int rang,
                          String titre, String intro, String fin,
                          List<Obj> objs, List<ItemStack> fourni, List<ItemStack> prix,
                          int pieces, int rep, int xp, int repMin, List<String> apres) {

        /** vrai si ce contrat se rend ailleurs qu'ou il a ete pris */
        public boolean voyage() { return !ville.equals(rendu); }
    }

    // ------------------------------------------------------------------ petites fabriques
    private static Obj tuer(String e, int n, String t) { return new Obj(Kind.TUER, e, n, t, ""); }
    private static Obj rapporter(Item i, int n, String t) { return new Obj(Kind.RAPPORTER, id(i), n, t, ""); }
    private static Obj parler(String ville, String t) { return new Obj(Kind.PARLER, ville, 1, t, ""); }
    private static Obj explorer(String lieu, String t) { return new Obj(Kind.EXPLORER, lieu, 1, t, ""); }
    private static Obj trouver(Item i, String cache, String t) { return new Obj(Kind.TROUVER, id(i), 1, t, cache); }

    public static String id(Item i) { return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).toString(); }

    private static ItemStack st(java.util.function.Supplier<? extends Item> s, int n) { return new ItemStack(s.get(), n); }
    private static ItemStack st(Item i, int n) { return new ItemStack(i, n); }

    /** chaque peuple paie dans sa propre monnaie */
    public static ItemStack piece(People p, int n) {
        Item i = switch (p) {
            case HUMAN -> Reg.GONDOR_COIN.get();
            case ELF -> Reg.ELVEN_COIN.get();
            case DWARF -> Reg.DWARVEN_COIN.get();
            case HALFLING -> Reg.SILVER_COIN.get();
        };
        return new ItemStack(i, n);
    }

    // ------------------------------------------------------------------ le catalogue
    private static Map<String, Contrat> tous;
    private static Map<String, List<Contrat>> parVille;

    private static void ajoute(List<Contrat> l, String id, String ville, String rendu, People peuple, int rang,
                               String titre, String intro, String fin, List<Obj> objs,
                               List<ItemStack> fourni, List<ItemStack> prix, int pieces, int rep, int xp,
                               int repMin, String... apres) {
        l.add(new Contrat(id, ville, rendu, peuple, rang, titre, intro, fin, objs, fourni, prix,
                pieces, rep, xp, repMin, List.of(apres)));
    }

    private static List<Contrat> batir() {
        List<Contrat> l = new ArrayList<>();
        People H = People.HUMAN, E = People.ELF, D = People.DWARF, S = People.HALFLING;

        // ================================================= la Comte (semi-hommes)
        ajoute(l, "comte_1", "comte", "comte", S, 1,
                "Les gobelins du verger",
                "« Des gobelins descendent la nuit et nous volent nos pommes. Ce ne sont pas des guerriers, mais nous ne sommes pas des guerriers non plus. »",
                "« Vous nous avez rendu nos nuits. Tenez, et revenez quand vous voudrez. »",
                List.of(tuer("ringsofash:goblin", 10, "Abattre 10 gobelins")),
                List.of(), List.of(st(Reg.HOBBIT_PIE, 3), st(Reg.BI_PIPEWEED, 4)), 6, 4, 60, -14);

        ajoute(l, "comte_2", "comte", "comte", S, 1,
                "La réserve d'hiver",
                "« L'hiver vient et nos celliers sonnent creux. Du blé, des champignons, et nous dormirons tranquilles. »",
                "« Voilà qui nous mènera jusqu'au printemps. »",
                List.of(rapporter(Items.WHEAT, 24, "Rapporter 24 gerbes de blé"),
                        rapporter(Items.BROWN_MUSHROOM, 12, "Rapporter 12 champignons bruns")),
                List.of(), List.of(st(Reg.HALFLING_STEW, 4), st(Reg.HONEY_CAKE, 2)), 8, 5, 70, -14);

        ajoute(l, "comte_3", "comte", "fondcombe", S, 2,
                "Le colis pour Fondcombe",
                "« Un présent pour les elfes : notre meilleure herbe à pipe. La route est longue et les loups ont faim. Portez-le, et ne l'ouvrez pas. »",
                "« De la part de la Comté ? Vous avez fait bien du chemin. Les nôtres s'en souviendront. »",
                List.of(rapporter(Reg.BI_PIPEWEED.get(), 8, "Livrer 8 herbes à pipe à l'ancien de Fondcombe")),
                List.of(st(Reg.BI_PIPEWEED, 8)), List.of(st(Reg.ELVEN_CORDIAL, 1), st(Reg.WAYBREAD, 6)), 18, 8, 140, -5, "comte_1");

        ajoute(l, "comte_4", "comte", "comte", S, 2,
                "Les loups de la lande",
                "« Des wargs rôdent aux limites de nos champs. Tant qu'ils vivent, personne n'ira plus aux moissons. »",
                "« Nos faucheurs peuvent retourner aux champs. Merci à vous. »",
                List.of(tuer("ringsofash:warg", 6, "Abattre 6 wargs"),
                        rapporter(Reg.WARG_FANG.get(), 3, "Rapporter 3 crocs de warg en preuve")),
                List.of(), List.of(st(Reg.HALFLING_BOOTS, 1)), 20, 9, 160, 5, "comte_1");

        ajoute(l, "comte_5", "comte", "comte", S, 3,
                "Ce qui dort sous la colline",
                "« Un de nos jeunes s'est perdu dans une tanière de trolls et n'en est pas revenu. Allez voir. Et si vous trouvez un troll, faites-en de la pierre. »",
                "« Vous êtes le premier à en revenir. La Comté ne l'oubliera pas. »",
                List.of(tuer("ringsofash:cave_troll", 4, "Abattre 4 trolls des cavernes"),
                        rapporter(Reg.TROLL_TOOTH.get(), 2, "Rapporter 2 dents de troll")),
                List.of(), List.of(st(Reg.ELVEN_ROPE, 1), st(Reg.LIFE_RUNE, 1)), 40, 14, 320, 25, "comte_4");

        // ================================================= Fondcombe (elfes)
        ajoute(l, "fondcombe_1", "fondcombe", "fondcombe", E, 1,
                "Les fleurs de la vallée",
                "« La clochelune ne pousse plus dans nos jardins depuis que l'ombre s'étend. Rapportez-nous-en, et nous la ferons renaître. »",
                "« Chaque fleur que vous rapportez est une nuit de gagnée. »",
                List.of(rapporter(Reg.BI_MOONBELL.get(), 12, "Rapporter 12 clochelunes")),
                List.of(), List.of(st(Reg.NIGHT_PHIAL, 2), st(Reg.MALLORN_LEAF, 3)), 10, 5, 80, -14);

        ajoute(l, "fondcombe_2", "fondcombe", "fondcombe", E, 1,
                "Les araignées des hauteurs",
                "« Les araignées géantes descendent des pentes. Elles n'ont pas toujours été si nombreuses ; quelque chose les pousse. »",
                "« Nos sentiers sont libres. Prenez ceci. »",
                List.of(tuer("ringsofash:giant_spider", 8, "Abattre 8 araignées géantes"),
                        rapporter(Reg.SPIDER_SILK.get(), 6, "Rapporter 6 soies d'araignée")),
                List.of(), List.of(st(Reg.ELVEN_CLOAK, 1)), 14, 7, 120, -10);

        ajoute(l, "fondcombe_3", "fondcombe", "edoras", E, 2,
                "Message aux cavaliers",
                "« Les cavaliers d'Edoras doivent savoir ce que nos guetteurs ont vu à l'est. Allez le leur dire de vive voix : un parchemin se perd, une parole non. »",
                "« Les elfes nous envoient donc un messager. Parlez, nous écoutons. »",
                List.of(parler("edoras", "Parler à l'ancien d'Edoras")),
                List.of(st(Reg.ANCIENT_SCROLL, 1)), List.of(st(Reg.ELVEN_BROOCH, 1), st(Reg.MIRUVOR, 2)), 22, 9, 150, -5, "fondcombe_1");

        ajoute(l, "fondcombe_4", "fondcombe", "fondcombe", E, 2,
                "L'argent de la lune",
                "« Nos forges manquent de lunargent. Il n'en reste que dans les veines profondes, là où la roche est froide. »",
                "« Avec cela nous referons des lames dignes de ce nom. »",
                List.of(rapporter(Reg.LUNARGENT_INGOT.get(), 6, "Rapporter 6 lingots de lunargent")),
                List.of(), List.of(st(Reg.ELVEN_DAGGER, 1), st(Reg.SIGHT_RUNE, 1)), 26, 10, 200, 10, "fondcombe_1");

        ajoute(l, "fondcombe_5", "fondcombe", "fondcombe", E, 3,
                "Ce que la citadelle verte éclaire",
                "« Nous voulons savoir ce qui vit encore à Minas Morgul. Approchez-en, regardez, et revenez. Surtout, revenez. »",
                "« Vous avez vu la lueur verte et vous en êtes revenu. Peu peuvent en dire autant. »",
                List.of(explorer("minas_morgul", "Approcher de Minas Morgul"),
                        tuer("ringsofash:shadow_rider", 3, "Abattre 3 êtres des ombres")),
                List.of(st(Reg.LIGHT_PHIAL, 1)), List.of(st(Reg.ELVEN_LONGBOW, 1), st(Reg.SHADE_PHIAL, 2)), 55, 16, 420, 30, "fondcombe_4");

        // ================================================= Edoras (hommes)
        ajoute(l, "edoras_1", "edoras", "edoras", H, 1,
                "Les chevaux volés",
                "« Des orques ont emmené trois de nos chevaux. Les chevaux sont perdus ; les orques, eux, sont encore à portée de lance. »",
                "« Les chevaux ne reviendront pas, mais justice est faite. »",
                List.of(tuer("ringsofash:orc", 12, "Abattre 12 orques")),
                List.of(), List.of(st(Reg.ROHAN_HELMET, 1)), 12, 6, 110, -14);

        ajoute(l, "edoras_2", "edoras", "edoras", H, 1,
                "La soif de la garde",
                "« Nos gardes montent la nuit entière. Un peu de bière naine et ils tiendront l'hiver. »",
                "« Vous venez de vous faire une garnison d'amis. »",
                List.of(rapporter(Reg.DWARF_ALE.get(), 6, "Rapporter 6 bières naines")),
                List.of(), List.of(st(Reg.SMOKED_VENISON, 6), st(Reg.VIGOR_PHIAL, 1)), 10, 5, 80, -14);

        ajoute(l, "edoras_3", "edoras", "gouffre_de_helm", H, 2,
                "Les armes pour le Gouffre",
                "« Le Gouffre de Helm manque de fer. Menez-leur ces lingots d'acier noir ; la route passe par des collines que les wargs aiment trop. »",
                "« Du fer d'Edoras. Vous l'avez fait passer. Il nous servira. »",
                List.of(rapporter(Reg.BLACK_STEEL_INGOT.get(), 8, "Livrer 8 lingots d'acier noir au Gouffre de Helm")),
                List.of(st(Reg.BLACK_STEEL_INGOT, 8)), List.of(st(Reg.MAN_SWORD, 1)), 24, 10, 180, -5, "edoras_1");

        ajoute(l, "edoras_4", "edoras", "edoras", H, 2,
                "La meute du chef",
                "« Un chef orque mène les bandes qui nous harcèlent. Coupez la tête, le reste se dispersera. »",
                "« Les bandes se sont dispersées dès le lendemain. Vous aviez raison. »",
                List.of(tuer("ringsofash:orc_chief", 1, "Abattre un chef orque"),
                        rapporter(Reg.ORC_BANNER.get(), 1, "Rapporter son fanion")),
                List.of(), List.of(st(Reg.ROHAN_CHESTPLATE, 1), st(Reg.STRENGTH_RUNE, 1)), 30, 12, 260, 10, "edoras_1");

        ajoute(l, "edoras_5", "edoras", "edoras", H, 3,
                "Le cor des morts",
                "« On entend un cor dans les marais, la nuit. Allez-y, trouvez ce qui souffle dedans, et faites-le taire. »",
                "« Le cor s'est tu. Dormez ici cette nuit, vous l'avez mérité. »",
                List.of(tuer("ringsofash:dead_soldier", 10, "Abattre 10 soldats spectraux"),
                        rapporter(Reg.WIGHT_DUST.get(), 4, "Rapporter 4 poussières des tertres")),
                List.of(), List.of(st(Reg.DEAD_HORN, 1), st(Reg.GUARD_RUNE, 1)), 48, 15, 380, 25, "edoras_4");

        // ================================================= le Gouffre de Helm (hommes)
        ajoute(l, "helm_1", "gouffre_de_helm", "gouffre_de_helm", H, 1,
                "Nettoyer les pentes",
                "« Les gobelins nichent dans les éboulis au-dessus de la forteresse. Tant qu'ils y sont, nos sentinelles ne dorment pas. »",
                "« Les pentes sont nettes. Bon travail. »",
                List.of(tuer("ringsofash:goblin", 16, "Abattre 16 gobelins")),
                List.of(), List.of(st(Reg.GONDOR_HELMET, 1)), 12, 6, 110, -14);

        ajoute(l, "helm_2", "gouffre_de_helm", "gouffre_de_helm", H, 1,
                "De la pierre pour la muraille",
                "« La muraille s'effrite. Apportez-nous de la pierre taillée, beaucoup, et nous rendrons sa dent au Gouffre. »",
                "« La brèche est refermée. »",
                List.of(rapporter(Items.STONE_BRICKS, 64, "Rapporter 64 briques de pierre")),
                List.of(), List.of(st(Reg.RUNE_SOLIDITY_1, 1)), 10, 5, 90, -14);

        ajoute(l, "helm_3", "gouffre_de_helm", "minas_terith", H, 2,
                "Le compte des lances",
                "« Minas Tirith veut savoir ce que nous pouvons lever. Portez ce registre à son ancien, et ne le laissez à personne d'autre. »",
                "« Le compte du Gouffre. Nous saurons sur quoi compter. »",
                List.of(rapporter(Reg.DWARVEN_LEDGER.get(), 1, "Livrer le registre à l'ancien de Minas Tirith"),
                        parler("minas_terith", "Parler à l'ancien de Minas Tirith")),
                List.of(st(Reg.DWARVEN_LEDGER, 1)), List.of(st(Reg.GONDOR_CHESTPLATE, 1)), 28, 11, 210, -5, "helm_1");

        ajoute(l, "helm_4", "gouffre_de_helm", "gouffre_de_helm", H, 2,
                "Les mineurs disparus",
                "« Trois mineurs sont descendus dans une mine à gobelins et ne sont pas remontés. Descendez, et rapportez ce que vous trouverez. »",
                "« Au moins savons-nous. Leurs familles vous remercient. »",
                List.of(tuer("ringsofash:goblin_king", 1, "Abattre un roi des gobelins"),
                        rapporter(Reg.GOBLIN_TRINKET.get(), 3, "Rapporter 3 babioles de gobelin")),
                List.of(), List.of(st(Reg.MINER_HELMET, 1), st(Reg.RUNE_CAVE, 1)), 32, 12, 280, 10, "helm_1");

        ajoute(l, "helm_5", "gouffre_de_helm", "gouffre_de_helm", H, 3,
                "Les trolls de la gorge",
                "« Des trolls de pierre bloquent la gorge. Le jour ils dorment ; la nuit ils écrasent nos convois. À vous de choisir l'heure. »",
                "« La gorge est rouverte. Prenez cela : elle a servi à un homme meilleur que moi. »",
                List.of(tuer("ringsofash:troll_chief", 1, "Abattre un chef de meute troll"),
                        tuer("ringsofash:stone_troll", 5, "Abattre 5 trolls de pierre")),
                List.of(), List.of(st(Reg.KNIGHT_CHESTPLATE, 1), st(Reg.RUNE_PROTECTION_2, 1)), 55, 16, 420, 25, "helm_4");

        // ================================================= Minas Tirith (hommes)
        ajoute(l, "tirith_1", "minas_terith", "minas_terith", H, 1,
                "Les guetteurs de l'Anduin",
                "« Des orques passent le fleuve en barque. Allez les attendre sur la rive. »",
                "« Le fleuve est calme ce soir. »",
                List.of(tuer("ringsofash:war_orc", 10, "Abattre 10 orques noirs")),
                List.of(), List.of(st(Reg.GONDOR_LEGGINGS, 1)), 16, 7, 140, -14);

        ajoute(l, "tirith_2", "minas_terith", "minas_terith", H, 1,
                "L'herbe des guérisseurs",
                "« Nos blessés sont nombreux et l'athelas manque. Cherchez-en où la terre est encore saine. »",
                "« Vous avez sauvé plus d'hommes que bien des épées. »",
                List.of(rapporter(Reg.ATHELAS.get(), 10, "Rapporter 10 athelas")),
                List.of(), List.of(st(Reg.HEALING_BALM, 4), st(Reg.ANTIDOTE, 2)), 14, 7, 120, -14);

        ajoute(l, "tirith_3", "minas_terith", "esgaroth", H, 2,
                "La route du nord",
                "« Esgaroth ne répond plus à nos courriers. Allez voir, parlez à leur ancien, et dites-nous ce qui se passe là-haut. »",
                "« Vous venez de Minas Tirith ? Nous pensions que le sud nous avait oubliés. »",
                List.of(explorer("esgaroth", "Atteindre Esgaroth"),
                        parler("esgaroth", "Parler à l'ancien d'Esgaroth")),
                List.of(st(Reg.WAYBREAD, 4)), List.of(st(Reg.SEEING_STONE, 1)), 30, 11, 220, -5, "tirith_1");

        ajoute(l, "tirith_4", "minas_terith", "minas_terith", H, 2,
                "L'arsenal",
                "« La garde blanche veut des lames neuves. Du lunargent et de l'orrune : rien de moins. »",
                "« La garde blanche vous salue. »",
                List.of(rapporter(Reg.LUNARGENT_INGOT.get(), 4, "Rapporter 4 lingots de lunargent"),
                        rapporter(Reg.ORRUNE_INGOT.get(), 4, "Rapporter 4 lingots d'orrune")),
                List.of(), List.of(st(Reg.KNIGHT_HELMET, 1), st(Reg.RUNE_DAMAGE_2, 1)), 34, 13, 300, 15, "tirith_1");

        ajoute(l, "tirith_5", "minas_terith", "minas_terith", H, 3,
                "Les marches de l'ombre",
                "« Allez jusqu'aux portes du Mordor. Comptez ce que vous voyez. Et si une araignée vous barre la route, ne la contournez pas. »",
                "« Nous savons maintenant ce qui nous attend. C'est déjà beaucoup. »",
                List.of(explorer("barad_dur", "Approcher de Barad-dûr"),
                        tuer("ringsofash:orc_chief", 2, "Abattre 2 chefs orques")),
                List.of(st(Reg.SHADE_PHIAL, 1)), List.of(st(Reg.KNIGHT_LEGGINGS, 1), st(Reg.MAN_GREATSWORD, 1)), 70, 18, 520, 35, "tirith_4");

        // ================================================= Esgaroth (hommes du lac)
        ajoute(l, "esgaroth_1", "esgaroth", "esgaroth", H, 1,
                "Ce qui rôde sous les pontons",
                "« Quelque chose traîne les filets par le fond. Nos pêcheurs n'osent plus sortir. »",
                "« Les filets remontent pleins. Merci. »",
                List.of(tuer("ringsofash:lurker", 4, "Abattre 4 guetteurs des profondeurs")),
                List.of(), List.of(st(Reg.TIDE_RUNE, 1), st(Reg.WATER_PHIAL, 1)), 14, 7, 130, -14);

        ajoute(l, "esgaroth_2", "esgaroth", "esgaroth", H, 1,
                "Le bois de la reconstruction",
                "« La moitié de la ville est sur pilotis et la moitié des pilotis est pourrie. Du bois, beaucoup de bois. »",
                "« La ville tiendra encore un siècle. »",
                List.of(rapporter(Items.OAK_LOG, 48, "Rapporter 48 bûches de chêne")),
                List.of(), List.of(st(Reg.SWIFT_PHIAL, 2)), 10, 5, 90, -14);

        ajoute(l, "esgaroth_3", "esgaroth", "comte", H, 2,
                "Le poisson pour la Comté",
                "« Les semi-hommes nous achètent notre poisson fumé depuis trois générations. Portez-leur cette caisse, et prenez le temps de bavarder : ils aiment ça. »",
                "« Du poisson d'Esgaroth ! Vous nous rendez un grand service. Restez donc manger. »",
                List.of(rapporter(Items.COOKED_COD, 16, "Livrer 16 cabillauds cuits à l'ancien de la Comté")),
                List.of(st(Items.COOKED_COD, 16)), List.of(st(Reg.HOBBIT_PIE, 4), st(Reg.LUCK_RUNE, 1)), 22, 9, 170, -5, "esgaroth_1");

        ajoute(l, "esgaroth_4", "esgaroth", "esgaroth", H, 2,
                "Les voleurs du lac",
                "« Des créatures blêmes montent des grottes et nous volent jusqu'aux casseroles. Elles sont rapides. Soyez-le plus. »",
                "« On peut de nouveau laisser sa porte ouverte. »",
                List.of(tuer("ringsofash:cave_thief", 8, "Abattre 8 créatures blêmes")),
                List.of(), List.of(st(Reg.SPEED_RUNE, 1), st(Reg.MAN_DAGGER, 1)), 26, 10, 200, 10, "esgaroth_1");

        ajoute(l, "esgaroth_5", "esgaroth", "esgaroth", H, 3,
                "L'écaille",
                "« Il y a bien longtemps un ver est venu du nord. Les vieux disent qu'il dort encore. Rapportez-nous une écaille, et nous saurons s'ils mentent. »",
                "« Alors ils ne mentaient pas. Que les eaux nous gardent. »",
                List.of(rapporter(Reg.DRAGON_SCALE.get(), 1, "Rapporter une écaille de dragon")),
                List.of(), List.of(st(Reg.MITHRIL_HELMET, 1), st(Reg.FLAME_RUNE, 1)), 80, 20, 600, 30, "esgaroth_4");

        // ================================================= l'Argonath (hommes du fleuve)
        ajoute(l, "argonath_1", "argonath", "argonath", H, 1,
                "Les rôdeurs de la rive",
                "« Des hommes sauvages campent au pied des statues. Ils ne sont pas méchants, mais ils sont armés et ils ont faim. »",
                "« Ils sont partis. Nous n'aurons pas eu à les tuer tous. »",
                List.of(tuer("ringsofash:wild_man", 8, "Disperser 8 hommes sauvages")),
                List.of(), List.of(st(Reg.RANGER_CLOAK, 1)), 14, 6, 120, -14);

        ajoute(l, "argonath_2", "argonath", "fondcombe", H, 2,
                "La pierre des rois",
                "« Une des statues se fend. Les elfes savent tailler la pierre mieux que nous : allez leur demander conseil, de ma part. »",
                "« Les rois de pierre ? Nous enverrons quelqu'un. Vous avez bien fait de venir. »",
                List.of(parler("fondcombe", "Parler à l'ancien de Fondcombe")),
                List.of(), List.of(st(Reg.ELVEN_BROOCH, 1), st(Reg.RUNE_SOLIDITY_2, 1)), 24, 10, 180, -5, "argonath_1");

        ajoute(l, "argonath_3", "argonath", "argonath", H, 2,
                "Le gué des orques",
                "« Ils passent le gué à la nuit tombée, toujours au même endroit. Attendez-les là. »",
                "« Le gué est à nous de nouveau. »",
                List.of(tuer("ringsofash:war_orc", 14, "Abattre 14 orques noirs"),
                        rapporter(Reg.ORC_TOOTH.get(), 8, "Rapporter 8 crocs d'orque")),
                List.of(), List.of(st(Reg.MAN_SPEAR, 1), st(Reg.RUNE_REACH_2, 1)), 28, 11, 230, 10, "argonath_1");

        ajoute(l, "argonath_4", "argonath", "argonath", H, 3,
                "Ce que le fleuve charrie",
                "« Depuis un mois le fleuve rejette des choses mortes qui bougent encore. Remontez jusqu'aux marais et voyez d'où elles viennent. »",
                "« Le fleuve est redevenu un fleuve. »",
                List.of(tuer("ringsofash:dead_soldier", 12, "Abattre 12 soldats spectraux"),
                        rapporter(Reg.WRAITH_ESSENCE.get(), 3, "Rapporter 3 essences de spectre")),
                List.of(), List.of(st(Reg.NAZGUL_HELMET, 1), st(Reg.RUNE_BLACK, 1)), 52, 15, 400, 25, "argonath_3");

        // ================================================= la Montagne Solitaire (nains)
        ajoute(l, "erebor_1", "montagne_solitaire", "montagne_solitaire", D, 1,
                "Le charbon des forges",
                "« Nos forges mangent du charbon plus vite que nous n'en tirons. Descendez en chercher, et ne vous perdez pas. »",
                "« Les forges ronflent de nouveau. »",
                List.of(rapporter(Items.COAL, 64, "Rapporter 64 charbons")),
                List.of(), List.of(st(Reg.DWARF_ALE, 4), st(Reg.DWARVEN_HELMET, 1)), 14, 6, 120, -14);

        ajoute(l, "erebor_2", "montagne_solitaire", "montagne_solitaire", D, 1,
                "Les gobelins des galeries",
                "« Ils creusent vers nous depuis l'ouest. Allez leur apprendre à qui appartient la pierre. »",
                "« La pierre reste naine. »",
                List.of(tuer("ringsofash:goblin", 20, "Abattre 20 gobelins"),
                        rapporter(Reg.GOBLIN_EAR.get(), 10, "Rapporter 10 oreilles de gobelin")),
                List.of(), List.of(st(Reg.DWARVEN_AXE, 1)), 18, 8, 160, -14);

        ajoute(l, "erebor_3", "montagne_solitaire", "edoras", D, 2,
                "Le marché des chevaux",
                "« Edoras veut notre acier, nous voulons leurs chevaux. Portez-leur ces lingots et revenez avec leur parole. »",
                "« De l'acier nain, et sans une égratignure sur la route. Nous traiterons. »",
                List.of(rapporter(Reg.BLACK_STEEL_INGOT.get(), 10, "Livrer 10 lingots d'acier noir à Edoras"),
                        parler("edoras", "Parler à l'ancien d'Edoras")),
                List.of(st(Reg.BLACK_STEEL_INGOT, 10)), List.of(st(Reg.DWARVEN_SIGNET, 1), st(Reg.DWARVEN_CHESTPLATE, 1)), 30, 12, 240, -5, "erebor_1");

        ajoute(l, "erebor_4", "montagne_solitaire", "montagne_solitaire", D, 2,
                "Le registre perdu",
                "« Un registre de nos veines s'est perdu dans une mine abandonnée. Sans lui nous creusons à l'aveugle. »",
                "« Nous savons de nouveau où frapper. »",
                List.of(rapporter(Reg.DWARVEN_LEDGER.get(), 1, "Rapporter le registre de la mine"),
                        tuer("ringsofash:goblin_king", 1, "Abattre le roi gobelin qui le gardait")),
                List.of(), List.of(st(Reg.DWARVEN_WAR_PICK, 1), st(Reg.MINER_HELMET, 1)), 34, 13, 300, 10, "erebor_2");

        ajoute(l, "erebor_5", "montagne_solitaire", "montagne_solitaire", D, 3,
                "Le feu sous la montagne",
                "« Quelque chose de très vieux et de très chaud s'est réveillé dans les profondeurs. Allez voir. Si vous en revenez, la couronne est à vous. »",
                "« Vous en êtes revenu. Alors elle est à vous, comme promis. »",
                List.of(tuer("ringsofash:fire_demon", 1, "Abattre le Fléau de Braise"),
                        rapporter(Reg.DEMON_HEART.get(), 1, "Rapporter son cœur de braise")),
                List.of(), List.of(st(Reg.DWARFKING_HELMET, 1), st(Reg.EMBER_CORE, 2)), 90, 22, 700, 30, "erebor_4");

        // ================================================= les expeditions (rang 4)
        // Ce sont les contrats longs : un objet precis, cache quelque part pour de bon, qu'il
        // faut aller chercher et souvent rapporter a un autre village que celui qui l'a demande.

        ajoute(l, "exp_cor", "edoras", "edoras", H, 4,
                "Le cor du dernier guetteur",
                "« Au nord, une tour de guet est tombée il y a cent ans. Son capitaine y a laissé son cor. Rapportez-le : tant qu'il sonnera, Edoras tiendra. »",
                "« Il sonne encore. Montez sur le mur ce soir, vous l'entendrez. »",
                List.of(trouver(Reg.WAR_HORN.get(), "cor_guetteur", "Trouver le cor de guerre dans la tour en ruine"),
                        tuer("ringsofash:dead_soldier", 6, "Faire taire les gardiens de la tour")),
                List.of(st(Items.TORCH, 16)), List.of(st(Reg.ROHAN_LEGGINGS, 1), st(Reg.RUNE_PROTECTION_2, 1)), 60, 16, 460, 20, "edoras_4");

        ajoute(l, "exp_sceau", "montagne_solitaire", "montagne_solitaire", D, 4,
                "Le sceau des anciens rois",
                "« Une galerie s'est effondrée sur le sceau de nos rois. Les gobelins y sont depuis. Reprenez-le, et nous vous devrons plus que de l'or. »",
                "« Le sceau est rentré sous la montagne. Vous avez la parole des nains. »",
                List.of(trouver(Reg.DWARVEN_SIGNET.get(), "sceau_nain", "Trouver le sceau nain dans la galerie effondrée"),
                        tuer("ringsofash:goblin", 15, "Nettoyer la galerie de ses gobelins")),
                List.of(st(Items.TORCH, 16)), List.of(st(Reg.DWARVEN_LEGGINGS, 1), st(Reg.DWARVEN_HAMMER, 1)), 65, 17, 480, 20, "erebor_4");

        ajoute(l, "exp_pierre", "argonath", "minas_terith", H, 4,
                "La pierre de vision",
                "« Sous les falaises dort une pierre de vision. Nous n'en voulons pas ici. Trouvez-la et portez-la à Minas Tirith : qu'ils en fassent ce qu'ils voudront. »",
                "« Une pierre de vision, et intacte. L'Intendant voudra vous voir. »",
                List.of(trouver(Reg.SEEING_STONE.get(), "pierre_vision", "Trouver la pierre de vision dans le caveau des falaises"),
                        parler("minas_terith", "La remettre en main propre à l'ancien de Minas Tirith")),
                List.of(st(Items.TORCH, 16)), List.of(st(Reg.KNIGHT_BOOTS, 1), st(Reg.SIGHT_RUNE, 1)), 70, 18, 520, 15, "argonath_3");

        ajoute(l, "exp_registre", "gouffre_de_helm", "montagne_solitaire", H, 4,
                "Le registre de la mine perdue",
                "« Un poste éboulé au nord-ouest garde le registre d'une mine que personne ne retrouve. Les nains le cherchent depuis vingt ans : portez-le-leur, et faites-nous un ami de plus. »",
                "« Vingt ans que nous le cherchons. Les hommes du Gouffre viennent de gagner notre amitié, et vous la nôtre. »",
                List.of(trouver(Reg.DWARVEN_LEDGER.get(), "registre_mine", "Trouver le registre dans le poste éboulé"),
                        parler("montagne_solitaire", "Le remettre à l'ancien de la Montagne Solitaire")),
                List.of(st(Items.TORCH, 16)), List.of(st(Reg.DWARVEN_WAR_PICK, 1), st(Reg.MINER_HELMET, 1)), 60, 16, 460, 15, "helm_4");

        ajoute(l, "exp_broche", "fondcombe", "comte", E, 4,
                "La broche de celle qui est partie",
                "« Une des nôtres est morte sous les arbres au sud-est, il y a longtemps. Sa broche est restée dans son cairn. Rapportez-la, puis portez-la à la Comté : c'est là qu'elle allait. »",
                "« Alors c'est ici qu'elle venait. Nous la garderons dans la salle commune, et son nom avec. »",
                List.of(trouver(Reg.ELVEN_BROOCH.get(), "broche_elfique", "Trouver la broche elfique dans le cairn"),
                        tuer("ringsofash:giant_spider", 6, "Écarter les araignées du cairn"),
                        parler("comte", "Porter la broche à l'ancien de la Comté")),
                List.of(), List.of(st(Reg.ELVEN_BOOTS, 1), st(Reg.MIRUVOR, 3)), 58, 16, 440, 20, "fondcombe_4");

        ajoute(l, "exp_clef", "comte", "fondcombe", S, 4,
                "La clé que personne ne sait lire",
                "« Un tertre au nord-est cache une clé couverte de signes. Nous ne savons pas les lire ; les elfes, oui. Allez la chercher, puis montez à Fondcombe. »",
                "« Une clé runique. Nous savons quelle porte elle ouvre, et ce n'est pas une bonne nouvelle. Merci de l'avoir apportée. »",
                List.of(trouver(Reg.RUNE_KEY.get(), "clef_runique", "Trouver la clé runique dans le tertre"),
                        tuer("ringsofash:warg", 5, "Chasser les wargs qui rôdent autour"),
                        parler("fondcombe", "Montrer la clé à l'ancien de Fondcombe")),
                List.of(st(Items.TORCH, 16)), List.of(st(Reg.RUNE_MAGIC, 1), st(Reg.ELVEN_CORDIAL, 2)), 55, 15, 420, 20, "comte_4");

        ajoute(l, "exp_parchemin", "esgaroth", "esgaroth", H, 4,
                "Ce que les orques transportaient",
                "« Un campement orque abandonné au sud-ouest. Ils y ont laissé un parchemin, et nous voulons savoir ce qu'il dit avant eux. »",
                "« Des ordres, et une date. Nous avons trois semaines. Merci de nous les avoir données. »",
                List.of(trouver(Reg.ANCIENT_SCROLL.get(), "parchemin_ancien", "Trouver le parchemin dans le campement"),
                        tuer("ringsofash:orc", 14, "Disperser ceux qui y campent encore")),
                List.of(), List.of(st(Reg.MAN_BOW, 1), st(Reg.RUNE_DAMAGE_2, 1)), 56, 15, 440, 20, "esgaroth_4");

        ajoute(l, "exp_dent", "minas_terith", "esgaroth", H, 4,
                "La dent du ver",
                "« Dans une crypte au nord-est dort une dent de dragon. Esgaroth jure qu'un ver vit encore au nord ; qu'ils la comparent, et qu'ils cessent de nous écrire. »",
                "« La même dent, exactement. Alors il vit. Prévenez le sud, et prévenez-vous vous-même. »",
                List.of(trouver(Reg.DRAGON_TOOTH.get(), "dent_dragon", "Trouver la dent de dragon dans la crypte"),
                        tuer("ringsofash:war_orc", 10, "Franchir les collines tenues par les orques"),
                        parler("esgaroth", "Porter la dent à l'ancien d'Esgaroth")),
                List.of(st(Items.TORCH, 16)), List.of(st(Reg.MITHRIL_BOOTS, 1), st(Reg.RUNE_FIRE, 1)), 85, 20, 640, 25, "tirith_4");

        return l;
    }

    private static void charge() {
        if (tous != null) return;
        Map<String, Contrat> m = new LinkedHashMap<>();
        Map<String, List<Contrat>> v = new LinkedHashMap<>();
        List<String> villes = net.ringsofash.world.Towns.all();
        for (Contrat c : batir()) {
            // un garde-fou : deux contrats ne doivent jamais partager un identifiant
            if (m.containsKey(c.id())) throw new IllegalStateException("contrat en double : " + c.id());
            // un contrat dont le village n'existe pas sur la carte n'a pas lieu d'etre
            if (!villes.contains(c.ville()) || !villes.contains(c.rendu())) continue;
            m.put(c.id(), c);
            v.computeIfAbsent(c.ville(), k -> new ArrayList<>()).add(c);
        }
        for (List<Contrat> l : v.values()) l.sort((a, b) -> a.rang() - b.rang());
        tous = m;
        parVille = v;
    }

    public static Contrat get(String id) { charge(); return tous.get(id); }

    public static List<Contrat> ville(String cle) { charge(); return parVille.getOrDefault(cle, List.of()); }

    public static List<Contrat> tous() { charge(); return List.copyOf(tous.values()); }

    /** combien de contrats de ce village le joueur a deja rendus */
    public static int rendus(PlayerLore lore, String ville) {
        int n = 0;
        for (String id : lore.contratsFinis) {
            Contrat c = get(id);
            if (c != null && c.ville().equals(ville)) n++;
        }
        return n;
    }

    /**
     * Ce village propose-t-il ce contrat au joueur aujourd'hui ? Il faut la reputation demandee,
     * les contrats prealables, et le rang precedent entame : un inconnu n'herite pas des affaires
     * serieuses du village des son arrivee.
     */
    public static boolean offert(PlayerLore lore, Contrat c) {
        if (lore.contratsFinis.contains(c.id()) || lore.contratsActifs.containsKey(c.id())) return false;
        if (lore.rep(c.peuple()) < c.repMin()) return false;
        for (String a : c.apres()) if (!lore.contratsFinis.contains(a)) return false;
        return rendus(lore, c.ville()) >= palier(c.rang());
    }

    /** la raison pour laquelle il n'est pas encore offert, pour l'afficher au joueur */
    public static String verrou(PlayerLore lore, Contrat c) {
        if (lore.rep(c.peuple()) < c.repMin())
            return "Réputation requise chez les " + c.peuple().label + " : " + c.repMin() + " (vous : " + lore.rep(c.peuple()) + ")";
        for (String a : c.apres()) {
            Contrat p = get(a);
            if (p != null && !lore.contratsFinis.contains(a)) return "Terminez d'abord « " + p.titre() + " »";
        }
        int faut = palier(c.rang());
        if (rendus(lore, c.ville()) < faut)
            return "Rendez " + faut + " contrats à ce village (vous : " + rendus(lore, c.ville()) + ")";
        return "";
    }

    /** combien de contrats rendus ce village exige avant d'ouvrir ce rang (il n'en offre que cinq d'ordinaires) */
    public static int palier(int rang) { return Math.min((rang - 1) * 2, 4); }

    /** tous les identifiants, dans un ordre stable : sert a encoder l'etat sur le reseau */
    public static List<String> ids() { charge(); return List.copyOf(tous.keySet()); }

    private static final List<Kind> KINDS = Arrays.asList(Kind.values());
    public static Kind kind(int i) { return KINDS.get(i); }
}
