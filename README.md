# Linkerseelib

Client-side Fabric library for Minecraft 26.3. It turns player state into smooth changes of color, focus, FOV, camera and light. It shows nothing by itself: a mod registers effects.

```java
Envelope tired = new Envelope(3, 0, 2);
Linkerseelib.register((signals, mixer, dt) -> {
    float amount = tired.update(signals.hunger(), dt);
    mixer.request(Channel.DESATURATION, amount);
    mixer.request(Channel.SHAKE, Math.max(0, amount - 0.7f));
});
```

Effects run once per tick and are off in creative and spectator. When several effects ask for the same channel, the strongest wins and is limited by the channel cap.

Config: `config/linkerseelib.json` (global switch and intensity per channel). Vanilla "Distortion Effects" scales focus and shake, "FOV Effects" scales narrowing.

Requires Fabric Loader 0.20.1+, Fabric API, Java 25. Build with `./gradlew build`.
