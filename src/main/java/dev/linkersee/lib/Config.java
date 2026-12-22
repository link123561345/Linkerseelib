package dev.linkersee.lib;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import org.slf4j.LoggerFactory;

final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    boolean enabled = true;
    Map<Channel, Float> intensity = new EnumMap<>(Channel.class);

    float intensity(Channel channel) {
        Float value = intensity == null ? null : intensity.get(channel);
        return value == null ? 1 : value;
    }

    static Config load(Path file) {
        try {
            if (Files.exists(file)) {
                Config loaded = GSON.fromJson(Files.readString(file), Config.class);
                if (loaded != null) return loaded;
            }
            Config defaults = new Config();
            for (Channel c : Channel.values()) defaults.intensity.put(c, 1f);
            Files.writeString(file, GSON.toJson(defaults));
            return defaults;
        } catch (IOException | JsonParseException e) {
            // A broken file is left as is so the player can fix it.
            LoggerFactory.getLogger("linkerseelib").warn("Using default config", e);
            return new Config();
        }
    }
}
