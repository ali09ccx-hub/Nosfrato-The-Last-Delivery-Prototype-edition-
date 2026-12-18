import SwiftUI

struct FirstLaunchSetupView: View {
    @EnvironmentObject var engine: GameEngine

    var body: some View {
        let b = LocalizationManager.bundle(for: engine.language)
        ZStack {
            Color(red: 0.035, green: 0.027, blue: 0.055).ignoresSafeArea()
            ScrollView {
                VStack(spacing: 14) {
                    Text(b.setupTitle)
                        .font(.title.bold())
                        .foregroundColor(.red)
                    Text(b.setupSubtitle)
                        .font(.subheadline)
                        .foregroundColor(.gray)

                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 4), spacing: 8) {
                        ForEach(GameLanguage.allCases) { lang in
                            Button(action: { engine.setLanguage(lang) }) {
                                Text(lang.displayName)
                                    .font(.caption.bold())
                                    .frame(maxWidth: .infinity, minHeight: 48)
                                    .background(engine.language == lang ? Color.red.opacity(0.6) : Color.white.opacity(0.08))
                                    .foregroundColor(.white)
                                    .cornerRadius(10)
                            }
                        }
                    }

                    Text(b.audioLabel).font(.headline).foregroundColor(.white)
                    HStack(spacing: 12) {
                        Button(action: { if !engine.ambianceEnabled { engine.toggleAmbiance() } }) {
                            Text(b.audioOn)
                                .frame(maxWidth: .infinity, minHeight: 48)
                                .background(engine.ambianceEnabled ? Color.green.opacity(0.5) : Color.white.opacity(0.08))
                                .foregroundColor(.white)
                                .cornerRadius(10)
                        }
                        Button(action: { if engine.ambianceEnabled { engine.toggleAmbiance() } }) {
                            Text(b.audioOff)
                                .frame(maxWidth: .infinity, minHeight: 48)
                                .background(!engine.ambianceEnabled ? Color.red.opacity(0.5) : Color.white.opacity(0.08))
                                .foregroundColor(.white)
                                .cornerRadius(10)
                        }
                    }

                    Text(b.sfxHint).font(.caption).foregroundColor(.gray)

                    Button(action: engine.confirmInitialSetup) {
                        Text(b.confirmContinue)
                            .font(.headline)
                            .frame(maxWidth: 320, minHeight: 50)
                            .background(Color.red)
                            .foregroundColor(.white)
                            .cornerRadius(12)
                    }
                }
                .padding()
            }
        }
        .environment(\.layoutDirection, engine.language.isRTL ? .rightToLeft : .leftToRight)
    }
}

struct TitleMenuView: View {
    @EnvironmentObject var engine: GameEngine

    private var manorCoverImage: UIImage? {
        UIImage(named: "img_manor_title_1796981845055.jpg")
    }

    private var emblemLogoImage: UIImage? {
        UIImage(named: "ic_nosferato_logo_black_1797327927448.jpg")
    }

    var body: some View {
        let b = LocalizationManager.bundle(for: engine.language)
        ZStack {
            Color(red: 0.035, green: 0.027, blue: 0.055).ignoresSafeArea()
            if let cover = manorCoverImage {
                Image(uiImage: cover)
                    .resizable()
                    .scaledToFill()
                    .ignoresSafeArea()
                    .opacity(0.45)
            }
            VStack(spacing: 14) {
                if let logo = emblemLogoImage {
                    Image(uiImage: logo)
                        .resizable()
                        .scaledToFit()
                        .frame(width: 96, height: 96)
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                }
                Text(b.title).font(.largeTitle.bold()).foregroundColor(.red)
                Text(b.subtitle).font(.subheadline).foregroundColor(.gray)
                Button(action: { engine.audio.play(.menuClick); engine.screen = .lobby }) {
                    Text(b.play).frame(width: 240, height: 50).background(Color.red).foregroundColor(.white).cornerRadius(12)
                }
                Button(action: { engine.returnScreen = .title; engine.screen = .settings }) {
                    Text(b.settings).frame(width: 240, height: 48).background(Color.white.opacity(0.12)).foregroundColor(.white).cornerRadius(12)
                }
            }
        }
        .environment(\.layoutDirection, engine.language.isRTL ? .rightToLeft : .leftToRight)
    }
}

struct LobbyMenuView: View {
    @EnvironmentObject var engine: GameEngine

    var body: some View {
        let b = LocalizationManager.bundle(for: engine.language)
        ZStack {
            Color(red: 0.05, green: 0.04, blue: 0.08).ignoresSafeArea()
            VStack(spacing: 18) {
                Text(b.title).font(.title.bold()).foregroundColor(.white)
                HStack(spacing: 10) {
                    ForEach(DifficultyLevel.allCases) { diff in
                        Button(action: { engine.difficulty = diff; engine.audio.play(.menuClick) }) {
                            Text(diff.label(for: engine.language))
                                .frame(minWidth: 100, minHeight: 48)
                                .background(engine.difficulty == diff ? Color.red : Color.white.opacity(0.1))
                                .foregroundColor(.white)
                                .cornerRadius(10)
                        }
                    }
                }
                Button(action: engine.startNewGame) {
                    Text(b.start).font(.headline).frame(width: 260, height: 52).background(Color.red).foregroundColor(.white).cornerRadius(12)
                }
                Button(action: { engine.screen = .title }) {
                    Text(b.back).frame(width: 180, height: 48).background(Color.white.opacity(0.1)).foregroundColor(.white).cornerRadius(10)
                }
            }
        }
        .environment(\.layoutDirection, engine.language.isRTL ? .rightToLeft : .leftToRight)
    }
}

struct SettingsMenuView: View {
    @EnvironmentObject var engine: GameEngine

    var body: some View {
        let b = LocalizationManager.bundle(for: engine.language)
        ZStack {
            Color(red: 0.04, green: 0.03, blue: 0.07).ignoresSafeArea()
            ScrollView {
                VStack(spacing: 14) {
                    Text(b.settings).font(.title.bold()).foregroundColor(.red)
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 4), spacing: 8) {
                        ForEach(GameLanguage.allCases) { lang in
                            Button(action: { engine.setLanguage(lang) }) {
                                Text(lang.displayName)
                                    .font(.caption.bold())
                                    .frame(maxWidth: .infinity, minHeight: 48)
                                    .background(engine.language == lang ? Color.red.opacity(0.6) : Color.white.opacity(0.08))
                                    .foregroundColor(.white)
                                    .cornerRadius(10)
                            }
                        }
                    }
                    Button(action: engine.toggleAmbiance) {
                        Text(engine.ambianceEnabled ? b.audioOn : b.audioOff)
                            .frame(width: 260, height: 48)
                            .background(engine.ambianceEnabled ? Color.green.opacity(0.5) : Color.red.opacity(0.4))
                            .foregroundColor(.white)
                            .cornerRadius(10)
                    }
                    Button(action: { engine.screen = engine.returnScreen }) {
                        Text(b.back).frame(width: 200, height: 48).background(Color.white.opacity(0.12)).foregroundColor(.white).cornerRadius(10)
                    }
                }.padding()
            }
        }
        .environment(\.layoutDirection, engine.language.isRTL ? .rightToLeft : .leftToRight)
    }
}
