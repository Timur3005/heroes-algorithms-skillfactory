package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.Program;
import com.battle.heroes.army.programs.SimulateBattle;
import com.battle.heroes.army.programs.computer.ComputerKnightProgram;
import com.battle.heroes.army.programs.computer.ComputerPikemanProgram;
import com.battle.heroes.army.programs.computer.ComputerSwordsmanProgram;
import com.battle.heroes.army.programs.user.UserKnightProgram;
import com.battle.heroes.army.programs.user.UserPikemanProgram;
import com.battle.heroes.army.programs.user.UserSwordsmanProgram;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

public class SimulateBattleImpl implements SimulateBattle {
    private static final Comparator<Unit> ATTACK_ORDER = Comparator.comparingInt(Unit::getBaseAttack).reversed();
    private static final Set<Class<? extends Program>> PLAYER_MELEE_PROGRAMS =
            Set.of(UserKnightProgram.class, UserPikemanProgram.class, UserSwordsmanProgram.class);
    private static final Set<Class<? extends Program>> COMPUTER_MELEE_PROGRAMS =
            Set.of(ComputerKnightProgram.class, ComputerPikemanProgram.class, ComputerSwordsmanProgram.class);

    private final SuitableForAttackUnitsFinderImpl suitableUnitsFinder = new SuitableForAttackUnitsFinderImpl();
    private final UnitTargetPathFinderImpl pathFinder = new UnitTargetPathFinderImpl();

    // The game injects this field by name.
    private PrintBattleLog printBattleLog;

    @Override
    public void simulate(Army playerArmy, Army computerArmy) throws InterruptedException {
        List<Unit> playerUnits = new ArrayList<>(playerArmy.getUnits());
        List<Unit> computerUnits = new ArrayList<>(computerArmy.getUnits());
        playerUnits.removeIf(unit -> !unit.isAlive());
        computerUnits.removeIf(unit -> !unit.isAlive());

        while (!playerUnits.isEmpty() && !computerUnits.isEmpty()) {
            List<Unit> battlefield = new ArrayList<>(playerUnits);
            battlefield.addAll(computerUnits);
            boolean playerMeleeCanMove = hasReachableMeleeTarget(playerUnits, computerUnits, battlefield, true);
            boolean computerMeleeCanMove = hasReachableMeleeTarget(computerUnits, playerUnits, battlefield, false);
            if ((!playerMeleeCanMove && allKnownMelee(playerUnits, PLAYER_MELEE_PROGRAMS))
                    || (!computerMeleeCanMove && allKnownMelee(computerUnits, COMPUTER_MELEE_PROGRAMS))) {
                return;
            }

            playerUnits.sort(ATTACK_ORDER);
            computerUnits.sort(ATTACK_ORDER);
            List<UnitState> playerState = captureState(playerUnits);
            List<UnitState> computerState = captureState(computerUnits);
            int remainingPlayers = playerUnits.size();
            int remainingComputers = computerUnits.size();
            Iterator<Unit> players = playerUnits.iterator();
            Iterator<Unit> computers = computerUnits.iterator();

            while (players.hasNext() || computers.hasNext()) {
                if (takeTurn(players) && (--remainingComputers == 0 || anySideBlocked(playerUnits, computerUnits))) {
                    return;
                }
                if (takeTurn(computers) && (--remainingPlayers == 0 || anySideBlocked(playerUnits, computerUnits))) {
                    return;
                }
            }

            playerUnits.removeIf(unit -> !unit.isAlive());
            computerUnits.removeIf(unit -> !unit.isAlive());
            // A randomly selected blocked target does not make a reachable attack impossible.
            if (playerState.equals(captureState(playerUnits)) && computerState.equals(captureState(computerUnits))
                    && !playerMeleeCanMove && !computerMeleeCanMove) {
                return;
            }
        }
    }

    private boolean takeTurn(Iterator<Unit> turns) throws InterruptedException {
        while (turns.hasNext()) {
            Unit attacker = turns.next();
            if (!attacker.isAlive()) {
                continue;
            }
            Unit target = attacker.getProgram().attack();
            if (printBattleLog != null) {
                printBattleLog.printBattleLog(attacker, target);
            }
            // Some melee programs return the attacker when they cannot reach a target.
            return target != null && target != attacker && !target.isAlive();
        }
        return false;
    }

    private static boolean allKnownMelee(List<Unit> units, Set<Class<? extends Program>> meleePrograms) {
        return units.stream().allMatch(unit -> meleePrograms.contains(unit.getProgram().getClass()));
    }

    private boolean anySideBlocked(List<Unit> playerUnits, List<Unit> computerUnits) {
        List<Unit> players = playerUnits.stream().filter(Unit::isAlive).toList();
        List<Unit> computers = computerUnits.stream().filter(Unit::isAlive).toList();
        List<Unit> battlefield = new ArrayList<>(players);
        battlefield.addAll(computers);
        return (allKnownMelee(players, PLAYER_MELEE_PROGRAMS)
                && !hasReachableMeleeTarget(players, computers, battlefield, true))
                || (allKnownMelee(computers, COMPUTER_MELEE_PROGRAMS)
                && !hasReachableMeleeTarget(computers, players, battlefield, false));
    }

    private boolean hasReachableMeleeTarget(List<Unit> attackers, List<Unit> defenders,
                                            List<Unit> battlefield, boolean leftArmyTarget) {
        Set<Class<? extends Program>> meleePrograms = leftArmyTarget ? PLAYER_MELEE_PROGRAMS : COMPUTER_MELEE_PROGRAMS;
        List<Unit> meleeAttackers = attackers.stream()
                .filter(unit -> unit.getBaseAttack() > 0 && meleePrograms.contains(unit.getProgram().getClass()))
                .toList();
        if (meleeAttackers.isEmpty()) {
            return false;
        }

        int firstColumn = leftArmyTarget ? 0 : 24;
        List<List<Unit>> defendersByColumn = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (Unit defender : defenders) {
            int column = defender.getxCoordinate() - firstColumn;
            if (column >= 0 && column < defendersByColumn.size()) {
                defendersByColumn.get(column).add(defender);
            }
        }
        List<Unit> targets = suitableUnitsFinder.getSuitableUnits(defendersByColumn, leftArmyTarget);
        return pathFinder.canReachAny(meleeAttackers, targets, battlefield);
    }

    private static List<UnitState> captureState(List<Unit> units) {
        return units.stream()
                .map(unit -> new UnitState(unit.getHealth(), unit.getxCoordinate(), unit.getyCoordinate()))
                .toList();
    }

    private record UnitState(int health, int x, int y) {
    }
}
