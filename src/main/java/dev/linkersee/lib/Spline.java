package dev.linkersee.lib;

import net.minecraft.world.phys.Vec3;

/** A smooth curve through timed points that starts and ends at rest. */
public final class Spline {
    private Spline() {
    }

    public static Vec3 at(float[] times, Vec3[] points, float time) {
        int last = points.length - 1;
        if (last == 0 || time <= times[0]) return points[0];
        if (time >= times[last]) return points[last];
        int i = 0;
        while (time > times[i + 1]) i++;
        float span = times[i + 1] - times[i];
        float t = (time - times[i]) / span;
        float t2 = t * t;
        float t3 = t2 * t;
        return points[i].scale(2 * t3 - 3 * t2 + 1)
                .add(slope(times, points, i).scale((t3 - 2 * t2 + t) * span))
                .add(points[i + 1].scale(-2 * t3 + 3 * t2))
                .add(slope(times, points, i + 1).scale((t3 - t2) * span));
    }

    private static Vec3 slope(float[] times, Vec3[] points, int i) {
        if (i == 0 || i == points.length - 1) return Vec3.ZERO;
        return points[i + 1].subtract(points[i - 1]).scale(1 / (times[i + 1] - times[i - 1]));
    }
}
