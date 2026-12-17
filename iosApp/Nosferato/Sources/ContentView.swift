import SwiftUI

struct ContentView: View {
    @EnvironmentObject var engine: GameEngine

    var body: some View {
        let b = LocalizationManager.bundle(for: engine.language)
        ZStack {
            Color(red: 0.035, green: 0.027, blue: 0.055).ignoresSafeArea()
            switch engine.screen {
            case .firstLaunchSetup:
                FirstLaunchSetupView()
            case .title:
                TitleMenuView()
            case .lobby:
                LobbyMenuView()
            case .settings:
                SettingsMenuView()
            case .openingCutscene:
                ZStack {
                    Color.black.ignoresSafeArea()
                    VStack(spacing: 24) {
                        Spacer()
                        Text(engine.introTimer < 3 ? b.intro1 : (engine.introTimer < 6 ? b.intro2 : b.intro3))
                            .font(.title3)
                            .foregroundColor(.white)
                            .multilineTextAlignment(.center)
                            .padding()
                        Spacer()
                        HStack {
                            Spacer()
                            Button(action: engine.skipIntro) {
                                Text(b.skip)
                                    .frame(minWidth: 120, minHeight: 48)
                                    .background(Color.white.opacity(0.15))
                                    .foregroundColor(.white)
                                    .cornerRadius(10)
                            }.padding()
                        }
                    }
                }
            case .playing, .paused:
                ZStack {
                    ManorSceneView()
                        .ignoresSafeArea()
                        .gesture(
                            DragGesture(minimumDistance: 2)
                                .onChanged { val in
                                    let dx = Float(val.translation.width)
                                    let dy = Float(val.translation.height)
                                    if abs(dx) < 130 && abs(dy) < 130 {
                                        engine.playerYaw += dx * 0.00055
                                        engine.playerPitch = max(-0.6, min(0.6, engine.playerPitch - dy * 0.00035))
                                    }
                                }
                        )
                    GameplayHudOverlay(bundle: b)
                    if engine.screen == .paused {
                        PauseOverlayView(bundle: b)
                    }
                }
            case .captured:
                ZStack {
                    Color(red: 0.16, green: 0.02, blue: 0.03).ignoresSafeArea()
                    Text(engine.caughtByName).font(.largeTitle.bold()).foregroundColor(.red)
                }
            case .gameOver, .escaped:
                let won = engine.screen == .escaped
                ZStack {
                    (won ? Color(red: 0.05, green: 0.10, blue: 0.08) : Color(red: 0.09, green: 0.02, blue: 0.03)).ignoresSafeArea()
                    VStack(spacing: 18) {
                        Text(won ? b.victory : b.gameOver).font(.title.bold()).foregroundColor(won ? .green : .red)
                        Button(action: engine.startNewGame) {
                            Text(b.tryAgain).frame(width: 220, height: 50).background(Color.red).foregroundColor(.white).cornerRadius(12)
                        }
                        Button(action: { engine.screen = .title }) {
                            Text(b.back).frame(width: 180, height: 48).background(Color.white.opacity(0.12)).foregroundColor(.white).cornerRadius(10)
                        }
                    }
                }
            }
        }
    }
}

private struct GameplayHudOverlay: View {
    @EnvironmentObject var engine: GameEngine
    let bundle: LocalizedBundle

    var body: some View {
        VStack {
            HStack {
                Text("\(bundle.dayLabel) \(engine.day)/5")
                    .font(.headline)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(Color.black.opacity(0.55))
                    .foregroundColor(.white)
                    .cornerRadius(8)
                Spacer()
                Button(action: {
                    engine.clearInputs()
                    engine.screen = .paused
                }) {
                    Image(systemName: "pause.fill")
                        .frame(width: 48, height: 48)
                        .background(Color.black.opacity(0.6))
                        .foregroundColor(.white)
                        .clipShape(Circle())
                }
            }.padding()

            if engine.toastTimer > 0 && !engine.toastText.isEmpty {
                Text(engine.toastText)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 6)
                    .background(Color.black.opacity(0.7))
                    .foregroundColor(.yellow)
                    .cornerRadius(8)
            }

            Spacer()

            HStack(alignment: .bottom) {
                // Virtual Joystick
                ZStack {
                    Circle().fill(Color.white.opacity(0.12)).frame(width: 112, height: 112)
                    Circle().fill(Color.white.opacity(0.45)).frame(width: 44, height: 44)
                        .offset(x: CGFloat(engine.moveInputX * 32), y: CGFloat(-engine.moveInputY * 32))
                }
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onChanged { val in
                            let x = max(-1, min(1, Float(val.translation.width / 42)))
                            let y = max(-1, min(1, Float(-val.translation.height / 42)))
                            engine.moveInputX = x
                            engine.moveInputY = y
                        }
                        .onEnded { _ in
                            engine.moveInputX = 0
                            engine.moveInputY = 0
                        }
                )
                Spacer()
                HStack(spacing: 10) {
                    Button(action: { engine.crouching.toggle() }) {
                        Text(bundle.crouch).font(.caption.bold()).frame(minWidth: 56, minHeight: 48)
                            .background(engine.crouching ? Color.orange.opacity(0.7) : Color.black.opacity(0.6)).foregroundColor(.white).cornerRadius(10)
                    }
                    Button(action: { engine.flashlightOn.toggle() }) {
                        Text(bundle.light).font(.caption.bold()).frame(minWidth: 56, minHeight: 48)
                            .background(engine.flashlightOn ? Color.yellow.opacity(0.6) : Color.black.opacity(0.6)).foregroundColor(.white).cornerRadius(10)
                    }
                    Button(action: engine.dropItem) {
                        Text(bundle.drop).font(.caption.bold()).frame(minWidth: 56, minHeight: 48)
                            .background(Color.black.opacity(0.6)).foregroundColor(.white).cornerRadius(10)
                    }
                    Button(action: engine.fireTranquilizer) {
                        Text("\(bundle.fire) (\(engine.tranqDarts))").font(.caption.bold()).frame(minWidth: 68, minHeight: 48)
                            .background(Color.purple.opacity(0.6)).foregroundColor(.white).cornerRadius(10)
                    }
                    Button(action: engine.interact) {
                        Text(bundle.interact).font(.caption.bold()).frame(minWidth: 68, minHeight: 48)
                            .background(Color.red.opacity(0.8)).foregroundColor(.white).cornerRadius(10)
                    }
                }
            }.padding()
        }
    }
}

private struct PauseOverlayView: View {
    @EnvironmentObject var engine: GameEngine
    let bundle: LocalizedBundle

    var body: some View {
        ZStack {
            Color.black.opacity(0.72).ignoresSafeArea()
            VStack(spacing: 14) {
                Text(bundle.pause).font(.title.bold()).foregroundColor(.white)
                Button(action: { engine.screen = .playing }) {
                    Text(bundle.resume).frame(width: 220, height: 48).background(Color.red).foregroundColor(.white).cornerRadius(10)
                }
                Button(action: { engine.returnScreen = .paused; engine.screen = .settings }) {
                    Text(bundle.settings).frame(width: 220, height: 48).background(Color.white.opacity(0.15)).foregroundColor(.white).cornerRadius(10)
                }
                Button(action: { engine.screen = .title }) {
                    Text(bundle.back).frame(width: 220, height: 48).background(Color.white.opacity(0.15)).foregroundColor(.white).cornerRadius(10)
                }
            }
        }
    }
}
