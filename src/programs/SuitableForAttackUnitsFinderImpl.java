package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.SuitableForAttackUnitsFinder;

import java.util.ArrayList;
import java.util.List;

public class SuitableForAttackUnitsFinderImpl implements SuitableForAttackUnitsFinder {
    private static final int FIELD_HEIGHT = 21;

    @Override
    public List<Unit> getSuitableUnits(List<List<Unit>> unitsByRow, boolean isLeftArmyTarget) {
        boolean[][] occupied = new boolean[unitsByRow.size()][FIELD_HEIGHT];
        int rowIndex = 0;
        for (List<Unit> row : unitsByRow) {
            for (Unit unit : row) {
                if (unit.isAlive()) {
                    occupied[rowIndex][unit.getyCoordinate()] = true;
                }
            }
            rowIndex++;
        }

        // The game supplies rows in ascending x order. An adjacent row shields the same y.
        int towardAttacker = isLeftArmyTarget ? 1 : -1;
        List<Unit> suitableUnits = new ArrayList<>();
        rowIndex = 0;
        for (List<Unit> row : unitsByRow) {
            int adjacentRow = rowIndex + towardAttacker;
            boolean frontRow = adjacentRow < 0 || adjacentRow >= occupied.length;
            for (Unit unit : row) {
                if (unit.isAlive() && (frontRow || !occupied[adjacentRow][unit.getyCoordinate()])) {
                    suitableUnits.add(unit);
                }
            }
            rowIndex++;
        }
        return suitableUnits;
    }
}
