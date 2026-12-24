package io.github.kikomola.civicraft.client.screen;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.client.Diorama;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.Skill;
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

    private final SetupScreen parent;
    private final GameDraft draft;
    private final List<UiButton> skills = new ArrayList<>();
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
        int cardWidth = (width - MARGIN * 3) / 2;
        for (Faction faction : Faction.values()) {
            addRenderableWidget(new FactionCard(MARGIN + faction.ordinal() * (cardWidth + MARGIN), TOP, cardWidth,
                    rivalsTop - TOP - 6, faction));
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
        addRenderableWidget(new UiButton(MARGIN, height - 26, 80, 18, Component.translatable("gui.back"),
                UiButton.Style.NORMAL, this::onClose));
        addRenderableWidget(new UiButton(width - MARGIN - 130, height - 26, 130, 18,
                Component.translatable("civicraft.faction.start"), UiButton.Style.PRIMARY, this::startGame));
    }

    private int skillsLeft() {
        return width - MARGIN - 8 - Skill.values().length * (SKILL_WIDTH + 3) + 3;
    }

    private void choose(Skill skill) {
        draft.rivals = skill;
        skills.forEach(choice -> choice.setSelected(skills.indexOf(choice) == skill.ordinal()));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Ui.worldBackdrop(g, parent.example(), width, height);
        Ui.header(g, width, title, 2);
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
                Component.translatable("civicraft.shape." + setup.shape().id())).getString();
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

    /** Tarjeta de faccion: el lider en su tierra a la izquierda, sus datos a la derecha. */
    private final class FactionCard extends UiButton {
        private final Faction faction;

        FactionCard(int x, int y, int width, int height, Faction faction) {
            super(x, y, width, height, Component.translatable("civicraft.faction." + faction.id()), Style.NORMAL,
                    () -> draft.factions.set(0, faction));
            this.faction = faction;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            boolean chosen = draft.factions.getFirst() == faction;
            int accent = 0xFF000000 | faction.accentColor;
            Ui.panel(g, x, y, width, height);
            if (chosen) {
                Ui.frame(g, x - 1, y - 1, width + 2, height + 2, Ui.GOLD);
                Ui.frame(g, x, y, width, height, Ui.GOLD);
            } else if (isHoveredOrFocused()) {
                Ui.frame(g, x, y, width, height, Ui.PARCHMENT);
            }

            int sceneWidth = (int) (width * 0.42);
            int sx = x + 5;
            int sy = y + 5;
            int sh = height - 10;
            boolean desert = faction == Faction.SIROCCO;
            g.fillGradient(sx, sy, sx + sceneWidth, sy + sh, desert ? 0xFF6FB2DA : 0xFF39506F, desert ? 0xFFF6D9A0 : 0xFFB9CFE0);
            g.enableScissor(sx, sy, sx + sceneWidth, sy + sh);
            Diorama.leader(g, faction, sx + sceneWidth * 0.52F, sy + sh * 0.76F,
                    Math.min(sceneWidth / 4.6F, sh / 5.6F), seconds());
            g.disableScissor();
            Ui.frame(g, sx, sy, sceneWidth, sh, accent);

            int tx = sx + sceneWidth + 7;
            int tw = x + width - 7 - tx;
            float scale = textHeight(tw) <= height - 14 ? 1 : Ui.smallTextScale();
            g.pose().pushPose();
            g.pose().translate(tx, y + 8, 0);
            g.pose().scale(scale, scale, 1);
            renderText(g, (int) (tw / scale), accent);
            g.pose().popPose();
        }

        private static final int UNIT_WIDTH = 32;

        private void renderText(GuiGraphics g, int w, int accent) {
            int y = 0;
            for (var line : font.split(getMessage(), w)) {
                g.drawString(font, line, 0, y, accent, true);
                y += 10;
            }
            y = Ui.paragraph(g, text("leader"), 0, y, w, Ui.MUTED) + 3;
            g.fill(0, y, w, y + 1, Ui.BRONZE_DARK);
            y += 5;
            y = Ui.paragraph(g, text("ability"), 0, y, w, Ui.GOLD);
            y = Ui.paragraph(g, text("ability.desc"), 0, y, w, Ui.PARCHMENT) + 4;
            Diorama.unit(g, faction.uniqueUnit, null, faction, 0, 14, y + 27, faction == Faction.SIROCCO ? 7.5F : 12, seconds());
            y = Ui.paragraph(g, unitName(), UNIT_WIDTH, y + 3, w - UNIT_WIDTH, Ui.GOLD);
            Ui.paragraph(g, unitMovement(), UNIT_WIDTH, y, w - UNIT_WIDTH, Ui.PARCHMENT);
        }

        /** Alto que ocupa {@link #renderText} a tamano normal. */
        private int textHeight(int w) {
            int lines = lines(getMessage(), w) + lines(text("leader"), w) + lines(text("ability"), w)
                    + lines(text("ability.desc"), w);
            int unit = 3 + 10 * (lines(unitName(), w - UNIT_WIDTH) + lines(unitMovement(), w - UNIT_WIDTH));
            return lines * 10 + 12 + Math.max(29, unit);
        }

        private int lines(Component text, int w) {
            return font.split(text, w).size();
        }

        private Component unitName() {
            return Component.translatable("civicraft.unit." + faction.uniqueUnit.id());
        }

        private Component unitMovement() {
            return Component.translatable("civicraft.unit.movement", faction.uniqueUnit.movement);
        }

        private Component text(String key) {
            return Component.translatable("civicraft.faction." + faction.id() + "." + key);
        }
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
