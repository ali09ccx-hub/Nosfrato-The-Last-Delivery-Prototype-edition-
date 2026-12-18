import Combine
import Foundation

final class GameEngine: ObservableObject {
    static let maps: [[String]] = [
        // Floor 0: Basement & Mine
        [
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
        ],
        // Floor 1: Main Floor & Garden Gate
        [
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
        ],
        // Floor 2: Kings' Floor
        [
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
        ],
        // Floor 3: Third Floor
        [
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
        ]
    ]

    let audio = HorrorAudioEngine()

    @Published var screen: ScreenMode
    @Published var returnScreen: ScreenMode = .title
    @Published var language: GameLanguage
    @Published var difficulty: DifficultyLevel = .normal
    @Published var ambianceEnabled: Bool

    @Published var day: Int = 1
    @Published var floor: Int = 1
    @Published var playerX: Float = 2.5
    @Published var playerZ: Float = 5.5
    @Published var playerYaw: Float = 0
    @Published var playerPitch: Float = 0
    @Published var crouching: Bool = false
    @Published var flashlightOn: Bool = true
    @Published var hiding: Bool = false
    @Published var carriedItem: String? = nil
    @Published var tranqDarts: Int = 2
    @Published var introTimer: Float = 0
    @Published var captureTimer: Float = 0
    @Published var caughtByName: String = ""
    @Published var toastText: String = ""
    @Published var toastTimer: Float = 0

    @Published var doors: [ManorDoor] = []
    @Published var items: [WorldItemModel] = []
    @Published var enemies: [EnemyModel] = []

    var moveInputX: Float = 0
    var moveInputY: Float = 0
    var sprintHeld: Bool = false

    private var tickCancellable: AnyCancellable?
    private var stepAccum: Float = 0

    init() {
        let ud = UserDefaults.standard
        let savedCode = ud.string(forKey: "nosferato_lang") ?? "EN"
        let setupDone = ud.bool(forKey: "nosferato_setup_done")
        let amb = ud.bool(forKey: "nosferato_ambiance")

        self.language = GameLanguage(rawValue: savedCode) ?? .en
        self.ambianceEnabled = amb
        self.screen = setupDone ? .title : .firstLaunchSetup

        audio.ambianceEnabled = amb
        audio.setupConfirmed = setupDone
        resetWorld(newDay: 1)

        tickCancellable = Timer.publish(every: 1.0 / 60.0, on: .main, in: .common)
            .autoconnect()
            .sink { [weak self] _ in
                self?.stepFrame(dt: 1.0 / 60.0)
            }
    }

    func confirmInitialSetup() {
        let ud = UserDefaults.standard
        ud.set(language.rawValue, forKey: "nosferato_lang")
        ud.set(ambianceEnabled, forKey: "nosferato_ambiance")
        ud.set(true, forKey: "nosferato_setup_done")
        audio.ambianceEnabled = ambianceEnabled
        audio.setupConfirmed = true
        audio.play(.menuClick)
        screen = .title
    }

    func setLanguage(_ lang: GameLanguage) {
        language = lang
        UserDefaults.standard.set(lang.rawValue, forKey: "nosferato_lang")
        audio.play(.menuClick)
    }

    func toggleAmbiance() {
        ambianceEnabled.toggle()
        UserDefaults.standard.set(ambianceEnabled, forKey: "nosferato_ambiance")
        audio.ambianceEnabled = ambianceEnabled
        audio.play(.menuClick)
    }

    func startNewGame() {
        day = 1
        carriedItem = nil
        tranqDarts = 2
        resetWorld(newDay: 1)
        introTimer = 0
        audio.play(.doorCreak)
        screen = .openingCutscene
    }

    func skipIntro() {
        audio.play(.doorSlam)
        screen = .playing
    }

    func clearInputs() {
        moveInputX = 0
        moveInputY = 0
        sprintHeld = false
    }

    func tileAt(floor f: Int, gx: Int, gz: Int) -> Character {
        guard f >= 0, f < Self.maps.count, gz >= 0, gz < 12, gx >= 0, gx < 16 else { return "#" }
        let row = Self.maps[f][gz]
        return row[row.index(row.startIndex, offsetBy: gx)]
    }

    func isSolid(floor f: Int, wx: Float, wz: Float) -> Bool {
        let gx = Int(Foundation.floor(wx))
        let gz = Int(Foundation.floor(wz))
        let ch = tileAt(floor: f, gx: gx, gz: gz)
        if ch == "#" { return true }
        if ch == "D" || ch == "M" || ch == "E" {
            if let door = doors.first(where: { $0.floor == f && $0.gx == gx && $0.gz == gz }) {
                return !door.isOpen
            }
        }
        return false
    }

    func resetWorld(newDay: Int) {
        day = newDay
        floor = 1
        playerX = 2.5
        playerZ = 5.5
        playerYaw = 0
        playerPitch = 0
        crouching = false
        hiding = false
        clearInputs()

        if newDay == 1 {
            doors = []
            for f in 0..<Self.maps.count {
                for gz in 0..<12 {
                    for gx in 0..<16 {
                        let c = tileAt(floor: f, gx: gx, gz: gz)
                        if c == "D" {
                            let req: String? = (f == 1 && gx == 7 && gz == 2) ? "RED_KEY" : ((f == 0 && gx == 11 && gz == 5) ? "MINE_KEY" : nil)
                            doors.append(ManorDoor(id: "d_\(f)_\(gx)_\(gz)", floor: f, gx: gx, gz: gz, requiredKey: req, mountainGate: false, mineExit: false, isLocked: req != nil))
                        } else if c == "M" {
                            doors.append(ManorDoor(id: "m_\(f)_\(gx)_\(gz)", floor: f, gx: gx, gz: gz, requiredKey: "MOUNTAIN_KEY", mountainGate: true, mineExit: false, isLocked: true))
                        } else if c == "E" {
                            doors.append(ManorDoor(id: "e_\(f)_\(gx)_\(gz)", floor: f, gx: gx, gz: gz, requiredKey: "MINE_KEY", mountainGate: false, mineExit: true, isLocked: true))
                        }
                    }
                }
            }
            items = [
                WorldItemModel(id: "RED_KEY", floor: 2, x: 11.5, z: 7.5),
                WorldItemModel(id: "MOUNTAIN_KEY", floor: 3, x: 11.5, z: 5.5),
                WorldItemModel(id: "MINE_KEY", floor: 1, x: 13.5, z: 6.5),
                WorldItemModel(id: "TRANQ_DART", floor: 2, x: 3.5, z: 2.5)
            ]
        }

        enemies = [
            EnemyModel(id: "NOSFERATU", displayNameAr: "نوسفيراتو", displayNameEn: "Nosferatu", floor: 1, x: 12.5, z: 9.5, blind: false, homeX: 12.5, homeZ: 9.5),
            EnemyModel(id: "ASSISTANT", displayNameAr: "المساعد العجوز", displayNameEn: "Old Assistant", floor: 2, x: 4.5, z: 7.5, blind: false, homeX: 4.5, homeZ: 7.5),
            EnemyModel(id: "COOK", displayNameAr: "الطباخ البدين", displayNameEn: "Fat Cook", floor: 2, x: 11.5, z: 2.5, blind: false, homeX: 11.5, homeZ: 2.5),
            EnemyModel(id: "SCIENTIST", displayNameAr: "العالم المجنون", displayNameEn: "Mad Scientist", floor: 0, x: 13.5, z: 9.5, blind: false, homeX: 13.5, homeZ: 9.5),
            EnemyModel(id: "GIANT", displayNameAr: "المارد الحجري", displayNameEn: "Mine Giant", floor: 0, x: 6.5, z: 6.5, blind: true, homeX: 6.5, homeZ: 6.5)
        ]
    }

    private func stepFrame(dt: Float) {
        if toastTimer > 0 { toastTimer = max(0, toastTimer - dt) }

        if screen == .openingCutscene {
            introTimer += dt
            if introTimer >= 8.5 { skipIntro() }
            return
        }
        if screen == .captured {
            captureTimer -= dt
            if captureTimer <= 0 {
                if day >= 5 {
                    screen = .gameOver
                } else {
                    resetWorld(newDay: day + 1)
                    screen = .playing
                }
            }
            return
        }
        audio.inMenu = (screen == .title || screen == .lobby || screen == .openingCutscene || screen == .settings)
        guard screen == .playing else {
            audio.inChase = false
            return
        }

        if !hiding {
            let speed: Float = crouching ? 1.9 : (sprintHeld ? 4.9 : 3.45)
            let cosY = cos(playerYaw)
            let sinY = sin(playerYaw)
            let forward = moveInputY
            let strafe = moveInputX
            let vx = (cosY * forward - sinY * strafe) * speed * dt
            let vz = (sinY * forward + cosY * strafe) * speed * dt
            let r: Float = 0.24
            if !isSolid(floor: floor, wx: playerX + vx + (vx >= 0 ? r : -r), wz: playerZ) { playerX += vx }
            if !isSolid(floor: floor, wx: playerX, wz: playerZ + vz + (vz >= 0 ? r : -r)) { playerZ += vz }
            stepAccum += hypot(vx, vz)
            if stepAccum > (crouching ? 1.55 : 1.15) {
                stepAccum = 0
                audio.play(.step, gain: crouching ? 0.25 : 0.48)
            }
        }

        var anyChase = false
        let cSpeed = difficulty.chaseSpeed
        for idx in enemies.indices {
            if enemies[idx].tranquilizedTimer > 0 {
                enemies[idx].tranquilizedTimer = max(0, enemies[idx].tranquilizedTimer - dt)
                enemies[idx].chasing = false
                enemies[idx].hasSpottedScreamPlayed = false
                continue
            }
            if enemies[idx].floor != floor {
                enemies[idx].chasing = false
                enemies[idx].hasSpottedScreamPlayed = false
                enemies[idx].patrolPhase += dt * 0.7
                enemies[idx].x = enemies[idx].homeX + sin(enemies[idx].patrolPhase) * 1.1
                continue
            }
            let dx = playerX - enemies[idx].x
            let dz = playerZ - enemies[idx].z
            let dist = hypot(dx, dz)
            let canDetect = !hiding && (
                (!enemies[idx].blind && dist < (crouching ? 5.2 : 9.2) && hasLineOfSight(floor: floor, x0: enemies[idx].x, z0: enemies[idx].z, x1: playerX, z1: playerZ)) ||
                (enemies[idx].blind && dist < (crouching ? 1.2 : 3.8))
            )

            if canDetect {
                if !enemies[idx].chasing {
                    enemies[idx].chasing = true
                    if !enemies[idx].hasSpottedScreamPlayed {
                        enemies[idx].hasSpottedScreamPlayed = true
                        audio.play(enemies[idx].id == "NOSFERATU" ? .nosferatuVampireScream : .creatureSpotScream, gain: 0.92)
                    }
                }
                enemies[idx].chaseMemory = 5.5
            } else if enemies[idx].chasing {
                enemies[idx].chaseMemory -= dt
                if enemies[idx].chaseMemory <= 0 {
                    enemies[idx].chasing = false
                    enemies[idx].hasSpottedScreamPlayed = false
                }
            }

            if enemies[idx].chasing {
                anyChase = true
                if dist > 0.05 {
                    let nx = (dx / dist) * cSpeed * dt
                    let nz = (dz / dist) * cSpeed * dt
                    if !isSolid(floor: floor, wx: enemies[idx].x + nx, wz: enemies[idx].z) { enemies[idx].x += nx }
                    if !isSolid(floor: floor, wx: enemies[idx].x, wz: enemies[idx].z + nz) { enemies[idx].z += nz }
                    enemies[idx].yaw = atan2(dz, dx)
                }
                if !hiding && dist < 0.72 {
                    caughtByName = language == .ar ? enemies[idx].displayNameAr : enemies[idx].displayNameEn
                    captureTimer = 2.4
                    audio.play(.captureThud)
                    screen = .captured
                    return
                }
            } else {
                enemies[idx].patrolPhase += dt * 0.65
                let tx = enemies[idx].homeX + cos(enemies[idx].patrolPhase) * 1.4
                let tz = enemies[idx].homeZ + sin(enemies[idx].patrolPhase) * 1.4
                let px = (tx - enemies[idx].x) * 1.2 * dt
                let pz = (tz - enemies[idx].z) * 1.2 * dt
                if !isSolid(floor: floor, wx: enemies[idx].x + px, wz: enemies[idx].z) { enemies[idx].x += px }
                if !isSolid(floor: floor, wx: enemies[idx].x, wz: enemies[idx].z + pz) { enemies[idx].z += pz }
            }
        }
        audio.inChase = anyChase
    }

    private func hasLineOfSight(floor f: Int, x0: Float, z0: Float, x1: Float, z1: Float) -> Bool {
        for i in 1..<16 {
            let u = Float(i) / 16.0
            if isSolid(floor: f, wx: x0 + (x1 - x0) * u, wz: z0 + (z1 - z0) * u) { return false }
        }
        return true
    }

    func interact() {
        guard screen == .playing else { return }
        if hiding {
            hiding = false
            audio.play(.doorCreak)
            return
        }
        for idx in items.indices where !items[idx].picked && items[idx].floor == floor {
            if hypot(items[idx].x - playerX, items[idx].z - playerZ) < 1.35 {
                if items[idx].id == "TRANQ_DART" {
                    items[idx].picked = true
                    tranqDarts += 1
                    audio.play(.pickup)
                    showToast("+1 Dart")
                    return
                }
                if let prev = carriedItem {
                    items.append(WorldItemModel(id: prev, floor: floor, x: playerX, z: playerZ))
                }
                carriedItem = items[idx].id
                items[idx].picked = true
                audio.play(.pickup)
                showToast(items[idx].id)
                return
            }
        }

        let lx = playerX + cos(playerYaw) * 1.15
        let lz = playerZ + sin(playerYaw) * 1.15
        let gx = Int(Foundation.floor(lx))
        let gz = Int(Foundation.floor(lz))
        let ch = tileAt(floor: floor, gx: gx, gz: gz)
        if ch == "W" {
            hiding = true
            audio.play(.doorCreak)
            return
        }
        if ch == "S" || tileAt(floor: floor, gx: Int(Foundation.floor(playerX)), gz: Int(Foundation.floor(playerZ))) == "S" {
            floor = (floor + 1) % Self.maps.count
            audio.play(.step)
            return
        }
        if let dIdx = doors.firstIndex(where: { $0.floor == floor && $0.gx == gx && $0.gz == gz }) {
            if doors[dIdx].isLocked {
                if let req = doors[dIdx].requiredKey, req == carriedItem {
                    doors[dIdx].isLocked = false
                    doors[dIdx].isOpen = true
                    carriedItem = nil
                    if doors[dIdx].mountainGate || doors[dIdx].mineExit {
                        audio.play(.escapeWhoosh)
                        screen = .escaped
                    } else {
                        audio.play(.doorCreak)
                    }
                } else {
                    audio.play(.lockRattle)
                    showToast(doors[dIdx].requiredKey ?? "Locked")
                }
            } else {
                doors[dIdx].isOpen.toggle()
                audio.play(doors[dIdx].isOpen ? .doorCreak : .doorSlam)
            }
        }
    }

    func dropItem() {
        if let prev = carriedItem {
            items.append(WorldItemModel(id: prev, floor: floor, x: playerX + cos(playerYaw) * 0.6, z: playerZ + sin(playerYaw) * 0.6))
            carriedItem = nil
        }
        audio.play(.throwItem)
    }

    func fireTranquilizer() {
        guard screen == .playing, tranqDarts > 0 else { return }
        tranqDarts -= 1
        audio.play(.tranqShoot)
        for idx in enemies.indices where enemies[idx].floor == floor {
            let dx = enemies[idx].x - playerX
            let dz = enemies[idx].z - playerZ
            if hypot(dx, dz) < 10.0, hasLineOfSight(floor: floor, x0: playerX, z0: playerZ, x1: enemies[idx].x, z1: enemies[idx].z) {
                enemies[idx].tranquilizedTimer = difficulty.tranqDuration
                enemies[idx].chasing = false
                enemies[idx].hasSpottedScreamPlayed = false
                break
            }
        }
    }

    private func showToast(_ msg: String) {
        toastText = msg
        toastTimer = 2.5
    }
}
