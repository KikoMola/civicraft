package io.github.kikomola.civicraft.client.screen;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.client.Diorama;
import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.client.Look;
import io.github.kikomola.civicraft.core.CityState;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.Skill;
import io.github.kikomola.civicraft.core.UnitType;
import io.github.kikomola.civicraft.world.BoardWorld;
import net.minecraft.FileUtil;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;

/** Paso 2: tu faccion y la de cada rival. */
public class FactionScreen extends Screen {
    private static final int MARGIN = 10;
    private static final int TOP = 36;
    private static final int SKILL_WIDTH = 68;
    private static final int TAB_WIDTH = 84;
    private static final int TAB_HEIGHT = 22;

    private final SetupScreen parent;
    private final GameDraft draft;
    private final List<UiButton> skills = new ArrayList<>();
    private UiButton barbarians;
    private UiButton totalWar;
    private UiButton cityStates;
    private int rivalsTop;

    FactionScreen(SetupScreen parent, GameDraft draft) {
        super(Component.translatable("civicraft.faction.title"));
        this.parent = parent;
        this.draft = draft;
    }

    @Override
    protected void init() {
        int rivals = draft.players() - 1;
        int perRow = Math.min(4, Math.max(1, rivals));
        int rows = (rivals + perRow - 1) / perRow;
        rivalsTop = height - 34 - (22 + rows * 17);
        int count = Faction.PLAYABLE.size();
        int row = Math.min(TAB_HEIGHT, (rivalsTop - TOP - 6 + 2) / count);
        for (Faction faction : Faction.PLAYABLE) {
            addRenderableWidget(new FactionTab(MARGIN, TOP + faction.ordinal() * row, TAB_WIDTH, row - 2, faction));
        }
        int inner = width - MARGIN * 2 - 16;
        int chipWidth = (inner - (perRow - 1) * 4) / perRow;
        for (int i = 0; i < rivals; i++) {
            addRenderableWidget(new RivalChip(MARGIN + 8 + i % perRow * (chipWidth + 4),
                    rivalsTop + 20 + i / perRow * 17, chipWidth, 15, i + 1));
        }
        skills.clear();
        for (Skill skill : Skill.values()) {
            UiButton choice = addRenderableWidget(new UiButton(skillsLeft() + skill.ordinal() * (SKILL_WIDTH + 3), rivalsTop + 4,
                    SKILL_WIDTH, 13, Component.translatable("civicraft.skill." + skill.id()), UiButton.Style.NORMAL, () -> choose(skill)));
            choice.setTooltip(Tooltip.create(Component.translatable("civicraft.skill." + skill.id() + ".desc")));
            skills.add(choice);
        }
        choose(draft.rivals);
        addRenderableWidget(new UiButton(MARGIN, height - 26, 60, 18, Component.translatable("gui.back"),
                UiButton.Style.NORMAL, this::onClose));
        int choice = Math.min(110, (width - MARGIN * 2 - 60 - 120 - 24) / 3);
        barbarians = addRenderableWidget(new UiButton(MARGIN + 66, height - 26, choice, 18,
                Component.empty(), UiButton.Style.NORMAL, () -> allow(!draft.barbarians)));
        barbarians.setTooltip(Tooltip.create(Component.translatable("civicraft.barbarians.desc")));
        allow(draft.barbarians);
        cityStates = addRenderableWidget(new UiButton(MARGIN + 78 + choice * 2, height - 26, choice, 18, Component.empty(), UiButton.Style.NORMAL,
                () -> neighbours(CityState.Share.values()[(draft.cityStates.ordinal() + 1) % CityState.Share.values().length])));
        neighbours(draft.cityStates);
        totalWar = addRenderableWidget(new UiButton(MARGIN + 72 + choice, height - 26, choice, 18,
                Component.empty(), UiButton.Style.NORMAL, () -> rage(!draft.totalWar)));
        totalWar.setTooltip(Tooltip.create(Component.translatable("civicraft.total_war.desc")));
        rage(draft.totalWar);
        addRenderableWidget(new UiButton(width - MARGIN - 120, height - 26, 120, 18,
                Component.translatable("civicraft.faction.start"), UiButton.Style.PRIMARY, this::startGame));
    }

    private int skillsLeft() {
        return width - MARGIN - 8 - Skill.values().length * (SKILL_WIDTH + 3) + 3;
    }

    private void choose(Skill skill) {
        draft.rivals = skill;
        skills.forEach(choice -> choice.setSelected(skills.indexOf(choice) == skill.ordinal()));
    }

    private void allow(boolean camps) {
        draft.barbarians = camps;
        barbarians.setSelected(camps);
        barbarians.setMessage(Component.translatable(camps ? "civicraft.barbarians.on" : "civicraft.barbarians.off"));
    }

    private void neighbours(CityState.Share share) {
        draft.cityStates = share;
        cityStates.setSelected(share != CityState.Share.NONE);
        cityStates.setMessage(Component.translatable("civicraft.city_states." + share.id()));
        cityStates.setTooltip(Tooltip.create(Component.translatable("civicraft.city_states.desc")));
    }

    private void rage(boolean everyone) {
        draft.totalWar = everyone;
        cityStates.active = !everyone; // donde nadie habla con nadie, no las hay
        totalWar.setSelected(everyone);
        totalWar.setMessage(Component.translatable(everyone ? "civicraft.total_war.on" : "civicraft.total_war.off"));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Ui.worldBackdrop(g, parent.example(), width, height);
        Ui.header(g, width, title, 2);
        int left = MARGIN + TAB_WIDTH + 6;
        renderFaction(g, draft.factions.getFirst(), left, TOP, width - MARGIN - left, rivalsTop - TOP - 6);
        Ui.panel(g, MARGIN, rivalsTop, width - MARGIN * 2, height - 32 - rivalsTop);
        Ui.heading(g, Component.translatable("civicraft.faction.rivals"), MARGIN + 8, rivalsTop + 7, skillsLeft() - MARGIN - 14);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    private void startGame() {
        GameSetup setup = draft.finish();
        String name = Component.translatable("civicraft.world_name",
                Guise.text(setup.world(), "civicraft.shape." + setup.shape().id())).getString();
        String folder;
        try {
            // Carpeta en ASCII: una tilde en la ruta falla en sistemas sin locale UTF-8.
            folder = FileUtil.findAvailableName(minecraft.getLevelSource().getBaseDir(),
                    "meridiano-" + setup.shape().id(), "");
        } catch (IOException e) {
            CiviCraft.LOGGER.error("No se pudo elegir carpeta para la partida", e);
            return;
        }
        LevelSettings settings = new LevelSettings(name, GameType.SPECTATOR, false, Difficulty.PEACEFUL, true,
                BoardWorld.gameRules(), WorldDataConfiguration.DEFAULT);
        parent.release();
        minecraft.createWorldOpenFlows().createFreshLevel(folder, settings,
                new WorldOptions(setup.seed(), false, false),
                registries -> BoardWorld.dimensions(registries, setup), new TitleScreen());
    }

    private static float seconds() {
        return Util.getMillis() % 3_600_000L / 1000F;
    }

    /** Una faccion de la lista. */
    private final class FactionTab extends UiButton {
        private final Faction faction;

        FactionTab(int x, int y, int width, int height, Faction faction) {
            super(x, y, width, height, Component.translatable("civicraft.faction." + faction.id() + ".short"), Style.NORMAL,
                    () -> draft.factions.set(0, faction));
            this.faction = faction;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            boolean chosen = draft.factions.getFirst() == faction;
            g.fill(x, y, x + width, y + height, chosen || isHoveredOrFocused() ? 0xFF33466A : Ui.INK);
            g.fill(x, y, x + 4, y + height, 0xFF000000 | faction.accentColor);
            Ui.frame(g, x, y, width, height, chosen ? Ui.GOLD : isHoveredOrFocused() ? Ui.PARCHMENT : Ui.BRONZE_DARK);
            g.drawString(font, getMessage(), x + 9, y + (height - 8) / 2, chosen ? Ui.GOLD : Ui.PARCHMENT, true);
        }
    }

    // --- La faccion elegida: su lider en su tierra a la izquierda; su habilidad y sus tropas, a la derecha ---

    private static final int UNIT_WIDTH = 36;
    private static final int UNIT_HEIGHT = 36;

    private void renderFaction(GuiGraphics g, Faction faction, int x, int y, int w, int h) {
        Ui.panel(g, x, y, w, h);
        int sceneWidth = (int) (w * 0.3);
        int sx = x + 5;
        int sy = y + 5;
        int sh = h - 10;
        Look.of(faction).sky(g, sx, sy, sceneWidth, sh);
        g.enableScissor(sx, sy, sx + sceneWidth, sy + sh);
        Diorama.leader(g, faction, sx + sceneWidth * 0.52F, sy + sh * 0.76F, Math.min(sceneWidth / 4.6F, sh / 5.6F), seconds());
        g.disableScissor();
        int accent = 0xFF000000 | faction.accentColor;
        Ui.frame(g, sx, sy, sceneWidth, sh, accent);

        int tx = sx + sceneWidth + 8;
        int tw = x + w - 8 - tx;
        int th = h - 14;
        float scale = 1;
        while (scale > 0.5F && write(null, faction, (int) (tw / scale), accent) * scale > th) {
            scale -= 0.02F;
        }
        // A pixeles enteros se lee mejor: si hay un tamano asi que quepa, ese.
        if (scale < 1 && scale > Ui.smallTextScale()) {
            scale = Ui.smallTextScale();
        }
        g.pose().pushPose();
        g.pose().translate(tx, y + 8, 0);
        g.pose().scale(scale, scale, 1);
        write(g, faction, (int) (tw / scale), accent);
        g.pose().popPose();
    }

    /** Escribe los datos de una faccion a partir del origen. @param g {@code null} para solo medir @return el alto */
    private int write(@Nullable GuiGraphics g, Faction faction, int w, int accent) {
        String key = "civicraft.faction." + faction.id();
        int y = write(g, Component.translatable(key), 0, 0, w, accent);
        y = write(g, Component.translatable(key + ".leader"), 0, y, w, Ui.MUTED) + 3;
        if (g != null) {
            g.fill(0, y, w, y + 1, Ui.BRONZE_DARK);
        }
        y = write(g, Component.translatable(key + ".ability"), 0, y + 5, w, Ui.GOLD);
        y = write(g, Component.translatable(key + ".ability.desc"), 0, y, w, Ui.PARCHMENT);
        y = write(g, faction.hasHomeland()
                ? Component.translatable("civicraft.faction.homeland", Component.translatable(key + ".homeland")) : Component.translatable(key + ".homeland"), 0, y, w, Ui.MUTED) + 5;
        for (UnitType type : List.of(faction.scout, faction.vanguard, faction.heavy)) {
            if (g != null) {
                g.fill(0, y, 32, y + UNIT_HEIGHT - 3, Ui.INK_LIGHT);
                Diorama.portrait(g, type, null, faction, 0, 1, y - 0.5F, seconds());
            }
            String unit = "civicraft.unit." + type.id();
            int ty = write(g, CityPanel.unitFigures(type), UNIT_WIDTH, y + 1, w - UNIT_WIDTH, Ui.GOLD);
            ty = write(g, Component.translatable(unit + ".desc"), UNIT_WIDTH, ty, w - UNIT_WIDTH, Ui.PARCHMENT);
            y = Math.max(y + UNIT_HEIGHT, ty + 3);
        }
        return y - 3;
    }

    private int write(@Nullable GuiGraphics g, Component text, int x, int y, int w, int color) {
        return g != null ? Ui.paragraph(g, text, x, y, w, color) : y + 10 * font.split(text, w).size();
    }

    /** Un rival: color y faccion. Cada clic pasa a la siguiente. */
    private final class RivalChip extends UiButton {
        private final int player;

        RivalChip(int x, int y, int width, int height, int player) {
            super(x, y, width, height, Component.empty(), Style.NORMAL, () -> draft.cycleFaction(player));
            this.player = player;
        }

        @Override
        public Component getMessage() {
            Faction faction = draft.factions.get(player);
            return Component.translatable("civicraft.faction.rival", player + 1, Component.translatable(
                    faction == null ? "civicraft.faction.random" : "civicraft.faction." + faction.id() + ".short"));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            g.fill(x, y, x + width, y + height, isHoveredOrFocused() ? 0xFF33466A : Ui.INK_LIGHT);
            Ui.frame(g, x, y, width, height, isHoveredOrFocused() ? Ui.GOLD : Ui.BRONZE_DARK);
            g.fill(x + 4, y + 4, x + 11, y + 11, 0xFF000000 | GameSetup.playerColor(player));
            Faction faction = draft.factions.get(player);
            g.enableScissor(x, y, x + width - 2, y + height);
            g.drawString(font, getMessage(), x + 15, y + 4,
                    faction == null ? Ui.PARCHMENT : 0xFF000000 | faction.accentColor, true);
            g.disableScissor();
        }
    }
}
