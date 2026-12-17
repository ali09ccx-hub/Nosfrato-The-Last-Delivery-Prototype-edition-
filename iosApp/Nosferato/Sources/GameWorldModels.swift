import Foundation

enum ScreenMode {
    case firstLaunchSetup
    case title
    case lobby
    case openingCutscene
    case playing
    case paused
    case settings
    case captured
    case gameOver
    case escaped
}

enum DifficultyLevel: String, CaseIterable, Identifiable {
    case easy, normal, hard, impossible
    var id: String { rawValue }

    var chaseSpeed: Float {
        switch self {
        case .easy: return 2.35
        case .normal: return 3.05
        case .hard: return 3.55
        case .impossible: return 3.95
        }
    }

    var tranqDuration: Float {
        switch self {
        case .easy: return 120
        case .normal: return 90
        case .hard: return 45
        case .impossible: return 20
        }
    }

    func label(for lang: GameLanguage) -> String {
        switch (lang, self) {
        case (.ar, .easy): return "سهل"
        case (.ar, .normal): return "عادي"
        case (.ar, .hard): return "صعب"
        case (.ar, .impossible): return "مستحيل"
        case (_, .easy): return "Easy"
        case (_, .normal): return "Normal"
        case (_, .hard): return "Hard"
        case (_, .impossible): return "Impossible"
        }
    }
}

struct ManorDoor: Identifiable {
    let id: String
    let floor: Int
    let gx: Int
    let gz: Int
    let requiredKey: String?
    let mountainGate: Bool
    let mineExit: Bool
    var isOpen: Bool = false
    var isLocked: Bool
}

struct WorldItemModel: Identifiable {
    let id: String
    let floor: Int
    var x: Float
    var z: Float
    var picked: Bool = false
}

struct EnemyModel: Identifiable {
    let id: String
    let displayNameAr: String
    let displayNameEn: String
    var floor: Int
    var x: Float
    var z: Float
    var yaw: Float = 0
    let blind: Bool
    let homeX: Float
    let homeZ: Float
    var chasing: Bool = false
    var hasSpottedScreamPlayed: Bool = false
    var chaseMemory: Float = 0
    var tranquilizedTimer: Float = 0
    var patrolPhase: Float = 0
}
