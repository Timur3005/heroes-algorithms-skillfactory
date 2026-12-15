import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.Program;
import com.battle.heroes.army.programs.computer.ComputerArcherProgram;
import com.battle.heroes.army.programs.computer.ComputerKnightProgram;
import com.battle.heroes.army.programs.user.UserArcherProgram;
import com.battle.heroes.army.programs.user.UserKnightProgram;
import com.battle.heroes.util.GameSpeedUtil;
import programs.GeneratePresetImpl;
import programs.SimulateBattleImpl;
import programs.SuitableForAttackUnitsFinderImpl;
import programs.UnitTargetPathFinderImpl;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

public class ArmyAlgorithmsTest {
    public static void main(String[] args) throws Exception {
        fillsBudgetByEfficiency();
        appliesTypeLimitAcrossTemplates();
        placesUnitsIndependentlyOfTemplates();
        alternatesTurnsAndSkipsFallenUnits();
        endsWhenNeitherSideChangesTheBattlefield();
        continuesAfterMovementWithoutATarget();
        skipsTurnsAgainstAnEliminatedArmy();
        delegatesDamageToGamePrograms();
        retriesMeleeWhenAReachableTargetExists();
        stopsWhenOneSideHasNoLegalTarget();
        stopsWhenLastReachableTargetFalls();
        System.out.println("ArmyAlgorithmsTest passed");
    }

    private static void fillsBudgetByEfficiency() {
        Unit swordsman = template("Swordsman", 10, 4, 4);
        Unit archer = template("Archer", 15, 8, 8);
        Unit knight = template("Knight", 1, 21, 21);
        Unit pikeman = template("Pikeman", 100, 1, 3);
        List<Unit> templates = List.of(pikeman, archer, knight, swordsman);

        Army army = new GeneratePresetImpl().generate(templates, 19);
        check(army.getUnits().stream().map(Unit::getUnitType).toList().equals(
                        List.of("Swordsman", "Swordsman", "Swordsman", "Swordsman", "Pikeman")),
                "Attack efficiency takes precedence; health efficiency breaks attack ties; unaffordable types are skipped");
        check(army.getPoints() == 19, "The army total is the sum of unit costs");
        check(new GeneratePresetImpl().generate(templates, 2).getUnits().isEmpty(),
                "An unaffordable budget produces an empty army");
    }

    private static void appliesTypeLimitAcrossTemplates() {
        Unit knight = template("Knight", 12, 10, 10);
        Unit otherKnight = template("Knight", 10, 9, 10);
        Unit archer = template("Archer", 10, 1, 7);
        Army army = new GeneratePresetImpl().generate(List.of(knight, otherKnight, archer), 131);

        List<Unit> units = army.getUnits();
        check(units.stream().filter(unit -> unit.getUnitType().equals("Knight")).count() == 11,
                "Repeated templates share the per-type limit");
        check(units.stream().filter(unit -> unit.getUnitType().equals("Archer")).count() == 3,
                "Budget left after reaching a type's limit is spent on the next type");
        check(army.getPoints() == units.stream().mapToInt(Unit::getCost).sum() && army.getPoints() == 131,
                "Purchases respect the maximum total cost");
    }

    private static void placesUnitsIndependentlyOfTemplates() {
        Unit knight = template("Knight", 30, 5, 50);
        knight.getAttackBonuses().put("Archer", 2.0);
        List<Unit> templates = new ArrayList<>(List.of(template("Archer", 10, 2, 20), knight,
                template("Swordsman", 20, 4, 40), template("Pikeman", 15, 3, 30)));
        List<Unit> originalOrder = List.copyOf(templates);
        Army army = new GeneratePresetImpl().generate(templates, 2_000);
        Set<String> names = new HashSet<>();
        Set<String> cells = new HashSet<>();

        check(army.getUnits().size() == 44, "All four types can reach the limit");
        for (Unit unit : army.getUnits()) {
            check(names.add(unit.getName()) && unit.getName().matches(unit.getUnitType() + " (?:[1-9]|1[01])"),
                    "Names are unique and include the type and number");
            int x = unit.getxCoordinate();
            int y = unit.getyCoordinate();
            check(x >= 0 && x < 3 && y >= 0 && y < 21 && cells.add(x + "," + y),
                    "Each unit starts in a distinct cell on the computer side");
            check(!templates.contains(unit), "Each purchased unit is a separate instance");
        }
        Unit copy = army.getUnits().stream().filter(unit -> unit.getUnitType().equals("Knight")).findFirst().orElseThrow();
        check(copy.getAttackBonuses().equals(knight.getAttackBonuses()), "Copies preserve bonuses");
        copy.getAttackBonuses().clear();
        check(templates.equals(originalOrder) && knight.getAttackBonuses().equals(Map.of("Archer", 2.0))
                        && knight.getName().equals("Knight") && knight.getxCoordinate() == 0 && knight.getyCoordinate() == 0,
                "Generation and copies leave the templates unchanged");
    }

    private static void alternatesTurnsAndSkipsFallenUnits() throws Exception {
        Unit fastPlayer = template("player fast", 30, 9, 1);
        Unit middlePlayer = template("player middle", 30, 6, 1);
        Unit slowPlayer = template("player slow", 30, 4, 1);
        Unit fastComputer = template("computer fast", 19, 8, 1);
        Unit slowComputer = template("computer slow", 6, 7, 1);
        Army player = new Army(List.of(slowPlayer, middlePlayer, fastPlayer));
        Army computer = new Army(List.of(slowComputer, fastComputer));
        List<String> turns = new ArrayList<>();

        installTurn(fastPlayer, turns, () -> strike(fastPlayer, fastComputer));
        installTurn(middlePlayer, turns, () -> strike(middlePlayer, slowComputer));
        installTurn(slowPlayer, turns, () -> strike(slowPlayer, fastComputer));
        installTurn(fastComputer, turns, () -> strike(fastComputer, fastPlayer));
        installTurn(slowComputer, turns, () -> strike(slowComputer, fastPlayer));
        simulator((attacker, target) -> turns.add("log " + attacker.getName())).simulate(player, computer);

        check(turns.equals(List.of("player fast", "log player fast", "computer fast", "log computer fast",
                        "player middle", "log player middle", "player slow", "log player slow",
                        "player fast", "log player fast")),
                "Turns alternate by descending attack, skip casualties and stop immediately after the final blow: " + turns);
        check(computer.getUnits().equals(List.of(slowComputer, fastComputer))
                        && !slowComputer.isAlive() && !fastComputer.isAlive(),
                "The battle preserves army rosters so the game can display fallen units");
    }

    private static void endsWhenNeitherSideChangesTheBattlefield() throws Exception {
        Unit player = template("player", 10, 4, 1);
        Unit computer = template("computer", 10, 4, 1);
        List<String> turns = new ArrayList<>();
        installTurn(player, turns, () -> null);
        installTurn(computer, turns, () -> computer);

        simulator((attacker, target) -> turns.add(target == null ? "no target" : target.getName()))
                .simulate(new Army(List.of(player)), new Army(List.of(computer)));

        check(turns.equals(List.of("player", "no target", "computer", "computer")),
                "A full round without changes ends the battle and both results reach the logger");
    }

    private static void continuesAfterMovementWithoutATarget() throws Exception {
        Unit player = template("player", 5, 5, 1);
        Unit computer = template("computer", 5, 5, 1);
        List<String> turns = new ArrayList<>();
        installTurn(player, turns, () -> {
            if (player.getxCoordinate() == 0) {
                player.setxCoordinate(1);
                return null;
            }
            return strike(player, computer);
        });
        installTurn(computer, turns, () -> null);

        new SimulateBattleImpl().simulate(new Army(List.of(player)), new Army(List.of(computer)));
        check(turns.equals(List.of("player", "computer", "player")) && !computer.isAlive(),
                "Movement without damage counts as progress into the next round");
    }

    private static void skipsTurnsAgainstAnEliminatedArmy() throws InterruptedException {
        Unit player = template("player", 10, 4, 1);
        Unit fallen = template("fallen", 10, 4, 1);
        fallen.setAlive(false);
        List<String> turns = new ArrayList<>();
        installTurn(player, turns, () -> null);
        new SimulateBattleImpl().simulate(new Army(List.of(player)), new Army(List.of(fallen)));
        check(turns.isEmpty(), "A battle against an army with no living units takes no turns");
    }

    private static void delegatesDamageToGamePrograms() throws Exception {
        Unit player = template("Archer", 10, 6, 20);
        Army playerArmy = new Army(List.of(player));
        Army computerArmy = new GeneratePresetImpl().generate(List.of(template("Archer", 10, 4, 20)), 20);
        Unit computer = computerArmy.getUnits().get(0);
        GameSpeedUtil speed = new GameSpeedUtil(0);
        player.setProgram(new UserArcherProgram(player, playerArmy, computerArmy, speed));
        computer.setProgram(new ComputerArcherProgram(computer, computerArmy, playerArmy, speed));
        List<Unit> attackers = new ArrayList<>();

        simulator((attacker, target) -> attackers.add(attacker)).simulate(playerArmy, computerArmy);

        check(attackers.equals(List.of(player, computer, player)) && player.getHealth() == 6 && !computer.isAlive(),
                "Real game programs apply damage and declare casualties");
    }

    private static void retriesMeleeWhenAReachableTargetExists() throws InterruptedException {
        Unit knight = template("Knight", 10, 5, 50);
        knight.setxCoordinate(26);
        Unit computer = template("Archer", 5, 2, 20);
        Army playerArmy = new Army(List.of(knight));
        Army computerArmy = new Army(List.of(computer));
        var pathFinder = new UnitTargetPathFinderImpl();
        List<Unit> selectedTargets = new ArrayList<>();
        List<String> computerTurns = new ArrayList<>();
        knight.setProgram(new UserKnightProgram(knight, playerArmy, computerArmy, new GameSpeedUtil(0),
                new SuitableForAttackUnitsFinderImpl(), (attacker, target, units) -> {
                    selectedTargets.add(target);
                    return selectedTargets.size() == 1 ? List.of() : pathFinder.getTargetPath(attacker, target, units);
                }));
        installTurn(computer, computerTurns, () -> null);

        new SimulateBattleImpl().simulate(playerArmy, computerArmy);

        check(selectedTargets.equals(List.of(computer, computer)) && computerTurns.size() == 1 && !computer.isAlive(),
                "A failed melee attempt is retried when the battlefield has a reachable target");
    }

    private static void stopsWhenOneSideHasNoLegalTarget() throws InterruptedException {
        Unit player = template("Knight", 30, 30, 50);
        player.setxCoordinate(23);
        Unit computer = template("Knight", 30, 30, 50);
        computer.setxCoordinate(2);
        Army players = new Army(List.of(player));
        Army computers = new Army(List.of(computer));
        var targetFinder = new SuitableForAttackUnitsFinderImpl();
        var pathFinder = new UnitTargetPathFinderImpl();
        var speed = new GameSpeedUtil(0);
        player.setProgram(new UserKnightProgram(player, players, computers, speed, targetFinder, pathFinder));
        computer.setProgram(new ComputerKnightProgram(computer, computers, players, speed, targetFinder, pathFinder));

        new SimulateBattleImpl().simulate(players, computers);

        check(player.getHealth() == 30 && computer.getHealth() == 30,
                "The battle ends when one side has no unit with a legal turn");
    }

    private static void stopsWhenLastReachableTargetFalls() throws InterruptedException {
        Unit player = template("Knight", 30, 5, 50);
        player.setxCoordinate(24);
        Unit front = template("Knight", 5, 5, 50);
        front.setxCoordinate(2);
        Unit other = template("Knight", 30, 5, 50);
        other.setxCoordinate(3);
        other.setyCoordinate(1);
        Army players = new Army(List.of(player));
        Army computers = new Army(List.of(front, other));
        var targetFinder = new SuitableForAttackUnitsFinderImpl();
        var pathFinder = new UnitTargetPathFinderImpl();
        var speed = new GameSpeedUtil(0);
        player.setProgram(new UserKnightProgram(player, players, computers, speed, targetFinder, pathFinder));
        front.setProgram(new ComputerKnightProgram(front, computers, players, speed, targetFinder, pathFinder));
        other.setProgram(new ComputerKnightProgram(other, computers, players, speed, targetFinder, pathFinder));

        new SimulateBattleImpl().simulate(players, computers);

        check(!front.isAlive() && other.isAlive() && player.getHealth() == 30,
                "Once the last reachable target falls, the battle ends before the counterattack");
    }

    private static Unit template(String type, int health, int attack, int cost) {
        return new Unit(type, type, health, attack, cost, "Ranged combat", new HashMap<>(), new HashMap<>(), 0, 0);
    }

    private static void installTurn(Unit unit, List<String> turns, Supplier<Unit> attack) {
        unit.setProgram(new Program(unit, null, null, null) {
            @Override
            public Unit attack() {
                turns.add(unit.getName());
                return attack.get();
            }
        });
    }

    private static Unit strike(Unit attacker, Unit defender) {
        defender.setHealth(defender.getHealth() - attacker.getBaseAttack());
        defender.setAlive(defender.getHealth() > 0);
        return defender;
    }

    private static SimulateBattleImpl simulator(PrintBattleLog logger) throws ReflectiveOperationException {
        SimulateBattleImpl simulator = new SimulateBattleImpl();
        Field field = SimulateBattleImpl.class.getDeclaredField("printBattleLog");
        field.setAccessible(true);
        field.set(simulator, logger);
        return simulator;
    }

    private static void check(boolean condition, String details) {
        if (!condition) {
            throw new AssertionError(details);
        }
    }
}
