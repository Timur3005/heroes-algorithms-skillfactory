package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.GeneratePreset;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GeneratePresetImpl implements GeneratePreset {
    private static final int MAX_UNITS_PER_TYPE = 11;
    private static final int STARTING_COLUMNS = 3;
    private static final int BATTLEFIELD_ROWS = 21;

    @Override
    public Army generate(List<Unit> unitList, int maxPoints) {
        Army army = new Army();
        if (maxPoints <= 0) {
            return army;
        }

        List<Unit> templates = new ArrayList<>(unitList);
        for (Unit template : templates) {
            if (template.getCost() <= 0) {
                throw new IllegalArgumentException("Unit cost must be positive: " + template.getUnitType());
            }
        }
        templates.sort(GeneratePresetImpl::compareEfficiency);

        List<Unit> units = army.getUnits();
        Map<String, Integer> countsByType = new HashMap<>();
        int remainingPoints = maxPoints;
        for (Unit template : templates) {
            String type = template.getUnitType();
            int previousCount = countsByType.getOrDefault(type, 0);
            int availableCells = STARTING_COLUMNS * BATTLEFIELD_ROWS - units.size();
            int count = Math.min(MAX_UNITS_PER_TYPE - previousCount, remainingPoints / template.getCost());
            count = Math.min(count, availableCells);

            for (int i = 1; i <= count; i++) {
                int cell = units.size();
                units.add(new Unit(type + " " + (previousCount + i), type, template.getHealth(),
                        template.getBaseAttack(), template.getCost(), template.getAttackType(),
                        copyBonuses(template.getAttackBonuses()), copyBonuses(template.getDefenceBonuses()),
                        cell / BATTLEFIELD_ROWS, cell % BATTLEFIELD_ROWS));
            }
            countsByType.put(type, previousCount + count);
            remainingPoints -= count * template.getCost();
            if (remainingPoints == 0 || count == availableCells) {
                break;
            }
        }
        // The game binds computer programs after selecting both armies.
        army.setPoints(maxPoints - remainingPoints);
        return army;
    }

    private static int compareEfficiency(Unit first, Unit second) {
        int attackOrder = Long.compare((long) second.getBaseAttack() * first.getCost(),
                (long) first.getBaseAttack() * second.getCost());
        if (attackOrder != 0) {
            return attackOrder;
        }
        return Long.compare((long) second.getHealth() * first.getCost(),
                (long) first.getHealth() * second.getCost());
    }

    private static Map<String, Double> copyBonuses(Map<String, Double> bonuses) {
        return bonuses == null ? null : new HashMap<>(bonuses);
    }
}
