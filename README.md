# ProceduralMotion

A client-side-only Minecraft mod (Fabric & NeoForge) that brings realistic, responsive procedural animations to players while preserving 100% compatibility with vanilla skins, armor, capes, and servers.

## Features

- **Directional Foot & Stride Alignment**: Feet line up with your actual movement vector (forward, backward, strafing, diagonal) with distance-locked gait phase, swing-phase foot lift, torso counter-twist, acceleration lean, and idle breathing.
- **Turning & Pivot Steps**: Turning in place triggers head-led torso anticipation and alternating pivot steps instead of stiffly spinning like a chess piece; turning while sprinting banks naturally into curves.
- **Jumping, Falling & Landing**: Split-leg jump launch, progressive freefall with arm flutter and leg scissoring (stair/slab safe), and spring-damper landing squash scaled by impact speed.
- **Directional Damage Flinch**: Snappy, spring-driven recoil on torso, head, and arms reacting away from the hit direction.
- **Procedural Combat**: 3-hit melee combo (forehand cleave → backhand return → overhead/crit smash), thrust & unarmed punch styles, torso follow-through, decaying combat stance, and shield-block bracing.
- **100% Client-Side & Configurable**: Works on vanilla multiplayer servers for both you (third-person) and other players. Configure intensity and toggle every module in-game via ModMenu (Fabric) or Mods → Config (NeoForge).

## Building & Testing

```bash
# Compile, run all JUnit 5 tests, and build Fabric + NeoForge JARs into release/
./gradlew check build

# Run headless in-game smoke test (Fabric & NeoForge)
python3 scripts/run_smoke_test.py --loader both

# Launch development client
./gradlew :fabric:runClient
./gradlew :neoforge:runClient
```

## License

CC0-1.0
