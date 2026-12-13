# Specification: ProceduralMotion Mod

ProceduralMotion is a client-side-only Minecraft mod (Fabric & NeoForge) that replaces rigid vanilla player animations with layered, physically grounded procedural animations on the standard 6-part humanoid rig.

## 1. Environment & Support
*   **Primary Branch (`mc-26.2`)**:
    *   **Minecraft Version**: 26.2 (Java 25)
    *   **Loaders**: Fabric (`>=0.16.0`, Loom `1.17-SNAPSHOT`, Fabric API `0.154.0+26.2`) and NeoForge (`26.2.0.81`, ModDev `2.0.143`)
*   **Side**: Client-Side Only (100% compatible with vanilla/unmodded servers; zero server-side dependencies or registry changes).
*   **Rig**: Vanilla 6-part humanoid rig (`head`, `body`, `rightArm`, `leftArm`, `rightLeg`, `leftLeg`) so skins, slim/wide arms, outer layers, armor, capes, held items, and shaders work seamlessly.

---

## 2. Features

### 2.1 Directional Locomotion & Foot Alignment
*   Decomposes horizontal position delta into body-local forward and strafe velocities (works reliably for both local and remote multiplayer players).
*   Advances gait phase strictly proportional to distance traveled so feet stay locked to ground speed.
*   Aligns leg swing plane (`xRot`, `zRot`, `yRot`) to actual travel direction: forward, backward (reverses stride cleanly), pure strafing, and diagonals.
*   Lifts the swinging foot during swing phase while keeping the stance foot planted.
*   Adds double-frequency step bob, torso counter-twist (with head gaze stabilization), forward acceleration lean, strafe roll, arm counter-swing, and subtle idle breathing.

### 2.2 Turning & Pivot Steps
*   **Stationary Turning**: Head turns lead the upper torso slightly before the lower body catches up; active in-place yaw rotation triggers alternating procedural pivot steps with foot lift, turn-out, weight shift, and centrifugal arm counterbalance.
*   **Moving Curve Bank**: Turning while running/sprinting leans the body naturally into the curve with subtle head counter-roll.

### 2.3 Jumping, Falling & Landing Compression
*   **Jump Launch**: Athletic split-leg tuck and balanced arm sweep while ascending.
*   **Freefall**: Air-time/fall-speed gated so stairs and slabs never trigger flailing; escalates smoothly into high-speed freefall with raised wind-fluttering arms and gentle leg scissoring.
*   **Landing Squash**: 2nd-order spring-damper compression proportional to peak fall speed, rebounding smoothly back to upright.

### 2.4 Directional Damage & Flinch
*   Detects client-side `hurtTime` onset and resolves local impact direction from `hurtDir` (with velocity-delta fallback).
*   Fires damped recoil springs on torso, head, arms, and stance away from the hit direction.
*   Routes simultaneous landing damage into enhanced landing compression rather than unnatural backward snap.

### 2.5 Procedural Combat & Melee Combos
*   **3-Hit Melee Combo**: Rapid swings within a ~1.1s window cycle through Forehand Diagonal Cleave → Backhand Return Slash → Overhead / Falling Critical Smash, with full torso follow-through and off-hand counterbalance.
*   **Weapon & Hand Variety**: Distinct profiles for blades/heavy weapons, thrusts (`SwingAnimationType.STAB`), tools, and alternating unarmed punches; fully mirrored for left-handed players and offhand swings.
*   **Combat Stance & Shield Bracing**: Decaying athletic combat stance after swinging; forward bracing lean when blocking with a shield.

### 2.6 Non-Interference & In-Game Configuration
*   Smooth `ActivityMask` blends procedural overrides out during swimming, elytra flight, riding, sleeping, climbing, riptide spin, or death, and preserves vanilla arm poses (bow, crossbow, trident, spear, spyglass, goat horn, brush, shield).
*   Config screen accessible via ModMenu (Fabric) and Mods → Config (NeoForge), persisted to `config/proceduralmotion.json`.
