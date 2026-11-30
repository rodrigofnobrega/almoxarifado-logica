package almoxarifado.service;

import almoxarifado.model.ItemEntity;
import almoxarifado.model.RecordEntity;
import almoxarifado.model.RecordOperationEnum;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Curva ABC pelo valor consumido (quantidade consumida × custo unitário atual). */
public final class AbcCurve {
    public static final int LIMIT_A_PERCENT = 80;
    public static final int LIMIT_B_PERCENT = 95;

    public record Row(ItemEntity item, long consumedValueCents, char curveClass) {
    }

    private AbcCurve() {
    }

    /**
     * Requer values em ordem decrescente, sem negativos, e total * 100 cabendo em long.
     * Item i é A se o acumulado ANTES dele for < 80% do total, B se < 95%, senão C.
     * Garante: resultado só piora (A..A B..B C..C) e, com total > 0, o primeiro é A.
     */
    public static char[] classify(long[] values) {
        long total = 0;
        for (int i = 0; i < values.length; i++) {
            total += values[i];
        }

        char[] classes = new char[values.length];
        long accumulated = 0;
        for (int i = 0; i < values.length; i++) {
            // Sem divisão: acumulado/total < 80% <=> acumulado * 100 < 80 * total.
            if (accumulated * 100 < LIMIT_A_PERCENT * total) {
                classes[i] = 'A';
            } else if (accumulated * 100 < LIMIT_B_PERCENT * total) {
                classes[i] = 'B';
            } else {
                classes[i] = 'C';
            }
            accumulated += values[i];
        }
        return classes;
    }

    /** Todos os itens, do maior valor consumido para o menor; sem consumo = C. */
    public static List<Row> report(List<ItemEntity> items, List<RecordEntity> records) {
        Map<Long, Long> consumedById = new HashMap<>();
        for (RecordEntity record : records) {
            if (record.getOperation() == RecordOperationEnum.CONSUMO) {
                consumedById.merge(record.getItem().getId(), (long) record.getQuantity(), Long::sum);
            }
        }

        List<ItemEntity> sorted = new ArrayList<>(items);
        sorted.sort((a, b) -> Long.compare(value(b, consumedById), value(a, consumedById)));

        long[] values = new long[sorted.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = value(sorted.get(i), consumedById);
        }
        char[] classes = classify(values);

        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < values.length; i++) {
            rows.add(new Row(sorted.get(i), values[i], classes[i]));
        }
        return rows;
    }

    private static long value(ItemEntity item, Map<Long, Long> consumedById) {
        return Math.multiplyExact(consumedById.getOrDefault(item.getId(), 0L), item.getUnitCostCents());
    }
}
