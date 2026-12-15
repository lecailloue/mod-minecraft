package net.ringsofash.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.ringsofash.data.ContractLog;
import net.ringsofash.data.Contracts;
import net.ringsofash.data.Contracts.Contrat;
import net.ringsofash.data.Contracts.Kind;
import net.ringsofash.data.Contracts.Obj;
import net.ringsofash.data.Net;
import net.ringsofash.data.PlayerLore;

import java.util.ArrayList;
import java.util.List;

/**
 * Le panneau de l'ancien : ce que le village propose, ce qu'on peut lui rendre, et ce qui
 * reste verrouille avec la raison. Le detail du contrat choisi occupe la colonne de droite.
 */
public class BoardScreen extends Screen {
    private final String ville;
    private List<Contrat> offerts = List.of(), rendables = List.of(), verrous = List.of();
    private int sel;
    private int x0, y0, w, h;
    private int defil;

    public BoardScreen(String ville) {
        super(Component.literal(ContractLog.nom(ville)));
        this.ville = ville;
    }

    @Override public boolean isPauseScreen() { return false; }

    /** l'etat du joueur vu du client : on reconstruit un carnet a partir de ce que le serveur a envoye */
    /** l'etat du joueur reconstruit cote client : la fenetre de la ville s'en sert aussi */
    static PlayerLore faux() {
        PlayerLore l = new PlayerLore();
        System.arraycopy(Net.ClientLore.rep, 0, l.rep, 0, Math.min(l.rep.length, Net.ClientLore.rep.length));
        l.contratsActifs.putAll(Net.ClientLore.contrats);
        l.contratsFinis.addAll(Net.ClientLore.finis);
        return l;
    }

    private void recalc() {
        PlayerLore lore = faux();
        List<Contrat> o = new ArrayList<>(), r = new ArrayList<>(), v = new ArrayList<>();
        for (Contrat c : Contracts.ville(ville)) {
            if (Contracts.offert(lore, c)) o.add(c);
            else if (!lore.contratsFinis.contains(c.id()) && !lore.contratsActifs.containsKey(c.id())) v.add(c);
        }
        if (minecraft != null && minecraft.player != null) {
            for (var en : Net.ClientLore.contrats.entrySet()) {
                Contrat c = Contracts.get(en.getKey());
                if (c != null && c.rendu().equals(ville) && ContractLog.complet(minecraft.player, c, en.getValue())) r.add(c);
            }
        }
        offerts = o; rendables = r; verrous = v;
        if (sel >= total()) sel = Math.max(0, total() - 1);
    }

    private int total() { return rendables.size() + offerts.size() + verrous.size(); }

    private Contrat at(int i) {
        if (i < rendables.size()) return rendables.get(i);
        i -= rendables.size();
        if (i < offerts.size()) return offerts.get(i);
        i -= offerts.size();
        return i >= 0 && i < verrous.size() ? verrous.get(i) : null;
    }

    /** 0 a rendre, 1 offert, 2 verrouille */
    private int etat(int i) {
        if (i < rendables.size()) return 0;
        return i < rendables.size() + offerts.size() ? 1 : 2;
    }

    @Override
    protected void init() { recalc(); }

    private void layout() {
        w = Math.min(this.width - 8, 420);
        h = Math.min(this.height - 8, 236);
        x0 = (this.width - w) / 2;
        y0 = (this.height - h) / 2;
    }

    private int listW() { return 150; }
    private int rowY(int i) { return y0 + 34 + (i - defil) * 24; }
    private int rows() { return (h - 46) / 24; }

    // ------------------------------------------------------------------ dessin
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g, mx, my, pt);
        layout();
        recalc();
        Ui.frame(g, x0, y0, w, h);
        g.drawString(font, "Contrats — " + ContractLog.nom(ville), x0 + 10, y0 + 10, Ui.GOLD_L, true);
        String compte = rendables.size() + " à rendre · " + offerts.size() + " offerts";
        g.drawString(font, compte, x0 + w - 10 - font.width(compte), y0 + 10, 0xFFA8956A, true);

        int lx = x0 + 8, lw = listW();
        Ui.inset(g, lx, y0 + 26, lw, h - 34, 0x66120C06);

        for (int i = defil; i < total() && i - defil < rows(); i++) {
            Contrat c = at(i);
            if (c == null) continue;
            int ry = rowY(i), st = etat(i);
            boolean hov = Ui.in(mx, my, lx + 2, ry, lw - 4, 22);
            Ui.button(g, lx + 2, ry, lw - 4, 22, hov, i == sel, st != 2);
            int col = st == 0 ? 0xFF8CE08C : st == 1 ? 0xFFEBD28A : 0xFF7A6B50;
            Ui.icon(g, st == 0 ? Ui.I_CHECK : st == 1 ? Ui.I_FLAG : Ui.I_LOCK, lx + 12, ry + 11, col);
            String t = c.titre();
            if (font.width(t) > lw - 32) t = font.plainSubstrByWidth(t, lw - 38) + "…";
            g.drawString(font, t, lx + 22, ry + 7, col, true);
        }
        if (total() == 0) g.drawString(font, "Rien à faire ici pour l'instant.", lx + 8, y0 + 40, 0xFF9A8A66, true);

        // ---- le detail
        int dx = lx + lw + 8, dw = x0 + w - 8 - dx;
        Contrat c = at(sel);
        if (c == null) return;
        int st = etat(sel);
        Ui.parchment(g, dx, y0 + 26, dw, h - 34);
        int y = y0 + 34;
        g.drawString(font, c.titre(), dx + 8, y, Ui.INK, false);
        y += 11;
        String sous = "Rang " + c.rang() + " · " + c.peuple().label + (c.voyage() ? " · à rendre à " + ContractLog.nom(c.rendu()) : "");
        g.drawString(font, sous, dx + 8, y, 0xFF6B5A38, false);
        y += 12;

        for (FormattedCharSequence s : font.split(Component.literal(st == 2 ? c.intro() : c.intro()), dw - 16)) {
            g.drawString(font, s, dx + 8, y, 0xFF4A3A1E, false);
            y += 9;
        }
        y += 4;

        if (st == 2) {
            g.drawString(font, "Verrouillé", dx + 8, y, 0xFF8A2A1A, false);
            y += 10;
            for (FormattedCharSequence s : font.split(Component.literal(Contracts.verrou(faux(), c)), dw - 16)) {
                g.drawString(font, s, dx + 8, y, 0xFF6B5A38, false);
                y += 9;
            }
        } else {
            int[] av = Net.ClientLore.contrats.get(c.id());
            for (int i = 0; i < c.objs().size(); i++) {
                Obj o = c.objs().get(i);
                int n = av == null ? 0 : (minecraft != null && minecraft.player != null
                        ? ContractLog.avancement(minecraft.player, c, av, i) : 0);
                boolean ok = n >= o.n();
                String txt = o.texte() + (o.n() > 1 || av != null ? "  " + n + "/" + o.n() : "");
                Ui.icon(g, ok ? Ui.I_CHECK : Ui.I_TARGET, dx + 12, y + 4, ok ? 0xFF2F6B2F : 0xFF6B5A38);
                for (FormattedCharSequence s : font.split(Component.literal(txt), dw - 40)) {
                    g.drawString(font, s, dx + 24, y, ok ? 0xFF2F6B2F : 0xFF4A3A1E, false);
                    y += 9;
                }
            }
        }

        // ---- la recompense
        int by = y0 + h - 30;
        g.drawString(font, "Récompense", dx + 8, by - 24, 0xFF6B5A38, false);
        int ix = dx + 8;
        for (ItemStack s : c.prix()) { g.renderItem(s, ix, by - 14); g.renderItemDecorations(font, s, ix, by - 14); ix += 18; }
        if (c.pieces() > 0) {
            ItemStack p = Contracts.piece(c.peuple(), c.pieces());
            g.renderItem(p, ix, by - 14); g.renderItemDecorations(font, p, ix, by - 14); ix += 18;
        }
        String plus = "+" + c.rep() + " réputation";
        g.drawString(font, plus, dx + dw - 8 - font.width(plus), by - 10, 0xFF4A3A1E, false);

        // ---- le bouton
        String label = st == 0 ? "Rendre" : st == 1 ? "Accepter" : "Verrouillé";
        int bw = 86, bx = dx + dw - 8 - bw;
        boolean hov = Ui.in(mx, my, bx, by, bw, 20);
        Ui.button(g, bx, by, bw, 20, hov, false, st != 2);
        g.drawString(font, label, bx + (bw - font.width(label)) / 2, by + 6, st == 2 ? 0xFF7A6B50 : Ui.GOLD_L, true);

        if (Net.ClientLore.contrats.containsKey(c.id()) && st != 0) {
            String ab = "Abandonner";
            int aw = font.width(ab) + 10;
            boolean ah = Ui.in(mx, my, bx - aw - 6, by, aw, 20);
            Ui.button(g, bx - aw - 6, by, aw, 20, ah, false, true);
            g.drawString(font, ab, bx - aw - 1, by + 6, 0xFFB08A6A, true);
        }
    }

    // ------------------------------------------------------------------ souris
    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        layout();
        int lx = x0 + 8, lw = listW();
        for (int i = defil; i < total() && i - defil < rows(); i++) {
            if (Ui.in(mx, my, lx + 2, rowY(i), lw - 4, 22)) { sel = i; return true; }
        }
        Contrat c = at(sel);
        if (c != null) {
            int dx = lx + lw + 8, dw = x0 + w - 8 - dx, by = y0 + h - 30, bw = 86, bx = dx + dw - 8 - bw;
            int st = etat(sel);
            if (Ui.in(mx, my, bx, by, bw, 20) && st != 2) {
                PacketDistributor.sendToServer(new Net.ContractAction(st == 0 ? 2 : 0, c.id()));
                return true;
            }
            if (Net.ClientLore.contrats.containsKey(c.id()) && st != 0) {
                String ab = "Abandonner";
                int aw = font.width(ab) + 10;
                if (Ui.in(mx, my, bx - aw - 6, by, aw, 20)) {
                    PacketDistributor.sendToServer(new Net.ContractAction(1, c.id()));
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        int max = Math.max(0, total() - rows());
        defil = Math.max(0, Math.min(max, defil - (int) Math.signum(dy)));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 256 && minecraft != null) { minecraft.setScreen(null); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
