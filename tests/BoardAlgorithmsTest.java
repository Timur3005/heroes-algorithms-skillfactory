package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class BoardAlgorithmsTest {
    public static void main(String[] args) {
        findsExposedUnitsOnEitherSide();
        allowsDiagonalStepsAcrossCorpses();
        findsShortestDetour();
        handlesUnreachableAndCoincidentEndpoints();
        detectsAnyReachableTarget();
        System.out.println("BoardAlgorithmsTest passed");
    }

    private static void findsExposedUnitsOnEitherSide() {
        SuitableForAttackUnitsFinderImpl finder = new SuitableForAttackUnitsFinderImpl();

        Unit leftBack = unit(0, 7);
        Unit leftGap = unit(0, 8);
        Unit leftFront = unit(1, 7);
        Unit corpse = unit(1, 8);
        corpse.setAlive(false);
        List<List<Unit>> leftRows = List.of(List.of(leftBack, leftGap), List.of(leftFront, corpse), List.of());
        check(finder.getSuitableUnits(leftRows, true).equals(List.of(leftGap, leftFront)),
                "Left targets are shielded by live units at x + 1 and the same y");

        Unit rightFront = unit(24, 10);
        Unit rightBack = unit(25, 10);
        Unit rightGap = unit(25, 9);
        List<List<Unit>> rightRows = List.of(List.of(rightFront), List.of(rightBack, rightGap), List.of());
        check(finder.getSuitableUnits(rightRows, false).equals(List.of(rightFront, rightGap)),
                "Right targets are shielded by live units at x - 1 and the same y");
        check(finder.getSuitableUnits(List.of(List.of(corpse)), true).isEmpty(),
                "A dead army has no suitable targets");
    }

    private static void allowsDiagonalStepsAcrossCorpses() {
        Unit start = unit(0, 0);
        Unit target = unit(2, 2);
        Unit corpse = unit(1, 1);
        corpse.setAlive(false);
        List<Edge> path = new UnitTargetPathFinderImpl().getTargetPath(start, target,
                List.of(start, target, unit(1, 0), unit(0, 1), corpse));

        check(path.size() == 3, "Two diagonal steps reach the target");
        checkPosition(path.get(0), 0, 0);
        checkPosition(path.get(1), 1, 1);
        checkPosition(path.get(2), 2, 2);
    }

    private static void findsShortestDetour() {
        Unit start = unit(0, 0);
        Unit target = unit(2, 0);
        List<Edge> path = new UnitTargetPathFinderImpl().getTargetPath(start, target,
                List.of(unit(1, 0), unit(1, 1), unit(1, 2)));

        check(path.size() == 7, "The wall forces three steps away and three back");
        checkPosition(path.get(0), 0, 0);
        checkPosition(path.get(3), 1, 3);
        checkPosition(path.get(6), 2, 0);
        for (int i = 1; i < path.size(); i++) {
            Edge previous = path.get(i - 1);
            Edge current = path.get(i);
            int dx = Math.abs(previous.getX() - current.getX());
            int dy = Math.abs(previous.getY() - current.getY());
            check(Math.max(dx, dy) == 1, "Each step moves to an adjacent cell");
            check(current.getX() != 1 || current.getY() >= 3, "The path avoids the living wall");
        }
    }

    private static void handlesUnreachableAndCoincidentEndpoints() {
        UnitTargetPathFinderImpl finder = new UnitTargetPathFinderImpl();
        Unit start = unit(26, 20);
        List<Unit> blockade = List.of(unit(25, 19), unit(25, 20), unit(26, 19));
        check(finder.getTargetPath(start, unit(24, 18), blockade).isEmpty(),
                "Three live neighbors seal the corner of the field");
        List<Edge> path = finder.getTargetPath(start, start, blockade);
        check(path.size() == 1, "A zero-step path contains its only cell");
        checkPosition(path.get(0), 26, 20);
    }

    private static void detectsAnyReachableTarget() {
        UnitTargetPathFinderImpl finder = new UnitTargetPathFinderImpl();
        Unit attacker = unit(26, 20);
        Unit sealedTarget = unit(0, 0);
        Unit openTarget = unit(24, 18);
        List<Unit> attackers = List.of(attacker);
        List<Unit> targets = List.of(sealedTarget, openTarget);
        List<Unit> units = new ArrayList<>(List.of(attacker, sealedTarget, openTarget,
                unit(0, 1), unit(1, 0), unit(1, 1)));

        check(finder.getTargetPath(attacker, sealedTarget, units).isEmpty(),
                "A local blockade seals the first target");
        check(finder.canReachAny(attackers, targets, units), "A different target is reachable");

        units.addAll(List.of(unit(25, 19), unit(25, 20), unit(26, 19)));
        check(!finder.canReachAny(attackers, targets, units), "No target is within reach of the sealed attacker");
    }

    private static Unit unit(int x, int y) {
        return new Unit("unit-" + x + "-" + y, "swordsman", 10, 2, 1, "melee", Map.of(), Map.of(), x, y);
    }

    private static void checkPosition(Edge cell, int x, int y) {
        check(cell.getX() == x && cell.getY() == y, "Expected cell (" + x + ", " + y + ")");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
