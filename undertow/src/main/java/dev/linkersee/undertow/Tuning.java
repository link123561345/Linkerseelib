package dev.linkersee.undertow;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.LoggerFactory;

/** Thresholds are signal values (0..1) where an effect starts and where it peaks. */
final class Tuning {
    float hungerStart = 0.3f;
    float hungerFull = 0.85f;
    float tremorStart = 0.65f;
    float airStart = 0.35f;
    float airNarrowing = 0.2f;
    float wardenFlicker = 1f;
    float caveFlicker = 0.6f;

    static Tuning load(Path file) {
        var gson = new GsonBuilder().setPrettyPrinting().create();
        try {
            if (Files.exists(file)) {
                Tuning loaded = gson.fromJson(Files.readString(file), Tuning.class);
                if (loaded != null) return loaded;
            }
            Tuning defaults = new Tuning();
            Files.writeString(file, gson.toJson(defaults));
            return defaults;
        } catch (IOException | JsonParseException e) {
            LoggerFactory.getLogger("undertow").warn("Using default tuning", e);
            return new Tuning();
        }
    }
}
