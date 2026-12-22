package dev.linkersee.lib;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;

/**
 * Appends our post effects to the vanilla list. Post chain uniforms are fixed at load time,
 * so strength is picked from pre-built levels.
 */
public final class PostEffects {
    private static final int LEVELS = 16;
    private static final Identifier[] GRADE = levels("grade");
    private static final Identifier[] RED = levels("red");
    private static final Identifier[] FOCUS = levels("focus");

    private static List<Identifier> source;
    private static List<Identifier> combined;
    private static int key;

    public static List<Identifier> append(List<Identifier> vanilla) {
        int grade = level(Channel.DESATURATION);
        int focus = level(Channel.FOCUS);
        int red = level(Channel.REDNESS);
        if (grade == 0 && focus == 0 && red == 0) return vanilla;

        int next = (grade * (LEVELS + 1) + red) * (LEVELS + 1) + focus;
        if (next != key || !vanilla.equals(source)) {
            key = next;
            source = List.copyOf(vanilla);
            combined = new ArrayList<>(vanilla);
            if (grade > 0) combined.add(GRADE[grade - 1]);
            if (red > 0) combined.add(RED[red - 1]);
            if (focus > 0) combined.add(FOCUS[focus - 1]);
        }
        return combined;
    }

    private static int level(Channel channel) {
        return Math.round(Linkerseelib.mixer().value(channel) * LEVELS);
    }

    private static Identifier[] levels(String name) {
        Identifier[] ids = new Identifier[LEVELS];
        for (int i = 0; i < LEVELS; i++) {
            ids[i] = Identifier.fromNamespaceAndPath("linkerseelib", name + "_" + (i + 1));
        }
        return ids;
    }
}
