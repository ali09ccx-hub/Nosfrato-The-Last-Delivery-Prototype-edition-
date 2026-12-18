package com.nosferato.desktop;

import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * Full 3D-raycastable 3-floor + Basement/Mine Nosferatu Manor simulation for Desktop (Windows/Linux/macOS).
 * Includes:
 * - First-launch setup persistence (language + horror ambiance)
 * - Opening car arrival & knock ambush
 * - 5-day survival loop, 4 difficulty presets, keys/doors/safes/tranquilizer darts
 * - One-shot character spot screams (re-armed only after losing the player)
 * - 2 main escape routes (Mountain Gate & Mine Canyon)
 */
public final class DesktopGameEngine {

    public enum Screen {
        FIRST_LAUNCH_SETUP,
        TITLE,
        LOBBY,
        OPENING_CUTSCENE,
        PLAYING,
        PAUSED,
        SETTINGS,
        CAPTURED,
        GAME_OVER,
        ESCAPED
    }

    public static final int FLOOR_BASEMENT = 0;
    public static final int FLOOR_MAIN = 1;
    public static final int FLOOR_KINGS = 2;
    public static final int FLOOR_THIRD = 3;

    public static final int MAP_W = 16;
    public static final int MAP_H = 12;

    // Legend: '#' wall, '.' corridor, 'S' stair up/down, 'W' wardrobe hide, 'D' door, 'M' mountain gate, 'E' mine exit
    private static final String[][] MAPS = {
            // Floor 0: Basement & Mine
            {
                    "################",
                    "#..#....#...E..#",
                    "#..D....D......#",
                    "#..#....#..##..#",
                    "#..###D##..#...#",
                    "#.......S..D...#",
                    "#..W....#..#...#",
                    "#..........#...#",
                    "#..#####D###...#",
                    "#..#...........#",
                    "#..#.....W.....#",
                    "################"
            },
            // Floor 1: Main Floor & Garden Gate
            {
                    "################",
                    "#......#.....M.#",
                    "#..W...D.......#",
                    "#......#..###..#",
                    "###D####..#....#",
                    "#......S..D....#",
                    "#.........#....#",
                    "#..###D####....#",
                    "#..#......#..W.#",
                    "#..#......D....#",
                    "#.........#....#",
                    "################"
            },
            // Floor 2: Kings' Floor
            {
                    "################",
                    "#......#.......#",
                    "#..W...D.......#",
                    "#......#...W...#",
                    "#..##D##.......#",
                    "#......S.......#",
                    "#......#...##D##",
                    "#......D.......#",
                    "#......#.......#",
                    "#..###D###.....#",
                    "#..............#",
                    "################"
            },
            // Floor 3: Third Floor Hall & Attic
            {
                    "################",
                    "#..............#",
                    "#..####D####...#",
                    "#..#.......#...#",
                    "#..#...W...#...#",
                    "#..#...S...#...#",
                    "#..#.......#...#",
                    "#..####D####...#",
                    "#..............#",
                    "#...W......W...#",
                    "#..............#",
                    "################"
            }
    };

    public static final class Door {
        public final int floor, gx, gz;
        public final String requiredKey; // null if unlocked
        public final boolean mountainGate;
        public final boolean mineExit;
        public boolean open = false;
        public boolean locked;

        public Door(int floor, int gx, int gz, String requiredKey, boolean mountainGate, boolean mineExit) {
            this.floor = floor;
            this.gx = gx;
            this.gz = gz;
            this.requiredKey = requiredKey;
            this.mountainGate = mountainGate;
            this.mineExit = mineExit;
            this.locked = requiredKey != null;
        }
    }

    public static final class WorldItem {
        public final String id;
        public final int floor;
        public float x, z;
        public boolean picked = false;

        public WorldItem(String id, int floor, float x, float z) {
            this.id = id;
            this.floor = floor;
            this.x = x;
            this.z = z;
        }
    }

    public static final class Enemy {
        public final String id;
        public int floor;
        public float x, z, yaw;
        public final boolean blind;
        public boolean chasing = false;
        public boolean hasSpottedScreamPlayed = false;
        public float chaseMemory = 0f;
        public float tranquilizedTimer = 0f;
        public float patrolPhase = 0f;
        public final float homeX, homeZ;
        public final int homeFloor;

        public Enemy(String id, int floor, float x, float z, boolean blind) {
            this.id = id;
            this.floor = floor;
            this.homeFloor = floor;
            this.x = x;
            this.z = z;
            this.homeX = x;
            this.homeZ = z;
            this.blind = blind;
        }
    }

    private final Preferences prefs = Preferences.userNodeForPackage(DesktopGameEngine.class);
    public final DesktopAudio audio = new DesktopAudio();

    public Screen screen;
    public Screen returnScreen = Screen.TITLE;
    public DesktopLocalization.Language language;
    public DesktopLocalization.Difficulty difficulty = DesktopLocalization.Difficulty.NORMAL;
    public boolean ambianceEnabled;

    public int day = 1;
    public int floor = FLOOR_MAIN;
    public float playerX = 2.5f, playerZ = 5.5f, playerYaw = 0f, playerPitch = 0f;
    public float stamina = 1f;
    public boolean crouching = false;
    public boolean flashlightOn = true;
    public boolean hiding = false;
    public String carriedItem = null;
    public int tranqDarts = 2;
    public float stepAccum = 0f;
    public float introTimer = 0f;
    public float captureTimer = 0f;
    public String caughtByEnemyId = "NOSFERATU";
    public String endingMessage = "";
    public String toastText = "";
    public float toastTimer = 0f;
    public float lookNoiseFlash = 0f;

    public final List<Door> doors = new ArrayList<>();
    public final List<WorldItem> items = new ArrayList<>();
    public final List<Enemy> enemies = new ArrayList<>();

    public DesktopGameEngine() {
        String langCode = prefs.get("lang", "");
        boolean setupDone = prefs.getBoolean("setup_done", false);
        ambianceEnabled = prefs.getBoolean("ambiance_enabled", false);

        DesktopLocalization.Language loadedLang = DesktopLocalization.Language.EN;
        for (DesktopLocalization.Language l : DesktopLocalization.Language.values()) {
            if (l.code.equals(langCode)) {
                loadedLang = l;
                break;
            }
        }
        language = loadedLang;
        audio.ambianceEnabled = ambianceEnabled;
        audio.setupConfirmed = setupDone;
        screen = setupDone ? Screen.TITLE : Screen.FIRST_LAUNCH_SETUP;
        resetWorld(1);
    }

    public void confirmInitialSetup() {
        prefs.put("lang", language.code);
        prefs.putBoolean("ambiance_enabled", ambianceEnabled);
        prefs.putBoolean("setup_done", true);
        audio.ambianceEnabled = ambianceEnabled;
        audio.setupConfirmed = true;
        audio.play(DesktopAudio.Sfx.MENU_CLICK, 0.8f);
        screen = Screen.TITLE;
    }

    public void setLanguage(DesktopLocalization.Language lang) {
        this.language = lang;
        prefs.put("lang", lang.code);
        audio.play(DesktopAudio.Sfx.MENU_CLICK, 0.7f);
    }

    public void toggleAmbiance() {
        ambianceEnabled = !ambianceEnabled;
        prefs.putBoolean("ambiance_enabled", ambianceEnabled);
        audio.ambianceEnabled = ambianceEnabled;
        audio.play(DesktopAudio.Sfx.MENU_CLICK, 0.7f);
    }

    public void startNewGame() {
        day = 1;
        carriedItem = null;
        tranqDarts = 2;
        resetWorld(1);
        introTimer = 0f;
        audio.play(DesktopAudio.Sfx.DOOR_CREAK, 0.75f);
        screen = Screen.OPENING_CUTSCENE;
    }

    public void skipIntro() {
        audio.play(DesktopAudio.Sfx.DOOR_SLAM, 0.85f);
        screen = Screen.PLAYING;
    }

    public void resetWorld(int newDay) {
        this.day = newDay;
        floor = FLOOR_MAIN;
        playerX = 2.5f;
        playerZ = 5.5f;
        playerYaw = 0f;
        playerPitch = 0f;
        crouching = false;
        hiding = false;
        stamina = 1f;

        if (newDay == 1) {
            doors.clear();
            for (int f = 0; f < MAPS.length; f++) {
                for (int gz = 0; gz < MAP_H; gz++) {
                    for (int gx = 0; gx < MAP_W; gx++) {
                        char c = tile(f, gx, gz);
                        if (c == 'D') {
                            String key = null;
                            if (f == FLOOR_MAIN && gx == 7 && gz == 2) key = "RED_KEY";
                            if (f == FLOOR_BASEMENT && gx == 11 && gz == 5) key = "MINE_KEY";
                            doors.add(new Door(f, gx, gz, key, false, false));
                        } else if (c == 'M') {
                            doors.add(new Door(f, gx, gz, "MOUNTAIN_KEY", true, false));
                        } else if (c == 'E') {
                            doors.add(new Door(f, gx, gz, "MINE_KEY", false, true));
                        }
                    }
                }
            }
            items.clear();
            items.add(new WorldItem("RED_KEY", FLOOR_KINGS, 11.5f, 7.5f));
            items.add(new WorldItem("MOUNTAIN_KEY", FLOOR_THIRD, 11.5f, 5.5f));
            items.add(new WorldItem("MINE_KEY", FLOOR_MAIN, 13.5f, 6.5f));
            items.add(new WorldItem("TRANQ_DART", FLOOR_KINGS, 3.5f, 2.5f));
        }

        enemies.clear();
        enemies.add(new Enemy("NOSFERATU", FLOOR_MAIN, 12.5f, 9.5f, false));
        enemies.add(new Enemy("ASSISTANT", FLOOR_KINGS, 4.5f, 7.5f, false));
        enemies.add(new Enemy("COOK", FLOOR_KINGS, 11.5f, 2.5f, false));
        enemies.add(new Enemy("SCIENTIST", FLOOR_BASEMENT, 13.5f, 9.5f, false));
        enemies.add(new Enemy("GIANT", FLOOR_BASEMENT, 6.5f, 6.5f, true));
        enemies.add(new Enemy("SKELETON", FLOOR_THIRD, 7.5f, 8.5f, false));
    }

    public char tile(int f, int gx, int gz) {
        if (f < 0 || f >= MAPS.length || gz < 0 || gz >= MAP_H || gx < 0 || gx >= MAP_W) return '#';
        return MAPS[f][gz].charAt(gx);
    }

    public Door doorAt(int f, int gx, int gz) {
        for (Door d : doors) {
            if (d.floor == f && d.gx == gx && d.gz == gz) return d;
        }
        return null;
    }

    public boolean isSolid(int f, float wx, float wz) {
        int gx = (int) Math.floor(wx);
        int gz = (int) Math.floor(wz);
        char ch = tile(f, gx, gz);
        if (ch == '#') return true;
        if (ch == 'D' || ch == 'M' || ch == 'E') {
            Door d = doorAt(f, gx, gz);
            return d != null && !d.open;
        }
        return false;
    }

    public void showToast(String msg) {
        toastText = msg;
        toastTimer = 2.6f;
    }

    public void update(float dt, float forward, float strafe, float turnYaw, boolean sprinting) {
        if (toastTimer > 0f) toastTimer = Math.max(0f, toastTimer - dt);
        if (lookNoiseFlash > 0f) lookNoiseFlash = Math.max(0f, lookNoiseFlash - dt * 1.4f);

        if (screen == Screen.OPENING_CUTSCENE) {
            introTimer += dt;
            if (introTimer >= 8.5f) {
                skipIntro();
            }
            return;
        }

        if (screen == Screen.CAPTURED) {
            captureTimer -= dt;
            if (captureTimer <= 0f) {
                if (day >= 5) {
                    screen = Screen.GAME_OVER;
                } else {
                    resetWorld(day + 1);
                    screen = Screen.PLAYING;
                }
            }
            return;
        }

        audio.inMenu = (screen == Screen.TITLE || screen == Screen.LOBBY || screen == Screen.OPENING_CUTSCENE || screen == Screen.SETTINGS);
        if (screen != Screen.PLAYING) {
            audio.inChase = false;
            return;
        }

        playerYaw += turnYaw;
        if (!hiding) {
            float speed = crouching ? 1.9f : (sprinting && stamina > 0.05f ? 5.1f : 3.45f);
            if (sprinting && (Math.abs(forward) > 0.1f || Math.abs(strafe) > 0.1f)) {
                stamina = Math.max(0f, stamina - dt * 0.28f);
            } else {
                stamina = Math.min(1f, stamina + dt * 0.18f);
            }

            float cosY = (float) Math.cos(playerYaw);
            float sinY = (float) Math.sin(playerYaw);
            float vx = (cosY * forward - sinY * strafe) * speed * dt;
            float vz = (sinY * forward + cosY * strafe) * speed * dt;

            float r = 0.24f;
            if (!isSolid(floor, playerX + vx + Math.signum(vx) * r, playerZ)) playerX += vx;
            if (!isSolid(floor, playerX, playerZ + vz + Math.signum(vz) * r)) playerZ += vz;

            float moved = (float) Math.hypot(vx, vz);
            stepAccum += moved;
            if (stepAccum > (crouching ? 1.55f : 1.15f)) {
                stepAccum = 0f;
                audio.play(DesktopAudio.Sfx.STEP, crouching ? 0.25f : (sprinting ? 0.72f : 0.48f));
            }
        }

        // Update AI + One-Shot Spot Screams
        boolean anyChase = false;
        float chaseSpeed = switch (difficulty) {
            case EASY -> 2.35f;
            case NORMAL -> 3.05f;
            case HARD -> 3.55f;
            case IMPOSSIBLE -> 3.95f;
        };

        for (Enemy e : enemies) {
            if (e.tranquilizedTimer > 0f) {
                e.tranquilizedTimer = Math.max(0f, e.tranquilizedTimer - dt);
                e.chasing = false;
                e.hasSpottedScreamPlayed = false;
                continue;
            }
            if (e.floor != floor) {
                e.chasing = false;
                e.hasSpottedScreamPlayed = false;
                e.patrolPhase += dt * 0.8f;
                e.x = e.homeX + (float) Math.sin(e.patrolPhase) * 1.1f;
                continue;
            }

            float dx = playerX - e.x;
            float dz = playerZ - e.z;
            float dist = (float) Math.hypot(dx, dz);
            boolean canDetect = !hiding && (
                    (!e.blind && dist < (crouching ? 5.2f : (flashlightOn ? 9.5f : 7.5f)) && hasLineOfSight(floor, e.x, e.z, playerX, playerZ)) ||
                    (e.blind && dist < (crouching ? 1.2f : (sprinting ? 7.0f : 3.2f)))
            );

            if (canDetect) {
                if (!e.chasing) {
                    e.chasing = true;
                    // One-shot scream strictly at chase onset; never repeats mid-chase!
                    if (!e.hasSpottedScreamPlayed) {
                        e.hasSpottedScreamPlayed = true;
                        audio.play("NOSFERATU".equals(e.id)
                                ? DesktopAudio.Sfx.NOSFERATU_VAMPIRE_SCREAM
                                : DesktopAudio.Sfx.CREATURE_SPOT_SCREAM, 0.92f);
                    }
                }
                e.chaseMemory = 5.5f;
            } else if (e.chasing) {
                e.chaseMemory -= dt;
                if (e.chaseMemory <= 0f) {
                    e.chasing = false;
                    e.hasSpottedScreamPlayed = false; // Re-arms ONLY after losing player
                }
            }

            if (e.chasing) {
                anyChase = true;
                float spd = ("SKELETON".equals(e.id) ? Math.min(2.75f, chaseSpeed * 0.78f) : chaseSpeed) * dt;
                if (dist > 0.05f) {
                    float nx = (dx / dist) * spd;
                    float nz = (dz / dist) * spd;
                    if (!isSolid(floor, e.x + nx, e.z)) e.x += nx;
                    if (!isSolid(floor, e.x, e.z + nz)) e.z += nz;
                    e.yaw = (float) Math.atan2(dz, dx);
                }
                if (!hiding && dist < 0.72f) {
                    caughtByEnemyId = e.id;
                    captureTimer = 2.4f;
                    audio.play(DesktopAudio.Sfx.CAPTURE_THUD, 0.95f);
                    screen = Screen.CAPTURED;
                    return;
                }
            } else {
                e.patrolPhase += dt * 0.65f;
                float tx = e.homeX + (float) Math.cos(e.patrolPhase) * 1.4f;
                float tz = e.homeZ + (float) Math.sin(e.patrolPhase) * 1.4f;
                float px = (tx - e.x) * 1.2f * dt;
                float pz = (tz - e.z) * 1.2f * dt;
                if (!isSolid(floor, e.x + px, e.z)) e.x += px;
                if (!isSolid(floor, e.x, e.z + pz)) e.z += pz;
                e.yaw = e.patrolPhase;
            }
        }
        audio.inChase = anyChase;
    }

    public boolean hasLineOfSight(int f, float x0, float z0, float x1, float z1) {
        int steps = 18;
        for (int i = 1; i < steps; i++) {
            float u = i / (float) steps;
            float sx = x0 + (x1 - x0) * u;
            float sz = z0 + (z1 - z0) * u;
            if (isSolid(f, sx, sz)) return false;
        }
        return true;
    }

    public void interact() {
        if (screen != Screen.PLAYING) return;
        DesktopLocalization.Bundle b = DesktopLocalization.of(language);

        if (hiding) {
            hiding = false;
            audio.play(DesktopAudio.Sfx.DOOR_CREAK, 0.6f);
            return;
        }

        // Check nearby items
        for (WorldItem it : items) {
            if (!it.picked && it.floor == floor && Math.hypot(it.x - playerX, it.z - playerZ) < 1.35f) {
                if ("TRANQ_DART".equals(it.id)) {
                    it.picked = true;
                    tranqDarts++;
                    audio.play(DesktopAudio.Sfx.PICKUP, 0.85f);
                    showToast(b.pickedUpLabel() + ": +1 Dart");
                    return;
                }
                if (carriedItem != null) {
                    items.add(new WorldItem(carriedItem, floor, playerX, playerZ));
                }
                carriedItem = it.id;
                it.picked = true;
                audio.play(DesktopAudio.Sfx.PICKUP, 0.85f);
                showToast(b.pickedUpLabel() + ": " + it.id);
                return;
            }
        }

        // Look tile 1.1m ahead
        float lx = playerX + (float) Math.cos(playerYaw) * 1.15f;
        float lz = playerZ + (float) Math.sin(playerYaw) * 1.15f;
        int gx = (int) Math.floor(lx);
        int gz = (int) Math.floor(lz);
        char c = tile(floor, gx, gz);

        if (c == 'W') {
            hiding = true;
            audio.play(DesktopAudio.Sfx.DOOR_CREAK, 0.65f);
            return;
        }

        if (c == 'S' || tile(floor, (int) Math.floor(playerX), (int) Math.floor(playerZ)) == 'S') {
            floor = (floor + 1) % MAPS.length;
            audio.play(DesktopAudio.Sfx.STEP, 0.8f);
            showToast(switch (floor) {
                case 0 -> b.floorBasement();
                case 1 -> b.floorMain();
                case 2 -> b.floorKings();
                default -> b.floorThird();
            });
            return;
        }

        Door d = doorAt(floor, gx, gz);
        if (d != null) {
            if (d.locked) {
                if (d.requiredKey != null && d.requiredKey.equals(carriedItem)) {
                    d.locked = false;
                    d.open = true;
                    carriedItem = null;
                    if (d.mountainGate) {
                        endingMessage = b.escapeMountain();
                        audio.play(DesktopAudio.Sfx.ESCAPE_WHOOSH, 0.9f);
                        screen = Screen.ESCAPED;
                    } else if (d.mineExit) {
                        endingMessage = b.escapeMine();
                        audio.play(DesktopAudio.Sfx.ESCAPE_WHOOSH, 0.9f);
                        screen = Screen.ESCAPED;
                    } else {
                        audio.play(DesktopAudio.Sfx.DOOR_CREAK, 0.85f);
                    }
                } else {
                    audio.play(DesktopAudio.Sfx.LOCK_RATTLE, 0.85f);
                    showToast(b.lockedLabel() + " (" + d.requiredKey + ")");
                }
            } else {
                d.open = !d.open;
                audio.play(d.open ? DesktopAudio.Sfx.DOOR_CREAK : DesktopAudio.Sfx.DOOR_SLAM, 0.82f);
            }
        }
    }

    public void dropOrThrow() {
        if (screen != Screen.PLAYING) return;
        if (carriedItem != null) {
            items.add(new WorldItem(carriedItem, floor,
                    playerX + (float) Math.cos(playerYaw) * 0.6f,
                    playerZ + (float) Math.sin(playerYaw) * 0.6f));
            carriedItem = null;
        }
        audio.play(DesktopAudio.Sfx.PEBBLE_TOSS, 0.85f);
    }

    public void fireTranquilizer() {
        if (screen != Screen.PLAYING || tranqDarts <= 0) return;
        tranqDarts--;
        audio.play(DesktopAudio.Sfx.TRANQ_SHOOT, 0.92f);
        for (Enemy e : enemies) {
            if (e.floor != floor) continue;
            float dx = e.x - playerX;
            float dz = e.z - playerZ;
            float dist = (float) Math.hypot(dx, dz);
            if (dist < 10f) {
                float angleTo = (float) Math.atan2(dz, dx) - playerYaw;
                while (angleTo > Math.PI) angleTo -= (float) (Math.PI * 2);
                while (angleTo < -Math.PI) angleTo += (float) (Math.PI * 2);
                if (Math.abs(angleTo) < 0.35f && hasLineOfSight(floor, playerX, playerZ, e.x, e.z)) {
                    e.tranquilizedTimer = switch (difficulty) {
                        case EASY -> 120f;
                        case NORMAL -> 90f;
                        case HARD -> 45f;
                        case IMPOSSIBLE -> 20f;
                    };
                    e.chasing = false;
                    e.hasSpottedScreamPlayed = false;
                    break;
                }
            }
        }
    }
}
