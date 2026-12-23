package dev.linkersee.undertow;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.LoggerFactory;

/** Thresholds are signal values (0..1) where an effect starts and where it peaks. */
final class Tuning {
    private static final int VERSION = 3;
    // Zero when absent from the file, which marks it as written by an older release.
    int version;
    float hungerStart = 0.3f;
    float hungerFull = 0.85f;
    float tremorStart = 0.65f;
    float airStart = 0.2f;
    float airNarrowing = 0.1f;
    float wardenFlicker = 1f;
    float caveFlicker = 0.6f;
    float injuryStart = 0.6f;
    float injuryFull = 0.85f;
    float lowHealthVolume = 0.25f;
    float blastVolume = 0.5f;
    float hitVolume = 0.6f;
    float chokeVolume = 0.3f;
    float drowningMuffle = 0.7f;
    float beatStrength = 0.6f;
    float tapeStrength = 0.75f;

    static Tuning load(Path file) {
        var gson = new GsonBuilder().setPrettyPrinting().create();
        try {
            if (Files.exists(file)) {
                Tuning loaded = gson.fromJson(Files.readString(file), Tuning.class);
                if (loaded != null && loaded.version == VERSION) return loaded;
            }
            Tuning defaults = new Tuning();
            defaults.version = VERSION;
            Files.writeString(file, gson.toJson(defaults));
            return defaults;
        } catch (IOException | JsonParseException e) {
            LoggerFactory.getLogger("undertow").warn("Using default tuning", e);
            return new Tuning();
        }
    }
}
