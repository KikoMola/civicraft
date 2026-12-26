package io.github.kikomola.civicraft.game;

import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.LongStream;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.kikomola.civicraft.core.Article;
import io.github.kikomola.civicraft.core.Assault;
import io.github.kikomola.civicraft.core.Bond;
import io.github.kikomola.civicraft.core.Camp;
import io.github.kikomola.civicraft.core.Caravan;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.CityState;
import io.github.kikomola.civicraft.core.Court;
import io.github.kikomola.civicraft.core.Culture;
import io.github.kikomola.civicraft.core.Deal;
import io.github.kikomola.civicraft.core.Diplomacy;
import io.github.kikomola.civicraft.core.Errand;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.Faith;
import io.github.kikomola.civicraft.core.Fog;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.Government;
import io.github.kikomola.civicraft.core.Idea;
import io.github.kikomola.civicraft.core.Improvement;
import io.github.kikomola.civicraft.core.Industry;
import io.github.kikomola.civicraft.core.Knowledge;
import io.github.kikomola.civicraft.core.Lore;
import io.github.kikomola.civicraft.core.MapShape;
import io.github.kikomola.civicraft.core.MapSize;
import io.github.kikomola.civicraft.core.World;
import io.github.kikomola.civicraft.core.Opinion;
import io.github.kikomola.civicraft.core.Order;
import io.github.kikomola.civicraft.core.Patronage;
import io.github.kikomola.civicraft.core.Policy;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Race;
import io.github.kikomola.civicraft.core.Research;
import io.github.kikomola.civicraft.core.Relation;
import io.github.kikomola.civicraft.core.Road;
import io.github.kikomola.civicraft.core.Skill;
import io.github.kikomola.civicraft.core.Strike;
import io.github.kikomola.civicraft.core.Study;
import io.github.kikomola.civicraft.core.Table;
import io.github.kikomola.civicraft.core.Technology;
import io.github.kikomola.civicraft.core.Trail;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.core.UnitType;
import io.github.kikomola.civicraft.core.Verdict;
import io.github.kikomola.civicraft.core.Victory;
import net.minecraft.core.UUIDUtil;

/** Serializacion de las clases del nucleo, para guardar la partida y enviarla por red. */
public final class GameCodecs {
    /** Lo que cabe a cada lado de un trato. */
    private static final int MAX_ARTICLES = 64;
    private GameCodecs() {
    }

    public static <E extends Enum<E>> Codec<E> enumCodec(Class<E> type) {
        return Codec.STRING.comapFlatMap(name -> {
            try {
                return DataResult.success(Enum.valueOf(type, name.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                return DataResult.error(() -> "Valor desconocido de " + type.getSimpleName() + ": " + name);
            }
        }, value -> value.name().toLowerCase(Locale.ROOT));
    }

    public static final Codec<GameSetup> SETUP = RecordCodecBuilder.create(i -> i.group(
            // Las partidas de antes de que hubiera otros mundos eran de la superficie.
            enumCodec(World.class).optionalFieldOf("world", World.OVERWORLD).forGetter(GameSetup::world),
            enumCodec(MapSize.class).fieldOf("size").forGetter(GameSetup::size),
            enumCodec(MapShape.class).fieldOf("shape").forGetter(GameSetup::shape),
            Codec.LONG.fieldOf("seed").forGetter(GameSetup::seed),
            enumCodec(Faction.class).listOf(1, 8).fieldOf("players").forGetter(GameSetup::players),
            // Las partidas de antes de poder elegirlo eran asi.
            enumCodec(Skill.class).optionalFieldOf("rivals", Skill.RUTHLESS).forGetter(GameSetup::rivals),
            Codec.BOOL.optionalFieldOf("barbarians", false).forGetter(GameSetup::barbarians),
            Codec.BOOL.optionalFieldOf("total_war", false).forGetter(GameSetup::totalWar),
            enumCodec(CityState.Share.class).optionalFieldOf("city_states", CityState.Share.NONE).forGetter(GameSetup::cityStates)
    ).apply(i, GameSetup::new));

    public static final Codec<Unit> UNIT = Codec.recursive("Unit", self -> RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("id").forGetter(Unit::id),
            enumCodec(UnitType.class).fieldOf("type").forGetter(Unit::type),
            Codec.INT.fieldOf("owner").forGetter(Unit::owner),
            Codec.INT.fieldOf("tile").forGetter(Unit::tile),
            Codec.INT.fieldOf("moves_left").forGetter(Unit::movesLeft),
            enumCodec(Order.class).optionalFieldOf("order", Order.NONE).forGetter(Unit::order),
            Codec.INT.optionalFieldOf("health", Unit.MAX_HEALTH).forGetter(Unit::health),
            Codec.INT.optionalFieldOf("charges", 0).forGetter(Unit::charges),
            self.optionalFieldOf("cargo").forGetter(unit -> Optional.ofNullable(unit.cargo())),
            Codec.INT.optionalFieldOf("poison", 0).forGetter(Unit::poison),
            Codec.BOOL.optionalFieldOf("herd", false).forGetter(Unit::herd),
            Codec.BOOL.optionalFieldOf("struck", false).forGetter(Unit::struck),
            Codec.BOOL.optionalFieldOf("adrift", false).forGetter(Unit::adrift),
            Codec.INT.optionalFieldOf("goal", -1).forGetter(Unit::goal),
            Codec.INT.optionalFieldOf("armor", 0).forGetter(Unit::armor),
            Codec.BOOL.optionalFieldOf("trained", false).forGetter(Unit::trained)
    ).apply(i, (id, type, owner, tile, movesLeft, order, health, charges, cargo, poison, herd, struck, adrift, goal, armor, trained) ->
            new Unit(id, type, owner, tile, movesLeft, order, health, charges, cargo.orElse(null), poison, herd, struck, adrift, goal, armor, trained))));

    private static final Codec<Project> PROJECT = enumCodec(Project.class);

    private static final Codec<Industry.Job> JOB = RecordCodecBuilder.create(i -> i.group(
            PROJECT.fieldOf("project").forGetter(Industry.Job::project),
            Codec.INT.fieldOf("tile").forGetter(Industry.Job::tile),
            Codec.INT.fieldOf("progress").forGetter(Industry.Job::progress)
    ).apply(i, Industry.Job::new));

    private static final Codec<Industry> INDUSTRY = RecordCodecBuilder.create(i -> i.group(
            JOB.listOf().fieldOf("queue").forGetter(Industry::queue),
            Codec.unboundedMap(PROJECT, Codec.INT).fieldOf("built").forGetter(Industry::built),
            Codec.unboundedMap(PROJECT, Codec.INT).fieldOf("shelved").forGetter(Industry::shelved),
            Codec.INT.optionalFieldOf("journey", 0).forGetter(Industry::journey)
    ).apply(i, Industry::new));

    private static final Codec<Improvement> IMPROVEMENT = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("tile").forGetter(Improvement::tile),
            enumCodec(Improvement.Kind.class).fieldOf("kind").forGetter(Improvement::kind),
            Codec.BOOL.fieldOf("pillaged").forGetter(Improvement::pillaged)
    ).apply(i, Improvement::new));

    // Los campos opcionales no estan en partidas guardadas con versiones anteriores.
    public static final Codec<City> CITY = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("owner").forGetter(City::owner),
            Codec.INT.fieldOf("name").forGetter(City::name),
            Codec.INT.fieldOf("tile").forGetter(City::tile),
            Codec.INT.fieldOf("population").forGetter(City::population),
            Codec.INT.fieldOf("food").forGetter(City::food),
            Codec.INT.listOf().fieldOf("territory").forGetter(City::territory),
            INDUSTRY.optionalFieldOf("industry", Industry.EMPTY).forGetter(City::industry),
            Codec.INT.optionalFieldOf("founder", -1).forGetter(City::founder),
            Codec.INT.optionalFieldOf("health", City.MAX_HEALTH).forGetter(City::health),
            Codec.INT.optionalFieldOf("walls", 0).forGetter(City::walls),
            IMPROVEMENT.listOf().optionalFieldOf("improvements", List.of()).forGetter(City::improvements),
            Codec.INT.optionalFieldOf("fatigue", 0).forGetter(City::fatigue),
            Codec.INT.listOf().xmap(Faith::new, Faith::followers).optionalFieldOf("faith", Faith.NONE).forGetter(City::faith),
            Codec.INT.optionalFieldOf("expansion", 0).forGetter(City::expansion),
            Codec.INT.listOf().optionalFieldOf("fired", List.of()).forGetter(City::fired)
    ).apply(i, City::new));

    private static final Codec<Strike> STRIKE = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("attacker").forGetter(Strike::attacker),
            Codec.INT.fieldOf("from").forGetter(Strike::from),
            Codec.INT.fieldOf("target").forGetter(Strike::target),
            Codec.INT.fieldOf("dealt").forGetter(Strike::dealt),
            Codec.INT.fieldOf("taken").forGetter(Strike::taken),
            Codec.BOOL.fieldOf("target_falls").forGetter(Strike::targetFalls),
            Codec.BOOL.fieldOf("attacker_falls").forGetter(Strike::attackerFalls),
            Codec.BOOL.fieldOf("captured").forGetter(Strike::captured),
            Codec.BOOL.fieldOf("advances").forGetter(Strike::advances),
            Codec.INT.fieldOf("pushed_to").forGetter(Strike::pushedTo),
            Codec.INT.fieldOf("behind").forGetter(Strike::behind),
            Codec.INT.fieldOf("splash").forGetter(Strike::splash)
    ).apply(i, Strike::new));

    public static final Codec<Assault> ASSAULT = RecordCodecBuilder.create(i -> i.group(
            STRIKE.fieldOf("strike").forGetter(Assault::strike),
            UNIT.optionalFieldOf("attacker").forGetter(assault -> Optional.ofNullable(assault.attacker())),
            Codec.INT.listOf().fieldOf("approach").forGetter(Assault::approach)
    ).apply(i, (strike, attacker, approach) -> new Assault(strike, attacker.orElse(null), approach)));

    public static final Codec<Trail> TRAIL = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("unit").forGetter(Trail::unit),
            Codec.INT.listOf().fieldOf("path").forGetter(Trail::path)
    ).apply(i, Trail::new));

    private static final Codec<BitSet> TILES =
            Codec.LONG_STREAM.xmap(words -> BitSet.valueOf(words.toArray()), tiles -> LongStream.of(tiles.toLongArray()));

    private static final Codec<Camp> CAMP = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("tile").forGetter(Camp::tile),
            Codec.INT.fieldOf("age").forGetter(Camp::age)
    ).apply(i, Camp::new));

    private static final Codec<Road> ROAD = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("tile").forGetter(Road::tile),
            Codec.INT.fieldOf("owner").forGetter(Road::owner),
            Codec.BOOL.fieldOf("rails").forGetter(Road::rails)
    ).apply(i, Road::new));

    private static final Codec<Caravan> CARAVAN = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("merchant").forGetter(Caravan::merchant),
            Codec.INT.fieldOf("owner").forGetter(Caravan::owner),
            Codec.INT.listOf().fieldOf("path").forGetter(Caravan::path),
            Codec.BOOL.fieldOf("returning").forGetter(Caravan::returning)
    ).apply(i, Caravan::new));

    /** Lo que se ve en cada momento no se guarda: sale del estado. */
    public static final Codec<Knowledge> KNOWLEDGE = RecordCodecBuilder.create(i -> i.group(
            TILES.fieldOf("explored").forGetter(Knowledge::explored),
            CITY.listOf().fieldOf("cities").forGetter(Knowledge::cities),
            CAMP.listOf().optionalFieldOf("camps", List.of()).forGetter(Knowledge::camps),
            ROAD.listOf().optionalFieldOf("roads", List.of()).forGetter(Knowledge::roads)
    ).apply(i, (explored, cities, camps, roads) -> new Knowledge(explored, new BitSet(), cities, camps, roads)));

    /** Quien observa lo ve todo, y entonces no hay casillas que enumerar. */
    public static final Codec<Fog> FOG = RecordCodecBuilder.create(i -> i.group(
            TILES.optionalFieldOf("explored").forGetter(fog -> Optional.ofNullable(fog.explored())),
            TILES.optionalFieldOf("visible").forGetter(fog -> Optional.ofNullable(fog.visible())),
            Codec.unboundedMap(PROJECT, Codec.INT).optionalFieldOf("wonders", Map.of()).forGetter(Fog::wonders)
    ).apply(i, (explored, visible, wonders) -> new Fog(explored.orElse(null), visible.orElse(null), wonders)));

    private static final Codec<Table.Seat> SEAT = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.optionalFieldOf("person").forGetter(seat -> Optional.ofNullable(seat.person())),
            Codec.STRING.optionalFieldOf("name", "").forGetter(Table.Seat::name),
            Codec.BOOL.optionalFieldOf("present", false).forGetter(Table.Seat::present),
            Codec.BOOL.optionalFieldOf("ready", false).forGetter(Table.Seat::ready)
    ).apply(i, (person, name, present, ready) -> new Table.Seat(person.orElse(null), name, present, ready)));

    public static final Codec<Table> TABLE = SEAT.listOf().xmap(Table::new, Table::seats);

    private static final Codec<Technology> TECHNOLOGY = enumCodec(Technology.class);

    /** La version del arbol de tecnologias. */
    private static final int TREE = 2;

    /** Lo que se sabe de un arbol. */
    private static <T extends Enum<T> & Lore<T>> MapCodec<Study<T>> study(Codec<T> topic) {
        Codec<Set<T>> set = topic.listOf().xmap(HashSet::new, all -> all.stream().sorted().toList());
        return RecordCodecBuilder.mapCodec(i -> i.group(
                set.fieldOf("known").forGetter(Study::known),
                topic.listOf().fieldOf("plan").forGetter(Study::plan),
                Codec.unboundedMap(topic, Codec.INT).fieldOf("progress").forGetter(Study::progress),
                set.optionalFieldOf("sparks", Set.of()).forGetter(Study::sparks),
                Codec.INT.fieldOf("spare").forGetter(Study::spare)
        ).apply(i, Study::new));
    }

    private static final Codec<Research> RESEARCH = RecordCodecBuilder.create(i -> i.group(
            study(TECHNOLOGY).forGetter(Research::study),
            // Hasta la 1.1 no estaba, y el arbol era otro.
            Codec.INT.optionalFieldOf("tree", 1).forGetter(research -> TREE)
    ).apply(i, (study, tree) -> Research.resumed(study, tree < TREE)));

    private static final Codec<Patronage> PATRONAGE = RecordCodecBuilder.create(i -> i.group(
            enumCodec(CityState.Trade.class).listOf().fieldOf("friends").forGetter(Patronage::friends),
            enumCodec(CityState.Trade.class).listOf().fieldOf("wards").forGetter(Patronage::wards)
    ).apply(i, Patronage::new));

    private static final Codec<Culture> CULTURE = RecordCodecBuilder.create(i -> i.group(
            study(enumCodec(Idea.class)).forGetter(Culture::study),
            enumCodec(Government.class).fieldOf("government").forGetter(Culture::government),
            enumCodec(Policy.class).listOf().fieldOf("policies").forGetter(Culture::policies),
            Codec.INT.optionalFieldOf("unrest", 0).forGetter(Culture::unrest),
            Codec.BOOL.optionalFieldOf("open", false).forGetter(Culture::open),
            Codec.unboundedMap(PROJECT, Codec.INT).optionalFieldOf("wonders", Map.of()).forGetter(Culture::wonders),
            PATRONAGE.optionalFieldOf("patronage", Patronage.NONE).forGetter(Culture::patronage)
    ).apply(i, Culture::new));

    private static final Codec<Relation.Stand> STAND = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("opens", false).forGetter(Relation.Stand::opens),
            Codec.INT.optionalFieldOf("asked", 0).forGetter(Relation.Stand::asked),
            Codec.INT.optionalFieldOf("refused", 0).forGetter(Relation.Stand::refused),
            Codec.INT.optionalFieldOf("denounced", 0).forGetter(Relation.Stand::denounced),
            Codec.INT.optionalFieldOf("grudge", 0).forGetter(Relation.Stand::grudge),
            Codec.INT.optionalFieldOf("favor", 0).forGetter(Relation.Stand::favor)
    ).apply(i, Relation.Stand::new));

    private static final Codec<Article> ARTICLE = RecordCodecBuilder.create(i -> i.group(
            enumCodec(Article.Kind.class).fieldOf("kind").forGetter(Article::kind),
            Codec.INT.optionalFieldOf("value", 0).forGetter(Article::value)
    ).apply(i, Article::new));
    public static final Codec<Deal> DEAL = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("from").forGetter(Deal::from),
            Codec.INT.fieldOf("to").forGetter(Deal::to),
            Codec.INT.fieldOf("turn").forGetter(Deal::turn),
            ARTICLE.listOf(0, MAX_ARTICLES).fieldOf("gives").forGetter(Deal::gives),
            ARTICLE.listOf(0, MAX_ARTICLES).fieldOf("asks").forGetter(Deal::asks)
    ).apply(i, Deal::new));
    public static final Codec<Verdict> VERDICT = RecordCodecBuilder.create(i -> i.group(
            DEAL.fieldOf("deal").forGetter(Verdict::deal),
            enumCodec(Verdict.Answer.class).fieldOf("answer").forGetter(Verdict::answer),
            Codec.INT.fieldOf("balance").forGetter(Verdict::balance)
    ).apply(i, Verdict::new));
    private static final Codec<Deal.Pact> PACT = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("giver").forGetter(Deal.Pact::giver),
            ARTICLE.fieldOf("article").forGetter(Deal.Pact::article),
            Codec.INT.fieldOf("until").forGetter(Deal.Pact::until)
    ).apply(i, Deal.Pact::new));
    private static final Codec<Relation.Trade> TRADE = RecordCodecBuilder.create(i -> i.group(
            DEAL.optionalFieldOf("offer").forGetter(trade -> Optional.ofNullable(trade.offer())),
            PACT.listOf().optionalFieldOf("pacts", List.of()).forGetter(Relation.Trade::pacts),
            Codec.INT.optionalFieldOf("signed", 0).forGetter(Relation.Trade::signed)
    ).apply(i, (offer, pacts, signed) -> new Relation.Trade(offer.orElse(null), pacts, signed)));
    private static final Codec<Bond> BOND = RecordCodecBuilder.create(i -> i.group(
            enumCodec(Bond.Kind.class).fieldOf("kind").forGetter(Bond::kind),
            Codec.INT.fieldOf("until").forGetter(Bond::until)
    ).apply(i, Bond::new));
    private static final Codec<Relation> RELATION = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("low").forGetter(Relation::low),
            Codec.INT.fieldOf("high").forGetter(Relation::high),
            Codec.BOOL.fieldOf("war").forGetter(Relation::war),
            Codec.INT.optionalFieldOf("aggressor", -1).forGetter(Relation::aggressor),
            Codec.INT.fieldOf("since").forGetter(Relation::since),
            Codec.INT.optionalFieldOf("truce", 0).forGetter(Relation::truce),
            STAND.fieldOf("first").forGetter(Relation::first),
            STAND.fieldOf("second").forGetter(Relation::second),
            TRADE.optionalFieldOf("trade", Relation.Trade.NONE).forGetter(Relation::trade),
            BOND.optionalFieldOf("bond").forGetter(relation -> Optional.ofNullable(relation.bond()))
    ).apply(i, (low, high, war, aggressor, since, truce, first, second, trade, bond) ->
            new Relation(low, high, war, aggressor, since, truce, first, second, trade, bond.orElse(null))));

    private static final Codec<Errand> ERRAND = RecordCodecBuilder.create(i -> i.group(
            enumCodec(Errand.Kind.class).fieldOf("kind").forGetter(Errand::kind),
            Codec.INT.optionalFieldOf("value", -1).forGetter(Errand::value),
            Codec.INT.fieldOf("turn").forGetter(Errand::turn)
    ).apply(i, Errand::new));

    private static final Codec<Court.Suit> SUIT = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("favor", 0).forGetter(Court.Suit::favor),
            Codec.INT.optionalFieldOf("lavish", 0).forGetter(Court.Suit::lavish),
            Codec.INT.optionalFieldOf("gifted", 0).forGetter(Court.Suit::gifted)
    ).apply(i, Court.Suit::new));

    private static final Codec<Court.Hire> HIRE = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("by").forGetter(Court.Hire::by),
            Codec.INT.fieldOf("foe").forGetter(Court.Hire::foe),
            Codec.INT.fieldOf("target").forGetter(Court.Hire::target),
            Codec.INT.fieldOf("until").forGetter(Court.Hire::until)
    ).apply(i, Court.Hire::new));

    private static final Codec<Court> COURT = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("owner").forGetter(Court::owner),
            SUIT.listOf().optionalFieldOf("suits", List.of()).forGetter(Court::suits),
            Codec.INT.optionalFieldOf("patron", -1).forGetter(Court::patron),
            Codec.INT.optionalFieldOf("since", 0).forGetter(Court::since),
            ERRAND.optionalFieldOf("errand").forGetter(court -> Optional.ofNullable(court.errand())),
            HIRE.optionalFieldOf("hire").forGetter(court -> Optional.ofNullable(court.hire())),
            Codec.INT.optionalFieldOf("taker", -1).forGetter(Court::taker)
    ).apply(i, (owner, suits, patron, since, errand, hire, taker) -> new Court(owner, suits, patron, since, errand.orElse(null), hire.orElse(null), taker)));

    private static final Codec<Diplomacy> DIPLOMACY = RecordCodecBuilder.create(i -> i.group(
            enumCodec(Diplomacy.Footing.class).fieldOf("footing").forGetter(Diplomacy::footing),
            RELATION.listOf().fieldOf("relations").forGetter(Diplomacy::relations),
            COURT.listOf().optionalFieldOf("courts", List.of()).forGetter(Diplomacy::courts)
    ).apply(i, Diplomacy::new));

    public static final Codec<GameState> STATE = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("turn").forGetter(GameState::turn),
            UNIT.listOf().fieldOf("units").forGetter(GameState::units),
            CITY.listOf().optionalFieldOf("cities", List.of()).forGetter(GameState::cities),
            Codec.INT.optionalFieldOf("next_unit", 0).forGetter(GameState::nextUnit),
            RESEARCH.listOf().optionalFieldOf("research", List.of()).forGetter(GameState::research),
            CULTURE.listOf().optionalFieldOf("cultures", List.of()).forGetter(GameState::cultures),
            // Se llama asi desde que solo las tenian los piglins, y eran de oro.
            Codec.INT.listOf().optionalFieldOf("gold", List.of()).forGetter(GameState::emeralds),
            CAMP.listOf().optionalFieldOf("camps", List.of()).forGetter(GameState::camps),
            ROAD.listOf().optionalFieldOf("roads", List.of()).forGetter(GameState::roads),
            CARAVAN.listOf().optionalFieldOf("caravans", List.of()).forGetter(GameState::caravans),
            // Hasta la 1.2 no se hablaba nadie: esas partidas siguen en guerra, pero ya pueden firmar la paz.
            DIPLOMACY.optionalFieldOf("diplomacy", Diplomacy.WAR).forGetter(GameState::diplomacy)
    ).apply(i, (turn, units, cities, next, research, cultures, emeralds, camps, roads, caravans, diplomacy) ->
            new GameState(turn, units, cities, next, research, cultures, emeralds, camps, roads, caravans, diplomacy, Fog.CLEAR)));

    public static final Codec<Victory.Outcome> OUTCOME = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("winner").forGetter(Victory.Outcome::winner),
            enumCodec(Victory.class).fieldOf("victory").forGetter(Victory.Outcome::victory),
            Codec.INT.fieldOf("turn").forGetter(Victory.Outcome::turn)
    ).apply(i, Victory.Outcome::new));

    private static final Codec<Race.Might> MIGHT = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("cities").forGetter(Race.Might::cities),
            Codec.INT.fieldOf("army").forGetter(Race.Might::army),
            Codec.INT.fieldOf("lore").forGetter(Race.Might::lore),
            Codec.INT.fieldOf("emeralds").forGetter(Race.Might::emeralds)
    ).apply(i, Race.Might::new));

    private static final Codec<Race.Standing> STANDING = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.fieldOf("alive").forGetter(Race.Standing::alive),
            Codec.INT.fieldOf("capital").forGetter(Race.Standing::capital),
            Codec.INT.fieldOf("steps").forGetter(Race.Standing::steps),
            Codec.INT.fieldOf("religion").forGetter(Race.Standing::religion),
            Codec.INT.fieldOf("journey").forGetter(Race.Standing::journey),
            MIGHT.fieldOf("might").forGetter(Race.Standing::might)
    ).apply(i, Race.Standing::new));

    private static final Codec<Opinion> OPINION = RecordCodecBuilder.<Opinion.Reason>create(i -> i.group(
            enumCodec(Opinion.Motive.class).fieldOf("motive").forGetter(Opinion.Reason::motive),
            Codec.INT.fieldOf("value").forGetter(Opinion.Reason::value)
    ).apply(i, Opinion.Reason::new)).listOf().xmap(Opinion::new, Opinion::reasons);

    public static final Codec<Race> RACE = RecordCodecBuilder.create(i -> i.group(
            STANDING.listOf().fieldOf("standings").forGetter(Race::standings),
            OUTCOME.optionalFieldOf("outcome").forGetter(race -> Optional.ofNullable(race.outcome())),
            OPINION.listOf().fieldOf("opinions").forGetter(Race::opinions)
    ).apply(i, (standings, outcome, opinions) -> new Race(standings, outcome.orElse(null), opinions)));
}
