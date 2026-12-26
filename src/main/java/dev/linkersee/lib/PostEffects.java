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
    // Applied in this order: color first, blur last.
    private static final Channel[] CHANNELS = {
            Channel.DESATURATION, Channel.REDNESS, Channel.PULSE, Channel.NOISE, Channel.VHS, Channel.WARP, Channel.FOCUS};
    private static final Identifier[][] IDS = {
            levels("grade"), levels("red"), levels("pulse"), levels("noise"), levels("vhs"), levels("warp"), levels("focus")};

    private static List<Identifier> source;
    private static List<Identifier> combined;
    private static long key;
    private static List<Identifier> ungraded;
    private static List<Identifier> graded;

    private static final Identifier FILM = Identifier.fromNamespaceAndPath("linkerseelib", "film");

    public static List<Identifier> append(List<Identifier> vanilla) {
        List<Identifier> effects = channels(vanilla);
        if (!Cinematic.playing()) return effects;
        if (graded == null || !effects.equals(ungraded)) {
            ungraded = List.copyOf(effects);
            graded = new ArrayList<>(effects);
            graded.add(FILM);
        }
        return graded;
    }

    private static List<Identifier> channels(List<Identifier> vanilla) {
        long next = 0;
        for (Channel channel : CHANNELS) next = next * (LEVELS + 1) + level(channel);
        if (next == 0) return vanilla;

        if (next != key || !vanilla.equals(source)) {
            key = next;
            source = List.copyOf(vanilla);
            combined = new ArrayList<>(vanilla);
            for (int i = 0; i < CHANNELS.length; i++) {
                int level = level(CHANNELS[i]);
                if (level > 0) combined.add(IDS[i][level - 1]);
            }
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
