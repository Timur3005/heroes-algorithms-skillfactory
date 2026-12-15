package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.SimulateBattle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

public class SimulateBattleImpl implements SimulateBattle {
    private static final Comparator<Unit> ATTACK_ORDER = Comparator.comparingInt(Unit::getBaseAttack).reversed();

    // The game injects this field by name.
    private PrintBattleLog printBattleLog;

    @Override
    public void simulate(Army playerArmy, Army computerArmy) throws InterruptedException {
        List<Unit> playerUnits = new ArrayList<>(playerArmy.getUnits());
        List<Unit> computerUnits = new ArrayList<>(computerArmy.getUnits());
        playerUnits.removeIf(unit -> !unit.isAlive());
        computerUnits.removeIf(unit -> !unit.isAlive());

        while (!playerUnits.isEmpty() && !computerUnits.isEmpty()) {
            playerUnits.sort(ATTACK_ORDER);
            computerUnits.sort(ATTACK_ORDER);
            List<UnitState> playerState = captureState(playerUnits);
            List<UnitState> computerState = captureState(computerUnits);
            int remainingPlayers = playerUnits.size();
            int remainingComputers = computerUnits.size();
            Iterator<Unit> players = playerUnits.iterator();
            Iterator<Unit> computers = computerUnits.iterator();

            while (players.hasNext() || computers.hasNext()) {
                if (takeTurn(players) && --remainingComputers == 0) {
                    return;
                }
                if (takeTurn(computers) && --remainingPlayers == 0) {
                    return;
                }
            }

            playerUnits.removeIf(unit -> !unit.isAlive());
            computerUnits.removeIf(unit -> !unit.isAlive());
            if (playerState.equals(captureState(playerUnits)) && computerState.equals(captureState(computerUnits))) {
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

    private static List<UnitState> captureState(List<Unit> units) {
        return units.stream()
                .map(unit -> new UnitState(unit.getHealth(), unit.getxCoordinate(), unit.getyCoordinate()))
                .toList();
    }

    private record UnitState(int health, int x, int y) {
    }
}
