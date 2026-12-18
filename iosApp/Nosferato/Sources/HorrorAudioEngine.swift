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

/// 44.1 kHz Click-Free Gothic Horror Music & SFX Engine for iOS.
/// Synthesizes Main Menu D-Harmonic-Minor cathedral organ + celesta bells, exploration atmosphere,
/// intense Horror Chase ostinato + tritone stabs + chest heartbeat, anti-chirp smoothed SFX,
/// and supports bundled gramophone disc MP3 playback via AVAudioPlayer.
final class HorrorAudioEngine {
    private let sampleRate: Double = 44100
    private let engine = AVAudioEngine()
    private var clips: [HorrorSfx: [Float]] = [:]
    private var activeVoices: [(samples: [Float], pos: Int, gain: Float)] = []
    private let lock = NSLock()
    private var discPlayer: AVAudioPlayer?

    var ambianceEnabled: Bool = false
    var setupConfirmed: Bool = false
    var inMenu: Bool = true
    var inChase: Bool = false

    private let menuRoots: [Double] = [73.42, 58.27, 65.41, 55.00]
    private let menuThirds: [Double] = [174.61, 146.83, 155.56, 138.59]
    private let menuBells: [Double] = [
        293.66, 349.23, 440.00, 466.16,
        440.00, 392.00, 349.23, 329.63,
        293.66, 349.23, 440.00, 554.37,
        587.33, 466.16, 440.00, 277.18
    ]
    private let chaseBass: [Double] = [73.42, 73.42, 87.31, 73.42, 58.27, 73.42, 69.30, 82.41]

    private var rng: UInt64 = 19220304
    private var lpWind: Float = 0
    private var lpSub: Float = 0
    private var lpAntiChirp: Float = 0
    private var chaseMix: Float = 0
    private var menuMix: Float = 1
    private var heartPh: Float = 0
    private var lubPh: Float = 0
    private var padRootPh: Double = 0
    private var padFifthPh: Double = 0
    private var padThirdPh: Double = 0
    private var bellPh: Double = 0
    private var chaseOstPh: Double = 0
    private var stab1Ph: Double = 0
    private var stab2Ph: Double = 0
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

    func playBundledDisc(_ trackNumber: Int) {
        let name = (trackNumber == 1 || trackNumber == 3) ? "disc_track_1" : "disc_track_2"
        guard let url = Bundle.main.url(forResource: name, withExtension: "mp3") else { return }
        discPlayer?.stop()
        if let player = try? AVAudioPlayer(contentsOf: url) {
            player.numberOfLoops = -1
            player.volume = 0.75
            player.play()
            discPlayer = player
        }
    }

    func stopBundledDisc() {
        discPlayer?.stop()
        discPlayer = nil
    }

    private func startAudioUnit() {
        let format = AVAudioFormat(standardFormatWithSampleRate: sampleRate, channels: 1)!
        let dt = 1.0 / sampleRate
        let src = AVAudioSourceNode { [weak self] _, _, frameCount, audioBufferList -> OSStatus in
            guard let self else { return noErr }
            let abl = UnsafeMutableAudioBufferListPointer(audioBufferList)
            let ptr = abl[0].mData!.assumingMemoryBound(to: Float.self)
            let playMusic = self.setupConfirmed && self.ambianceEnabled
            let targetChase: Float = (playMusic && self.inChase && !self.inMenu) ? 1.0 : 0.0
            let targetMenu: Float = (playMusic && self.inMenu) ? 1.0 : 0.0

            self.lock.lock()
            for i in 0..<Int(frameCount) {
                self.rng = self.rng &* 6364136223846793005 &+ 1
                let white = Float(Int32(truncatingIfNeeded: self.rng >> 32)) / Float(Int32.max)
                self.lpWind = self.lpWind * 0.96 + white * 0.04
                self.lpSub = self.lpSub * 0.994 + white * 0.006

                self.chaseMix += (targetChase - self.chaseMix) * 0.00018
                self.menuMix += (targetMenu - self.menuMix) * 0.00012

                var mix: Float = 0
                if playMusic {
                    let bar = Int(self.timeSec / 4.0) & 3
                    let rFreq = self.menuRoots[bar]
                    let tFreq = self.menuThirds[bar]
                    self.padRootPh = (self.padRootPh + rFreq * dt).truncatingRemainder(dividingBy: 1.0)
                    self.padFifthPh = (self.padFifthPh + rFreq * 1.4983 * dt).truncatingRemainder(dividingBy: 1.0)
                    self.padThirdPh = (self.padThirdPh + tFreq * dt).truncatingRemainder(dividingBy: 1.0)

                    let organ = Float(sin(2.0 * .pi * self.padRootPh) * 0.42
                        + sin(4.0 * .pi * self.padRootPh) * 0.16
                        + sin(2.0 * .pi * self.padFifthPh) * 0.22
                        + sin(2.0 * .pi * self.padThirdPh) * 0.20)

                    let stepDur = self.menuMix > 0.35 ? 0.75 : 1.15
                    let stepPos = self.timeSec / stepDur
                    let stepIdx = Int(stepPos)
                    let stepFrac = Float(stepPos - Double(stepIdx))
                    let bFreq = self.menuBells[stepIdx & 15]
                    self.bellPh = (self.bellPh + bFreq * dt).truncatingRemainder(dividingBy: 1.0)
                    let bellEnv = min(1, stepFrac / 0.04) * min(1, (1 - stepFrac) / 0.08) * exp(-stepFrac * 3.1) * (0.28 + 0.58 * self.menuMix)
                    let bell = Float(sin(2.0 * .pi * self.bellPh) * 0.78 + sin(4.0 * .pi * self.bellPh) * 0.22) * bellEnv * 0.30

                    let gust: Float = 0.52 + 0.35 * Float(sin(self.timeSec * 0.58))
                    let baseMusic = (organ * 0.32 + bell + (self.lpWind * 0.22 + self.lpSub * 0.85) * gust * 0.34) * (1 - self.chaseMix * 0.76)
                    mix += baseMusic * 0.36

                    if self.chaseMix > 0.005 {
                        let cPos = self.timeSec * 3.1
                        let cIdx = Int(cPos)
                        let cFrac = Float(cPos - Double(cIdx))
                        self.chaseOstPh = (self.chaseOstPh + self.chaseBass[cIdx & 7] * dt).truncatingRemainder(dividingBy: 1.0)
                        let ostEnv = min(1, cFrac / 0.05) * min(1, (1 - cFrac) / 0.08) * exp(-cFrac * 2.5)
                        let ost = Float(sin(2.0 * .pi * self.chaseOstPh) * 0.52 + sin(4.0 * .pi * self.chaseOstPh) * 0.28) * ostEnv * 0.52

                        self.stab1Ph = (self.stab1Ph + 293.66 * dt).truncatingRemainder(dividingBy: 1.0)
                        self.stab2Ph = (self.stab2Ph + 415.30 * dt).truncatingRemainder(dividingBy: 1.0)
                        let stab = Float(sin(2.0 * .pi * self.stab1Ph) * 0.45 + sin(2.0 * .pi * self.stab2Ph) * 0.40) * ostEnv * 0.22

                        self.heartPh += 1.85 * Float(dt)
                        if self.heartPh >= 1 { self.heartPh -= 1 }
                        let lub: Float = self.heartPh < 0.16 ? exp(-self.heartPh * 24) : 0
                        self.lubPh += 46 * Float(dt)
                        if self.lubPh >= 1 { self.lubPh -= 1 }
                        let heart = Float(sin(2 * Double.pi * Double(self.lubPh))) * lub * 0.48
                        mix += (ost + stab + heart) * self.chaseMix * 0.42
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
                self.lpAntiChirp = self.lpAntiChirp * 0.36 + mix * 0.64
                ptr[i] = self.lpAntiChirp / (1 + abs(self.lpAntiChirp) * 0.65)
                self.timeSec += dt
            }
            self.lock.unlock()
            return noErr
        }

        engine.attach(src)
        engine.connect(src, to: engine.mainMixerNode, format: format)
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .default)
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
        var dry = [Float](repeating: 0, count: n)
        var lp: Float = 0
        var ph: Float = 0
        var r: UInt64 = UInt64(sfx.hashValue & 0x7FFFFFFF) + 17

        for i in 0..<n {
            let t = Float(Double(i) / sampleRate)
            let u = t / Float(dur)
            r = r &* 1664525 &+ 1013904223
            let noise = Float(Int32(truncatingIfNeeded: r >> 16)) / Float(Int32.max)
            lp = lp * 0.92 + noise * 0.08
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
            dry[i] = sample
        }

        var out = [Float](repeating: 0, count: n)
        var sLp: Float = 0
        for i in 0..<n {
            sLp = sLp * 0.36 + dry[i] * 0.64
            let edge = min(1, Float(i) / (Float(sampleRate) * 0.012)) * min(1, Float(n - 1 - i) / (Float(sampleRate) * 0.018))
            out[i] = sLp * edge * 0.75
        }
        return out
    }
}
