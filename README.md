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

## Cutscenes

In game, with no code: fly to a place, `/cine point`, fly to the next, `/cine point 4` (seconds to get there), then `/cine play`. (`/linkerseecine` is the same command, for when another mod owns `/cine`.) `/cine fov 45` sets the lens for the next points; `undo`, `clear`, `list`, `stop`, `save <name>`, `load <name>` do what they say. Escape ends a shot. The camera can only show chunks your game has loaded, so keep the points within render distance of where you stand when you play it.

From code: `Cinematic.play(ticks, t -> new Cinematic.Frame(position, yaw, pitch, fov, black, shake))`; `Spline` gives smooth paths. During a shot the interface, hands, name tags and pop-ups are hidden, and the picture gets wide-screen bars and a film grade.

## Other parts

- `Meter` draws a labelled HUD bar; `Keypad` is a four digit code screen that hands back what was typed.

- `dev.linkersee.lib.dungeon`: `GridPlan` draws a random two-level plan of linked rooms; `Canvas` places blocks around a room centre, turned and clipped to the chunk being generated.

`FlameRenderer` draws volumetric jets of fire; `HeldAnimations` moves particular items in first person.

Config: `config/linkerseelib.json` (global switch and intensity per channel). Vanilla "Distortion Effects" scales focus and shake, "FOV Effects" scales narrowing.

Requires Fabric Loader 0.20.1+, Fabric API, Java 25. Build with `./gradlew build`.
