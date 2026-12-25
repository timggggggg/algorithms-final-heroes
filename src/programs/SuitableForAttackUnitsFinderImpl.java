package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.SuitableForAttackUnitsFinder;

import java.util.ArrayList;
import java.util.List;

public class SuitableForAttackUnitsFinderImpl implements SuitableForAttackUnitsFinder {
    private static final int FIELD_HEIGHT = 21;

    @Override
    public List<Unit> getSuitableUnits(List<List<Unit>> unitsByRow, boolean isLeftArmyTarget) {
        Unit[] frontByY = new Unit[FIELD_HEIGHT];
        for (List<Unit> column : unitsByRow) {
            for (Unit unit : column) {
                int y = unit.getyCoordinate();
                if (!unit.isAlive() || y < 0 || y >= FIELD_HEIGHT) {
                    continue;
                }

                Unit front = frontByY[y];
                if (front == null || closerToAttackers(unit, front, isLeftArmyTarget)) {
                    frontByY[y] = unit;
                }
            }
        }

        List<Unit> targets = new ArrayList<>();
        for (Unit unit : frontByY) {
            if (unit != null) {
                targets.add(unit);
            }
        }
        return targets;
    }

    private boolean closerToAttackers(Unit candidate, Unit front, boolean isLeftArmyTarget) {
        return isLeftArmyTarget
                ? candidate.getxCoordinate() > front.getxCoordinate()
                : candidate.getxCoordinate() < front.getxCoordinate();
    }
}
