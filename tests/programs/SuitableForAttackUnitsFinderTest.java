package programs;

import com.battle.heroes.army.Unit;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class SuitableForAttackUnitsFinderTest {
    private static final SuitableForAttackUnitsFinderImpl FINDER = new SuitableForAttackUnitsFinderImpl();

    public static void main(String[] args) {
        Unit leftBack = unit(0, 3);
        Unit leftFront = unit(2, 3);
        Unit leftAlone = unit(0, 9);
        List<List<Unit>> leftColumns = List.of(List.of(leftFront), List.of(), List.of(leftBack, leftAlone));
        check(List.of(leftFront, leftAlone), FINDER.getSuitableUnits(leftColumns, true), "Left side");

        Unit rightBack = unit(26, 3);
        Unit rightFront = unit(24, 3);
        Unit rightAlone = unit(26, 20);
        List<List<Unit>> rightColumns = List.of(List.of(rightBack, rightAlone), List.of(rightFront));
        check(List.of(rightFront, rightAlone), FINDER.getSuitableUnits(rightColumns, false), "Right side");

        rightFront.setAlive(false);
        check(List.of(rightBack, rightAlone), FINDER.getSuitableUnits(rightColumns, false), "Fallen blocker");
        check(List.of(), FINDER.getSuitableUnits(List.of(List.of(rightFront), List.of()), false), "No living units");
        check(List.of(), FINDER.getSuitableUnits(List.of(), true), "No columns");

        List<Unit> mutableTargets = FINDER.getSuitableUnits(leftColumns, true);
        Collections.shuffle(mutableTargets, new Random(7));
        check(List.of(leftFront, leftAlone), FINDER.getSuitableUnits(leftColumns, true), "Independent result");
        System.out.println("Target selection checks passed");
    }

    private static void check(List<Unit> expected, List<Unit> actual, String scenario) {
        if (!expected.equals(actual)) {
            throw new AssertionError(scenario + ": expected " + expected + ", got " + actual);
        }
    }

    private static Unit unit(int x, int y) {
        return new Unit("unit-" + x + '-' + y, "Swordsman", 10, 4, 5, "melee", Map.of(), Map.of(), x, y);
    }
}
