package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class GeneratePresetTest {
    private static final GeneratePresetImpl GENERATOR = new GeneratePresetImpl();

    public static void main(String[] args) {
        spendsRemainderOnCheaperType();
        prefersHealthForEqualAttackEfficiency();
        comparesLargeRatiosWithoutOverflow();
        respectsLimitAcrossTemplatesOfSameType();
        fillsOnlyDeploymentCells();
        leavesAislesForMeleeUnits();
        copiesStatsIntoIndependentLivingUnits();
        handlesEmptyAndUnaffordablePresets();
        System.out.println("GeneratePresetTest passed");
    }

    private static void spendsRemainderOnCheaperType() {
        Unit swordsman = template("swordsman", 200, 30, 30);
        Unit archer = template("archer", 20, 12, 10);
        Unit pikeman = template("pikeman", 15, 5, 5);
        Army army = GENERATOR.generate(List.of(swordsman, pikeman, archer), 55);

        List<String> types = army.getUnits().stream().map(Unit::getUnitType).toList();
        require(types.equals(List.of("archer", "archer", "archer", "archer", "archer", "pikeman")),
                "Attack per point must take priority, and affordable types may use leftover points");
        require(army.getPoints() == 55, "Army points must equal the actual cost");
    }

    private static void prefersHealthForEqualAttackEfficiency() {
        Unit lowerHealthRatio = template("archer", 6, 8, 4);
        Unit higherHealthRatio = template("knight", 12, 12, 6);
        Army army = GENERATOR.generate(List.of(lowerHealthRatio, higherHealthRatio), 6);

        require(army.getUnits().size() == 1 && army.getUnits().get(0).getUnitType().equals("knight"),
                "Health per point must decide an equal attack-per-point ranking");
    }

    private static void comparesLargeRatiosWithoutOverflow() {
        Unit cheaper = template("archer", 50, 1_000_000_000, 900_000_000);
        Unit better = template("knight", 50, 2_000_000_000, 1_700_000_000);
        Army army = GENERATOR.generate(List.of(cheaper, better), Integer.MAX_VALUE);

        require(army.getUnits().size() == 1 && army.getUnits().get(0).getUnitType().equals("knight"),
                "Cross-product comparison must not overflow int");
        require(army.getPoints() == 1_700_000_000, "Large cost must be tracked exactly");
    }

    private static void respectsLimitAcrossTemplatesOfSameType() {
        Unit bestArcher = template("archer", 20, 15, 10);
        Unit anotherArcher = template("archer", 10, 10, 10);
        Unit knight = template("knight", 30, 4, 20);
        Army army = GENERATOR.generate(List.of(anotherArcher, knight, bestArcher), 1_500);

        long archers = army.getUnits().stream().filter(unit -> unit.getUnitType().equals("archer")).count();
        require(archers == 11 && army.getUnits().size() == 22, "At most eleven recruits of each type");
        require(army.getPoints() == 330, "The army can leave unused points once type limits are reached");
    }

    private static void fillsOnlyDeploymentCells() {
        List<Unit> templates = new ArrayList<>();
        for (int type = 0; type < 8; type++) {
            templates.add(template("type" + type, 20, 15, 1));
        }
        Army army = GENERATOR.generate(templates, 1_500);
        Set<Integer> cells = new HashSet<>();
        for (Unit unit : army.getUnits()) {
            int x = unit.getxCoordinate();
            int y = unit.getyCoordinate();
            require(x >= 0 && x < 3 && y >= 0 && y < 21, "Recruits must start in the computer's zone");
            require(cells.add(x * 21 + y), "Recruits must occupy distinct cells");
        }
        require(cells.size() == 63 && army.getPoints() == 63, "The board has only 63 deployment cells");
    }

    private static void copiesStatsIntoIndependentLivingUnits() {
        Unit template = template("archer", 33, 22, 7);
        Army army = GENERATOR.generate(List.of(template), 14);
        Unit first = army.getUnits().get(0);
        Unit second = army.getUnits().get(1);

        require(first != template && first != second && second != template, "Units must have distinct identities");
        require(!first.getName().equals(second.getName()), "Recruits need distinct names");
        require(first.isAlive() && first.getHealth() == 33 && first.getBaseAttack() == 22 && first.getCost() == 7,
                "Recruits must start alive with their template stats");
        require(first.getAttackType().equals(template.getAttackType())
                        && first.getAttackBonuses().equals(template.getAttackBonuses())
                        && first.getDefenceBonuses().equals(template.getDefenceBonuses()),
                "Recruit attack and defence attributes must match the template");
        first.getAttackBonuses().put("knight", 9.0);
        require(!second.getAttackBonuses().containsKey("knight")
                        && !template.getAttackBonuses().containsKey("knight"),
                "Changing one recruit's bonuses must not change its template or another recruit");
    }

    private static void leavesAislesForMeleeUnits() {
        List<Unit> templates = List.of(template("archer", 20, 3, 1), template("knight", 50, 8, 1),
                template("pikeman", 30, 5, 1), template("swordsman", 30, 6, 1));
        Army army = GENERATOR.generate(templates, 42);
        require(army.getUnits().size() == 42, "Aisles must not reduce the affordable army size");
        require(army.getUnits().stream().noneMatch(unit -> unit.getyCoordinate() % 3 == 1),
                "A melee unit should be able to reach a clear row in one step");
    }

    private static void handlesEmptyAndUnaffordablePresets() {
        require(GENERATOR.generate(List.of(), 1_500).getUnits().isEmpty(), "No templates means no army");
        Unit unit = template("knight", 30, 10, 10);
        Army army = GENERATOR.generate(List.of(unit), 9);
        require(army.getUnits().isEmpty() && army.getPoints() == 0, "An unaffordable recruit must be skipped");
        require(GENERATOR.generate(List.of(unit), 0).getUnits().isEmpty(), "Zero budget means no paid units");
    }

    private static Unit template(String type, int health, int attack, int cost) {
        return new Unit(type, type, health, attack, cost, "test", Map.of("archer", 1.2),
                Map.of("swordsman", 0.8), 0, 0);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
