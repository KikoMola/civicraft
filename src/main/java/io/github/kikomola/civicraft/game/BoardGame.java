package io.github.kikomola.civicraft.game;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.core.Affair;
import io.github.kikomola.civicraft.core.Barbarians;
import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.Bot;
import io.github.kikomola.civicraft.core.CityState;
import io.github.kikomola.civicraft.core.CityStates;
import io.github.kikomola.civicraft.core.Deal;
import io.github.kikomola.civicraft.core.Deed;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.Knowledge;
import io.github.kikomola.civicraft.core.Match;
import io.github.kikomola.civicraft.core.Order;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Strike;
import io.github.kikomola.civicraft.core.Table;
import io.github.kikomola.civicraft.core.Technology;
import io.github.kikomola.civicraft.core.Government;
import io.github.kikomola.civicraft.core.Idea;
import io.github.kikomola.civicraft.core.Parley;
import io.github.kikomola.civicraft.core.Policy;
import io.github.kikomola.civicraft.core.Verdict;
import io.github.kikomola.civicraft.core.Victory;
import io.github.kikomola.civicraft.world.BoardChunkGenerator;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Partida en curso en el servidor, con quienes la juegan. Se guarda junto al mundo. Cada accion dice si era legal; lo
 * que ha pasado con la ultima se le pide despues para contarselo a cada jugador.
 */
public final class BoardGame extends SavedData {
    private static final String FILE = "civicraft_game";

    private Match match;
    private Table table;
    /** Si se acaba de crear el mundo. */
    private boolean fresh;
    /** Lo que ha pasado con la ultima accion, por orden: la propia accion y, si ha pasado el turno, lo que haya traido. */
    private final List<Deed> deeds = new ArrayList<>();
    /** La mesa con el turno terminado, mientras se cuenta lo que ha hecho la maquina, o {@code null} si no ha pasado. */
    @Nullable
    private Table closing;

    private BoardGame(Match match, Table table) {
        this.match = match;
        this.table = table;
    }

    /** La partida de este servidor, o {@code null} si su mundo no es un tablero. */
    @Nullable
    public static BoardGame get(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (!(level.getChunkSource().getGenerator() instanceof BoardChunkGenerator generator)) {
            return null;
        }
        Board board = generator.board();
        return level.getDataStorage().computeIfAbsent(new Factory<>(() -> start(board), (tag, registries) -> load(board, tag)), FILE);
    }

    private static BoardGame start(Board board) {
        BoardGame game = new BoardGame(Match.start(board), Table.of(board.setup().players().size()));
        game.fresh = true;
        game.setDirty();
        return game;
    }

    private static BoardGame load(Board board, CompoundTag tag) {
        GameState state = GameCodecs.STATE.parse(NbtOps.INSTANCE, tag.get("state")).getOrThrow();
        if (!tag.getCompound("state").contains("research")) {
            state = state.inheritingResearch(board.setup());
        }
        // Las partidas anteriores a la niebla no guardan nada: se empieza sabiendo lo que se ve ahora.
        List<Knowledge> knowledge = tag.contains("knowledge")
                ? GameCodecs.KNOWLEDGE.listOf().parse(NbtOps.INSTANCE, tag.get("knowledge")).getOrThrow() : List.of();
        Victory.Outcome outcome = tag.contains("outcome")
                ? GameCodecs.OUTCOME.parse(NbtOps.INSTANCE, tag.get("outcome")).getOrThrow() : null;
        return new BoardGame(Match.resume(board, state, knowledge, outcome), loadTable(board, tag).empty());
    }

    private static Table loadTable(Board board, CompoundTag tag) {
        if (tag.contains("table")) {
            return GameCodecs.TABLE.parse(NbtOps.INSTANCE, tag.get("table")).getOrThrow();
        }
        // Antes solo jugaba una persona, y no se guardaba su nombre. Se pone al dia en cuanto entra.
        Table table = Table.of(board.setup().players().size());
        return tag.hasUUID("human") ? table.sit(tag.getUUID("human"), "?", tag.getInt("seat")) : table;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("state", GameCodecs.STATE.encodeStart(NbtOps.INSTANCE, match.state()).getOrThrow());
        tag.put("knowledge", GameCodecs.KNOWLEDGE.listOf().encodeStart(NbtOps.INSTANCE, match.knowledge()).getOrThrow());
        if (match.outcome() != null) {
            tag.put("outcome", GameCodecs.OUTCOME.encodeStart(NbtOps.INSTANCE, match.outcome()).getOrThrow());
        }
        tag.put("table", GameCodecs.TABLE.encodeStart(NbtOps.INSTANCE, table.empty()).getOrThrow());
        return tag;
    }

    boolean isFresh() {
        return fresh;
    }

    public Board board() {
        return match.board();
    }

    /** El estado real, con lo que nadie ve incluido. */
    public GameState state() {
        return match.state();
    }

    Match match() {
        return match;
    }

    Table table() {
        return table;
    }

    // --- Personas ---

    /**
     * Entra una persona.
     *
     * @param owner si el mundo es suyo, por jugar en su propio ordenador
     * @return si tiene sitio en la partida
     */
    boolean join(UUID person, String name, boolean owner) {
        begin();
        seat(owner ? table.joinAsOwner(person, name, state()::isAlive) : table.join(person, name, state()::isAlive));
        return playerOf(person) != Table.OBSERVER;
    }

    /** Se va una persona. Si era la ultima por terminar, el turno pasa. */
    void leave(UUID person) {
        begin();
        seat(table.leave(person));
        settle();
    }

    int playerOf(UUID person) {
        return table.seatOf(person);
    }

    /** Pone a una persona a manejar a otro jugador, sea de quien sea. */
    boolean sit(UUID person, String name, int player) {
        begin();
        return seat(table.sit(person, name, player));
    }

    /** Lo mismo cuando lo pide cualquiera: solo a un sitio libre y antes de que pase el primer turno. */
    boolean take(UUID person, String name, int player) {
        return player >= 0 && player < table.seats().size() && canChoose() && table.seats().get(player).isFree()
                && state().isAlive(player) && sit(person, name, player);
    }

    private boolean canChoose() {
        return state().turn() == 1;
    }

    /** Echa de su sitio a quien lo ocupe. */
    boolean free(int player) {
        begin();
        boolean freed = seat(table.free(player));
        settle();
        return freed;
    }

    private boolean seat(Table next) {
        if (next.equals(table)) {
            return false;
        }
        table = next;
        setDirty();
        return true;
    }

    /** @param turn turno al que se refiere: si ya ha pasado, el mensaje llega tarde y se ignora */
    public boolean endTurn(int player, int turn, boolean ready) {
        begin();
        if (player == Table.OBSERVER || turn != state().turn() || !seat(table.ready(player, ready))) {
            return false;
        }
        settle();
        return true;
    }

    /** Si todos han terminado, juegan los sitios libres y pasa el turno. */
    private void settle() {
        if (!table.isDone(state()::isAlive)) {
            return;
        }
        closing = table;
        int seats = table.seats().size();
        for (int i = 0; i < seats; i++) {
            int player = (i + state().turn()) % seats; // cada turno empieza una distinta: mover antes ayuda
            if (table.seats().get(player).isFree() && state().isAlive(player)) {
                playAlone(player);
            }
        }
        try {
            CityStates.play(match).forEach(this::replace);
        } catch (RuntimeException e) {
            CiviCraft.LOGGER.error("Las ciudades-estado no han podido jugar el turno {}", state().turn(), e);
        }
        try {
            Barbarians.play(match).forEach(this::replace);
        } catch (RuntimeException e) {
            CiviCraft.LOGGER.error("Los barbaros no han podido jugar el turno {}", state().turn(), e);
        }
        seat(table.newTurn());
        replace(new Deed(match, match.endTurn(), Table.OBSERVER));
    }

    private void playAlone(int player) {
        try {
            Bot.play(match, player).forEach(this::replace);
        } catch (RuntimeException e) {
            // Sin azar, fallaria igual cada vez que se cargase la partida: mejor que pierda un turno que dejarla inservible.
            CiviCraft.LOGGER.error("La maquina no ha podido jugar el turno {} del jugador {}", state().turn(), player + 1, e);
        }
    }

    // --- Acciones ---

    /** Mueve la unidad o, si no llega este turno, la pone en camino. @return si el movimiento era legal */
    public boolean move(int player, int unitId, int destination) {
        begin();
        return player != Table.OBSERVER && (replace(new Deed(match, match.march(unitId, destination, player), player))
                || replace(new Deed(match, match.travel(unitId, destination, player), Table.OBSERVER)));
    }

    /** @return si ha cambiado algo: la ciudad se ha fundado o se ha descubierto por que no se puede */
    public boolean foundCity(int player, int unitId) {
        begin();
        return player != Table.OBSERVER && replace(match.foundCity(unitId, player));
    }

    /** @return si la orden era legal, aunque algo oculto la haya dejado en un movimiento */
    public boolean attack(int player, int unitId, int target) {
        begin();
        if (player == Table.OBSERVER) {
            return false;
        }
        Strike strike = match.strike(unitId, target, player);
        if (!replace(new Deed(match, match.attack(unitId, target, player), strike, List.of(), player))) {
            return false;
        }
        settle(); // puede haber eliminado al unico que faltaba por terminar
        return true;
    }

    /** Dispara una ciudad o su cuartel. */
    public boolean fire(int player, int city, int target) {
        begin();
        Strike strike = player == Table.OBSERVER ? null : match.volley(city, target, player);
        if (strike == null || !replace(new Deed(match, match.fire(city, target, player), strike, List.of(), player))) {
            return false;
        }
        settle(); // puede haber eliminado al unico que faltaba por terminar
        return true;
    }

    public boolean order(int player, int unitId, Order order) {
        begin();
        return order == Order.EXPLORE ? replace(new Deed(match, match.explore(unitId, player), Table.OBSERVER)) : replace(state().order(unitId, order, player));
    }

    /** Un comerciante abre una ruta hacia otra ciudad. */
    public boolean trade(int player, int unitId, int city) {
        begin();
        return player != Table.OBSERVER && replace(match.trade(unitId, city, player));
    }

    /** La unidad trabaja en la casilla que pisa: construye, repara o saquea. */
    public boolean work(int player, int unitId) {
        begin();
        return player != Table.OBSERVER && replace(state().work(unitId, player, board().setup(), board().map()));
    }

    /** Dos unidades pasan a ser una. */
    public boolean merge(int player, int unitId, int partnerId) {
        begin();
        return player != Table.OBSERVER && replace(match.merge(unitId, partnerId, player));
    }

    public boolean enqueue(int player, int city, Project project, int site) {
        begin();
        return replace(state().enqueue(city, project, site, player, board().map()));
    }

    public boolean buy(int player, int city) {
        begin();
        return replace(state().buy(city, player, board().setup()));
    }

    public boolean buyLand(int player, int city, int tile) {
        begin();
        return replace(state().buyLand(city, tile, player, board().setup(), board().map()));
    }

    /** @param promote adelantar el trabajo un puesto; si no, retirarlo */
    public boolean editQueue(int player, int city, int index, boolean promote) {
        begin();
        return replace(promote ? state().promoteJob(city, index, player) : state().cancelJob(city, index, player));
    }

    /** @param append dejar la tecnologia para despues de lo ya planeado */
    public boolean study(int player, Technology technology, boolean append) {
        begin();
        return replace(state().study(technology, append, player));
    }

    /** @param append dejar la idea para despues de lo ya planeado */
    public boolean ponder(int player, Idea idea, boolean append) {
        begin();
        return replace(state().ponder(idea, append, player));
    }

    public boolean adopt(int player, Government government) {
        begin();
        return replace(state().adopt(government, player));
    }

    /** @param enact poner la carta; si no, quitarla */
    public boolean decree(int player, Policy policy, boolean enact) {
        begin();
        return replace(state().decree(policy, enact, player));
    }

    /** Un jugador le dice algo a otro. Si a ese no lo lleva nadie, contesta en el momento. */
    public boolean talk(int player, int rival, Parley word) {
        begin();
        if (player == Table.OBSERVER || !state().isAlive(player) || !state().isAlive(rival) || CityState.is(rival) && !word.suitsCityStates() || !replace(match.parley(word, player, rival))) {
            return false;
        }
        if (CityState.is(rival)) {
            CityStates.answer(match, rival).forEach(this::replace);
        } else if (table.seats().get(rival).isFree()) {
            Bot.answer(match, rival).forEach(this::replace);
        }
        return true;
    }

    /** Un jugador acuerda algo con una ciudad-estado. */
    public boolean agree(int player, Affair affair, int city, int target) {
        begin();
        return player != Table.OBSERVER && replace(state().agreed(affair, player, city, target, match.board().map()));
    }

    /** Un jugador le propone un trato a otro, o le pregunta que le parece. Las personas contestan cuando les toca; la maquina, en el momento. */
    public Verdict bargain(int player, Deal deal, Verdict.Request request) {
        begin();
        int rival = deal.to();
        if (player == Table.OBSERVER || deal.from() != player || rival < 0 || rival >= table.seats().size() || !state().isAlive(player) || !state().isAlive(rival)) {
            return new Verdict(deal, Verdict.Answer.IMPOSSIBLE, 0);
        }
        Verdict verdict = match.considered(deal, !table.seats().get(rival).isFree(), request == Verdict.Request.EVEN);
        if (request != Verdict.Request.SIGN || verdict.answer() != Verdict.Answer.YES && verdict.answer() != Verdict.Answer.PERSON) {
            return verdict;
        }
        Match next = match.offer(deal);
        if (verdict.answer() == Verdict.Answer.YES) {
            replace(next.state().diplomacy().between(player, rival).trade().offer() == null ? next : next.parley(Parley.ACCEPT_DEAL, rival, player));
            return new Verdict(deal, Verdict.Answer.SIGNED, 0);
        }
        replace(next);
        return verdict;
    }

    // --- Lo que se cuenta de la ultima accion ---

    List<Deed> deeds() {
        return deeds;
    }

    /** La mesa que se ensena mientras se cuenta lo que ha hecho la maquina: aun no se puede empezar el turno siguiente. */
    Table closingTable() {
        return closing != null ? closing : table;
    }

    /** Empieza otra accion: la anterior ya se ha contado. */
    private void begin() {
        deeds.clear();
        closing = null;
    }

    private boolean replace(GameState next) {
        return replace(match.with(next));
    }

    private boolean replace(Match next) {
        return replace(new Deed(match, next));
    }

    private boolean replace(Deed deed) {
        if (deed.after() == match) {
            return false;
        }
        deeds.add(deed);
        match = deed.after();
        setDirty();
        return true;
    }
}
