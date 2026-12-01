package li.gerard.sculkdreams.composition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;

public final class GradeTable {
    public static final int MAX_GRADE = 8;
    public static final GradeTable EMPTY = new GradeTable(new AxisValues[MAX_GRADE + 1]);

    public static final Codec<GradeTable> CODEC = GradeLimits.CODEC.listOf().fieldOf("grades").codec()
            .comapFlatMap(GradeTable::fromEntries, GradeTable::entries);

    private final AxisValues[] limitsByGrade;

    private GradeTable(AxisValues[] limitsByGrade) {
        this.limitsByGrade = limitsByGrade;
    }

    public int gradeOf(Composition composition) {
        return gradeOf(composition.rawPpm());
    }

    public int gradeOf(CompositionBuffer buffer) {
        return gradeOf(buffer.rawPpm());
    }

    private int gradeOf(float[] ppm) {
        for (int grade = MAX_GRADE; grade >= 1; grade--) {
            AxisValues limits = limitsByGrade[grade];
            if (limits != null && meets(ppm, limits)) {
                return grade;
            }
        }
        return 0;
    }

    private static boolean meets(float[] ppm, AxisValues limits) {
        for (int index = 0; index < Axis.COUNT; index++) {
            if (ppm[index] > limits.get(index)) {
                return false;
            }
        }
        return true;
    }

    private static DataResult<GradeTable> fromEntries(List<GradeLimits> entries) {
        AxisValues[] limitsByGrade = new AxisValues[MAX_GRADE + 1];
        for (GradeLimits entry : entries) {
            if (limitsByGrade[entry.grade()] != null) {
                return DataResult.error(() -> "Grade " + entry.grade() + " is defined more than once");
            }
            limitsByGrade[entry.grade()] = entry.maxPpm();
        }
        return DataResult.success(new GradeTable(limitsByGrade));
    }

    private List<GradeLimits> entries() {
        List<GradeLimits> entries = new ArrayList<>();
        for (int grade = 1; grade <= MAX_GRADE; grade++) {
            if (limitsByGrade[grade] != null) {
                entries.add(new GradeLimits(grade, limitsByGrade[grade]));
            }
        }
        return entries;
    }

    public record GradeLimits(int grade, AxisValues maxPpm) {
        public static final Codec<GradeLimits> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(1, MAX_GRADE).fieldOf("grade").forGetter(GradeLimits::grade),
                AxisValues.codec(Float.POSITIVE_INFINITY).fieldOf("max_ppm").forGetter(GradeLimits::maxPpm)
        ).apply(instance, GradeLimits::new));
    }
}
