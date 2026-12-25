package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.GeneratePreset;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GeneratePresetImpl implements GeneratePreset {
    private static final int TYPE_LIMIT = 11;
    private static final int DEPLOYMENT_WIDTH = 3;
    private static final int FIELD_HEIGHT = 21;
    private static final int DEPLOYMENT_CAPACITY = DEPLOYMENT_WIDTH * FIELD_HEIGHT;
    private static final int[] DEPLOYMENT_ROWS = deploymentRows();

    private static final Comparator<Unit> EFFICIENCY = (first, second) -> {
        int attackOrder = Long.compare(
                (long) second.getBaseAttack() * first.getCost(),
                (long) first.getBaseAttack() * second.getCost());
        if (attackOrder != 0) {
            return attackOrder;
        }
        return Long.compare(
                (long) second.getHealth() * first.getCost(),
                (long) first.getHealth() * second.getCost());
    };

    @Override
    public Army generate(List<Unit> unitList, int maxPoints) {
        int budget = Math.max(0, maxPoints);
        List<Unit> candidates = new ArrayList<>();
        for (Unit template : unitList) {
            int cost = template.getCost();
            if (cost > 0 && cost <= budget) {
                candidates.add(template);
            }
        }
        candidates.sort(EFFICIENCY);

        List<Unit> units = new ArrayList<>();
        Map<String, Integer> recruitedByType = new HashMap<>();
        int remainingPoints = budget;
        for (Unit template : candidates) {
            int availableCells = DEPLOYMENT_CAPACITY - units.size();
            if (availableCells == 0 || remainingPoints == 0) {
                break;
            }
            String type = template.getUnitType();
            int recruited = recruitedByType.getOrDefault(type, 0);
            int affordable = remainingPoints / template.getCost();
            int quantity = Math.min(Math.min(TYPE_LIMIT - recruited, availableCells), affordable);
            if (quantity == 0) {
                continue;
            }
            for (int copy = 0; copy < quantity; copy++) {
                units.add(recruit(template, recruited + copy + 1));
            }
            recruitedByType.put(type, recruited + quantity);
            remainingPoints -= quantity * template.getCost();
        }

        deploy(units);
        Army army = new Army(units);
        army.setPoints(budget - remainingPoints);
        return army;
    }

    private static Unit recruit(Unit template, int numberOfType) {
        return new Unit(template.getName() + " " + numberOfType, template.getUnitType(),
                template.getHealth(), template.getBaseAttack(), template.getCost(), template.getAttackType(),
                copyBonuses(template.getAttackBonuses()), copyBonuses(template.getDefenceBonuses()), 0, 0);
    }

    private static void deploy(List<Unit> units) {
        int rows = (units.size() + DEPLOYMENT_WIDTH - 1) / DEPLOYMENT_WIDTH;
        for (int position = 0; position < units.size(); position++) {
            Unit unit = units.get(position);
            unit.setxCoordinate(position / rows);
            unit.setyCoordinate(DEPLOYMENT_ROWS[position % rows]);
        }
    }

    private static int[] deploymentRows() {
        int[] rows = new int[FIELD_HEIGHT];
        int nextRow = 0;
        for (boolean fillAisles : new boolean[]{false, true}) {
            for (int step = 0; step < FIELD_HEIGHT; step++) {
                int offset = step % 2 == 0 ? step / 2 : -(step + 1) / 2;
                int y = FIELD_HEIGHT / 2 + offset;
                // Keep every third row clear for melee units, unless the army needs that space.
                if ((y % 3 == 1) == fillAisles) {
                    rows[nextRow++] = y;
                }
            }
        }
        return rows;
    }

    private static Map<String, Double> copyBonuses(Map<String, Double> bonuses) {
        return bonuses == null ? new HashMap<>() : new HashMap<>(bonuses);
    }
}
