import AVFoundation
import Foundation

enum HorrorSfx: CaseIterable {
    case menuClick
    case doorCreak
    case doorSlam
    case lockRattle
    case pickup
    case throwItem
    case step
    case tranqShoot
    case nosferatuVampireScream
    case creatureSpotScream
    case captureThud
    case escapeWhoosh
}

/// Real-time procedural horror wind/heartbeat soundscape + one-shot synthesized SFX engine for iOS.
/// Zero entertainment/tarab musical instruments.
final class HorrorAudioEngine {
    private let sampleRate: Double = 22050
    private let engine = AVAudioEngine()
    private var clips: [HorrorSfx: [Float]] = [:]
    private var activeVoices: [(samples: [Float], pos: Int, gain: Float)] = []
    private let lock = NSLock()

    var ambianceEnabled: Bool = false
    var setupConfirmed: Bool = false
    var inChase: Bool = false

    private var rng: UInt64 = 19220304
    private var lpWind: Float = 0
    private var lpSub: Float = 0
    private var heartPh: Float = 0
    private var lubPh: Float = 0
    private var timeSec: Double = 0

    init() {
        for sfx in HorrorSfx.allCases {
            clips[sfx] = synthesize(sfx)
        }
        startAudioUnit()
    }

    func play(_ sfx: HorrorSfx, gain: Float = 0.85) {
        guard let pcm = clips[sfx], !pcm.isEmpty else { return }
        lock.lock()
        if activeVoices.count > 10 { activeVoices.removeFirst() }
        activeVoices.append((pcm, 0, gain))
        lock.unlock()
    }

    private func startAudioUnit() {
        let format = AVAudioFormat(standardFormatWithSampleRate: sampleRate, channels: 1)!
        let dt = 1.0 / sampleRate
        let src = AVAudioSourceNode { [weak self] _, _, frameCount, audioBufferList -> OSStatus in
            guard let self else { return noErr }
            let abl = UnsafeMutableAudioBufferListPointer(audioBufferList)
            let ptr = abl[0].mData!.assumingMemoryBound(to: Float.self)
            let playAmb = self.setupConfirmed && self.ambianceEnabled

            self.lock.lock()
            for i in 0..<Int(frameCount) {
                self.rng = self.rng &* 6364136223846793005 &+ 1
                let white = Float(Int32(truncatingIfNeeded: self.rng >> 32)) / Float(Int32.max)
                self.lpWind = self.lpWind * 0.96 + white * 0.04
                self.lpSub = self.lpSub * 0.992 + white * 0.008

                var mix: Float = 0
                if playAmb {
                    let gust: Float = 0.55 + 0.45 * Float(sin(self.timeSec * 0.72))
                    mix += (self.lpWind * 0.36 + self.lpSub * 1.3) * gust * 0.34
                    if self.inChase {
                        self.heartPh += 1.85 * Float(dt)
                        if self.heartPh >= 1 { self.heartPh -= 1 }
                        let lub: Float = self.heartPh < 0.16 ? exp(-self.heartPh * 24) : 0
                        self.lubPh += 46 * Float(dt)
                        if self.lubPh >= 1 { self.lubPh -= 1 }
                        mix += Float(sin(2 * Double.pi * Double(self.lubPh))) * lub * 0.42
                    }
                }

                for idx in stride(from: self.activeVoices.count - 1, through: 0, by: -1) {
                    let v = self.activeVoices[idx]
                    if v.pos < v.samples.count {
                        mix += v.samples[v.pos] * v.gain * 0.85
                        self.activeVoices[idx].pos += 1
                    } else {
                        self.activeVoices.remove(at: idx)
                    }
                }
                ptr[i] = mix / (1 + abs(mix) * 0.65)
                self.timeSec += dt
            }
            self.lock.unlock()
            return noErr
        }

        engine.attach(src)
        engine.connect(src, to: engine.mainMixerNode, format: format)
        try? AVAudioSession.sharedInstance().setCategory(.ambient, mode: .default)
        try? AVAudioSession.sharedInstance().setActive(true)
        try? engine.start()
    }

    private func synthesize(_ sfx: HorrorSfx) -> [Float] {
        let dur: Double
        switch sfx {
        case .menuClick: dur = 0.09
        case .step: dur = 0.15
        case .throwItem: dur = 0.28
        case .pickup: dur = 0.22
        case .tranqShoot: dur = 0.30
        case .lockRattle: dur = 0.36
        case .doorSlam: dur = 0.58
        case .doorCreak: dur = 0.92
        case .captureThud: dur = 0.72
        case .creatureSpotScream: dur = 0.95
        case .nosferatuVampireScream: dur = 1.32
        case .escapeWhoosh: dur = 1.15
        }
        let n = Int(sampleRate * dur)
        var out = [Float](repeating: 0, count: n)
        var lp: Float = 0
        var ph: Float = 0
        var r: UInt64 = UInt64(sfx.hashValue & 0x7FFFFFFF) + 17

        for i in 0..<n {
            let t = Float(Double(i) / sampleRate)
            let u = t / Float(dur)
            r = r &* 1664525 &+ 1013904223
            let noise = Float(Int32(truncatingIfNeeded: r >> 16)) / Float(Int32.max)
            lp = lp * 0.88 + noise * 0.12
            let sample: Float
            switch sfx {
            case .menuClick:
                sample = sin(2 * .pi * 320 * t) * exp(-t * 40) * 0.45
            case .step:
                sample = (sin(2 * .pi * 72 * t) * 0.42 + lp * 0.35) * exp(-t * 25)
            case .throwItem:
                sample = (sin(2 * .pi * (320 - t * 220) * t) * 0.28 + lp * 0.45) * exp(-t * 14)
            case .pickup:
                sample = (sin(2 * .pi * 420 * t) * 0.25 + lp * 0.28) * exp(-t * 16)
            case .tranqShoot:
                sample = (lp * 0.65 + sin(2 * .pi * 190 * t) * 0.25) * exp(-t * 18)
            case .lockRattle:
                sample = sin(2 * .pi * 220 * t) * exp(-t * 16) * (0.5 + 0.5 * sin(t * 60))
            case .doorSlam:
                sample = (sin(2 * .pi * 48 * t) * 0.72 + lp * 0.55) * exp(-t * 8.5)
            case .doorCreak:
                let f = 140 + 50 * sin(t * 9)
                ph += f / Float(sampleRate)
                if ph >= 1 { ph -= 1 }
                sample = ((ph * 2 - 1) * 0.45 + lp * 0.35) * sin(.pi * u)
            case .captureThud:
                sample = (sin(2 * .pi * 52 * t) * 0.68 + lp * 0.45) * exp(-t * 6.5)
            case .creatureSpotScream:
                let f = 320 - u * 110 + 16 * sin(t * 32)
                ph += f / Float(sampleRate)
                if ph >= 1 { ph -= 1 }
                sample = ((ph * 2 - 1) * 0.42 + lp * 0.52) * sin(.pi * u)
            case .nosferatuVampireScream:
                let pitch = 510 - u * 165 + exp(-t * 14) * 180 + sin(t * 38) * 28
                ph += pitch / Float(sampleRate)
                if ph >= 1 { ph -= 1 }
                sample = ((ph * 2 - 1) * 0.55 + lp * 0.38) * sin(.pi * u)
            case .escapeWhoosh:
                sample = lp * sin(.pi * u) * 0.75
            }
            let edge = min(1, Float(i) / (Float(sampleRate) * 0.012)) * min(1, Float(n - 1 - i) / (Float(sampleRate) * 0.018))
            out[i] = sample * edge * 0.75
        }
        return out
    }
}
