package com.nosferato.desktop;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import java.awt.Color;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Native 60 FPS Desktop Entry Point & PS1 Raycast Renderer for Windows, Linux, and macOS.
 */
public final class NosferatoDesktopMain extends JPanel {

    private final DesktopGameEngine engine = new DesktopGameEngine();
    private final Set<Integer> keys = new HashSet<>();
    private final List<ClickableRect> hitBoxes = new ArrayList<>();
    private Point lastDrag = null;
    private Point lastMouseMove = null;
    private Point pressOrigin = null;
    private boolean freeMouseLook = true;
    private long lastNs = System.nanoTime();
    private final BufferedImage titleArt;
    private final BufferedImage logoArt;

    private record ClickableRect(Rectangle rect, Runnable action) {}

    private static BufferedImage loadAsset(String path) {
        try (InputStream in = NosferatoDesktopMain.class.getResourceAsStream(path)) {
            return in != null ? ImageIO.read(in) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public NosferatoDesktopMain() {
        titleArt = loadAsset("/assets/img_manor_title_1796981845055.jpg");
        logoArt = loadAsset("/assets/ic_nosferato_logo_black_1797327927448.jpg");
        setBackground(new Color(0x09, 0x07, 0x0E));
        setPreferredSize(new Dimension(1280, 720));
        setFocusable(true);

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                keys.add(e.getKeyCode());
                handleKeyTap(e.getKeyCode());
            }

            @Override
            public void keyReleased(KeyEvent e) {
                keys.remove(e.getKeyCode());
            }
        });

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                lastDrag = e.getPoint();
                pressOrigin = e.getPoint();
                for (int i = hitBoxes.size() - 1; i >= 0; i--) {
                    ClickableRect cr = hitBoxes.get(i);
                    if (cr.rect.contains(e.getPoint())) {
                        cr.action.run();
                        return;
                    }
                }
                if (e.getButton() == MouseEvent.BUTTON2) {
                    freeMouseLook = !freeMouseLook;
                    lastMouseMove = e.getPoint();
                    return;
                }
                if (engine.screen == DesktopGameEngine.Screen.OPENING_CUTSCENE) {
                    engine.skipIntro();
                } else if (engine.screen == DesktopGameEngine.Screen.PLAYING) {
                    if (e.getButton() == MouseEvent.BUTTON3) {
                        engine.fireTranquilizer();
                    }
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (engine.screen == DesktopGameEngine.Screen.PLAYING && pressOrigin != null && e.getButton() == MouseEvent.BUTTON1) {
                    double moved = pressOrigin.distance(e.getPoint());
                    if (moved < 8.0) {
                        engine.interact();
                    }
                }
                pressOrigin = null;
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (engine.screen == DesktopGameEngine.Screen.PLAYING && lastDrag != null) {
                    int dx = e.getX() - lastDrag.x;
                    engine.playerYaw += dx * 0.0055f;
                    lastDrag = e.getPoint();
                    lastMouseMove = e.getPoint();
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                if (freeMouseLook && engine.screen == DesktopGameEngine.Screen.PLAYING) {
                    if (lastMouseMove != null) {
                        int dx = e.getX() - lastMouseMove.x;
                        if (Math.abs(dx) < 120) {
                            engine.playerYaw += dx * 0.0045f;
                        }
                    }
                    lastMouseMove = e.getPoint();
                } else {
                    lastMouseMove = e.getPoint();
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);

        Timer timer = new Timer(16, e -> {
            long now = System.nanoTime();
            float dt = Math.min(0.05f, (now - lastNs) / 1_000_000_000f);
            lastNs = now;

            float fwd = 0f, strafe = 0f, turn = 0f;
            if (keys.contains(KeyEvent.VK_W) || keys.contains(KeyEvent.VK_UP)) fwd += 1f;
            if (keys.contains(KeyEvent.VK_S) || keys.contains(KeyEvent.VK_DOWN)) fwd -= 1f;
            if (keys.contains(KeyEvent.VK_A)) strafe -= 1f;
            if (keys.contains(KeyEvent.VK_D)) strafe += 1f;
            if (keys.contains(KeyEvent.VK_Q) || keys.contains(KeyEvent.VK_LEFT)) turn -= 2.4f * dt;
            if (keys.contains(KeyEvent.VK_E) && engine.screen == DesktopGameEngine.Screen.PLAYING) {
                // E interacts on tap; Q/Arrows rotate
            }
            if (keys.contains(KeyEvent.VK_RIGHT)) turn += 2.4f * dt;
            boolean sprint = keys.contains(KeyEvent.VK_SHIFT);
            engine.update(dt, fwd, strafe, turn, sprint);
            repaint();
        });
        timer.start();
    }

    private void handleKeyTap(int code) {
        if (code == KeyEvent.VK_ESCAPE) {
            if (engine.screen == DesktopGameEngine.Screen.PLAYING) {
                engine.screen = DesktopGameEngine.Screen.PAUSED;
                engine.audio.play(DesktopAudio.Sfx.MENU_CLICK, 0.7f);
            } else if (engine.screen == DesktopGameEngine.Screen.PAUSED) {
                engine.screen = DesktopGameEngine.Screen.PLAYING;
                engine.audio.play(DesktopAudio.Sfx.MENU_CLICK, 0.7f);
            } else if (engine.screen == DesktopGameEngine.Screen.SETTINGS) {
                engine.screen = engine.returnScreen;
            }
            return;
        }
        if (engine.screen == DesktopGameEngine.Screen.OPENING_CUTSCENE && code == KeyEvent.VK_SPACE) {
            engine.skipIntro();
            return;
        }
        if (code == KeyEvent.VK_M) {
            freeMouseLook = !freeMouseLook;
            return;
        }
        if (engine.screen != DesktopGameEngine.Screen.PLAYING) return;
        switch (code) {
            case KeyEvent.VK_C, KeyEvent.VK_CONTROL -> engine.crouching = !engine.crouching;
            case KeyEvent.VK_F -> {
                engine.flashlightOn = !engine.flashlightOn;
                engine.audio.play(DesktopAudio.Sfx.MENU_CLICK, 0.5f);
            }
            case KeyEvent.VK_E, KeyEvent.VK_SPACE, KeyEvent.VK_ENTER -> engine.interact();
            case KeyEvent.VK_G -> engine.dropOrThrow();
            case KeyEvent.VK_R -> engine.fireTranquilizer();
            default -> {}
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        hitBoxes.clear();
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        DesktopLocalization.Bundle b = DesktopLocalization.of(engine.language);

        switch (engine.screen) {
            case FIRST_LAUNCH_SETUP -> drawFirstLaunchSetup(g2, w, h, b);
            case TITLE -> drawTitle(g2, w, h, b);
            case LOBBY -> drawLobby(g2, w, h, b);
            case SETTINGS -> drawSettings(g2, w, h, b);
            case OPENING_CUTSCENE -> drawOpeningCutscene(g2, w, h, b);
            case PLAYING -> drawGameplay(g2, w, h, b);
            case PAUSED -> {
                drawGameplay(g2, w, h, b);
                drawPauseOverlay(g2, w, h, b);
            }
            case CAPTURED -> drawCaptured(g2, w, h, b);
            case GAME_OVER -> drawEndScreen(g2, w, h, b, false);
            case ESCAPED -> drawEndScreen(g2, w, h, b, true);
        }
    }

    private void drawButton(Graphics2D g2, int x, int y, int bw, int bh, String text, Color bg, Color border, Runnable action) {
        g2.setColor(bg);
        g2.fillRoundRect(x, y, bw, bh, 14, 14);
        g2.setColor(border);
        g2.drawRoundRect(x, y, bw, bh, 14, 14);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        int tw = g2.getFontMetrics().stringWidth(text);
        g2.drawString(text, x + (bw - tw) / 2, y + bh / 2 + 6);
        hitBoxes.add(new ClickableRect(new Rectangle(x, y, bw, bh), action));
    }

    private void drawFirstLaunchSetup(Graphics2D g2, int w, int h, DesktopLocalization.Bundle b) {
        g2.setColor(new Color(0x09, 0x07, 0x0E));
        g2.fillRect(0, 0, w, h);

        g2.setColor(new Color(0xEE, 0x33, 0x44));
        g2.setFont(new Font(Font.SERIF, Font.BOLD, 34));
        String title = b.setupTitle();
        g2.drawString(title, (w - g2.getFontMetrics().stringWidth(title)) / 2, 72);

        g2.setColor(new Color(0xD8, 0xD0, 0xC8));
        g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
        String sub = b.setupSubtitle();
        g2.drawString(sub, (w - g2.getFontMetrics().stringWidth(sub)) / 2, 108);

        DesktopLocalization.Language[] langs = DesktopLocalization.Language.values();
        int cols = 4;
        int cellW = 190, cellH = 48, gap = 12;
        int startX = (w - (cols * cellW + (cols - 1) * gap)) / 2;
        int startY = 140;
        for (int i = 0; i < langs.length; i++) {
            DesktopLocalization.Language l = langs[i];
            int cx = startX + (i % cols) * (cellW + gap);
            int cy = startY + (i / cols) * (cellH + gap);
            boolean sel = l == engine.language;
            drawButton(g2, cx, cy, cellW, cellH, l.displayName,
                    sel ? new Color(0x77, 0x16, 0x24) : new Color(0x18, 0x14, 0x22),
                    sel ? new Color(0xFF, 0x66, 0x77) : new Color(0x44, 0x38, 0x55),
                    () -> engine.setLanguage(l));
        }

        int ambY = startY + 4 * (cellH + gap) + 26;
        g2.setColor(new Color(0xE8, 0xDC, 0xCE));
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        g2.drawString(b.audioLabel(), (w - g2.getFontMetrics().stringWidth(b.audioLabel())) / 2, ambY);

        drawButton(g2, w / 2 - 220, ambY + 18, 210, 48, b.audioOn(),
                engine.ambianceEnabled ? new Color(0x28, 0x52, 0x36) : new Color(0x18, 0x14, 0x22),
                engine.ambianceEnabled ? new Color(0x66, 0xE0, 0x88) : new Color(0x44, 0x38, 0x55),
                () -> { if (!engine.ambianceEnabled) engine.toggleAmbiance(); });
        drawButton(g2, w / 2 + 10, ambY + 18, 210, 48, b.audioOff(),
                !engine.ambianceEnabled ? new Color(0x62, 0x1E, 0x28) : new Color(0x18, 0x14, 0x22),
                !engine.ambianceEnabled ? new Color(0xFF, 0x77, 0x88) : new Color(0x44, 0x38, 0x55),
                () -> { if (engine.ambianceEnabled) engine.toggleAmbiance(); });

        g2.setColor(new Color(0xA8, 0xA0, 0xB8));
        g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        g2.drawString(b.sfxPreservedHint(), (w - g2.getFontMetrics().stringWidth(b.sfxPreservedHint())) / 2, ambY + 92);

        drawButton(g2, w / 2 - 150, ambY + 112, 300, 52, b.confirmContinue(),
                new Color(0x88, 0x19, 0x26), new Color(0xFF, 0x80, 0x8E),
                engine::confirmInitialSetup);
    }

    private void drawTitle(Graphics2D g2, int w, int h, DesktopLocalization.Bundle b) {
        g2.setColor(new Color(0x09, 0x07, 0x0E));
        g2.fillRect(0, 0, w, h);

        if (titleArt != null) {
            g2.drawImage(titleArt, 0, 0, w, h, null);
            g2.setColor(new Color(0x09, 0x06, 0x0E, 145));
            g2.fillRect(0, 0, w, h);
        } else {
            g2.setColor(new Color(0xAA, 0x18, 0x28, 70));
            g2.fillOval(w / 2 - 140, 60, 280, 280);
            g2.setColor(new Color(0x14, 0x0F, 0x1C));
            g2.fillPolygon(new int[]{w / 2 - 220, w / 2, w / 2 + 220}, new int[]{400, 170, 400}, 3);
        }
        if (logoArt != null) {
            g2.drawImage(logoArt, w / 2 - 72, 46, 144, 144, null);
        }

        g2.setColor(new Color(0xF0, 0x3B, 0x4C));
        g2.setFont(new Font(Font.SERIF, Font.BOLD, 44));
        g2.drawString(b.gameTitle(), (w - g2.getFontMetrics().stringWidth(b.gameTitle())) / 2, 236);

        g2.setColor(new Color(0xD5, 0xC8, 0xBE));
        g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
        g2.drawString(b.subtitle(), (w - g2.getFontMetrics().stringWidth(b.subtitle())) / 2, 276);

        drawButton(g2, w / 2 - 130, 340, 260, 52, b.play(),
                new Color(0x88, 0x19, 0x26), new Color(0xFF, 0x7A, 0x88),
                () -> { engine.audio.play(DesktopAudio.Sfx.MENU_CLICK, 0.8f); engine.screen = DesktopGameEngine.Screen.LOBBY; });
        drawButton(g2, w / 2 - 130, 410, 260, 48, b.settings(),
                new Color(0x1A, 0x15, 0x24), new Color(0x66, 0x55, 0x7A),
                () -> { engine.returnScreen = DesktopGameEngine.Screen.TITLE; engine.screen = DesktopGameEngine.Screen.SETTINGS; });
        drawButton(g2, w / 2 - 130, 476, 260, 48, b.quit(),
                new Color(0x1A, 0x15, 0x24), new Color(0x66, 0x55, 0x7A),
                () -> System.exit(0));
    }

    private void drawLobby(Graphics2D g2, int w, int h, DesktopLocalization.Bundle b) {
        g2.setColor(new Color(0x0D, 0x0A, 0x14));
        g2.fillRect(0, 0, w, h);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font(Font.SERIF, Font.BOLD, 34));
        g2.drawString(b.gameTitle(), (w - g2.getFontMetrics().stringWidth(b.gameTitle())) / 2, 110);

        DesktopLocalization.Difficulty[] diffs = DesktopLocalization.Difficulty.values();
        int bw = 170, gap = 14;
        int sx = (w - (diffs.length * bw + (diffs.length - 1) * gap)) / 2;
        for (int i = 0; i < diffs.length; i++) {
            DesktopLocalization.Difficulty d = diffs[i];
            boolean sel = d == engine.difficulty;
            drawButton(g2, sx + i * (bw + gap), 240, bw, 52,
                    DesktopLocalization.difficultyLabel(engine.language, d),
                    sel ? new Color(0x88, 0x19, 0x26) : new Color(0x1A, 0x15, 0x24),
                    sel ? new Color(0xFF, 0x80, 0x8E) : new Color(0x52, 0x44, 0x66),
                    () -> { engine.difficulty = d; engine.audio.play(DesktopAudio.Sfx.MENU_CLICK, 0.7f); });
        }

        drawButton(g2, w / 2 - 150, 350, 300, 56, b.startGame(),
                new Color(0x8F, 0x1C, 0x2A), new Color(0xFF, 0x8A, 0x98),
                engine::startNewGame);
        drawButton(g2, w / 2 - 110, 426, 220, 48, b.back(),
                new Color(0x1A, 0x15, 0x24), new Color(0x52, 0x44, 0x66),
                () -> engine.screen = DesktopGameEngine.Screen.TITLE);
    }

    private void drawSettings(Graphics2D g2, int w, int h, DesktopLocalization.Bundle b) {
        g2.setColor(new Color(0x0B, 0x09, 0x12));
        g2.fillRect(0, 0, w, h);

        g2.setColor(new Color(0xEE, 0x44, 0x55));
        g2.setFont(new Font(Font.SERIF, Font.BOLD, 32));
        g2.drawString(b.settings(), (w - g2.getFontMetrics().stringWidth(b.settings())) / 2, 74);

        DesktopLocalization.Language[] langs = DesktopLocalization.Language.values();
        int cols = 4, cellW = 190, cellH = 48, gap = 12;
        int sx = (w - (cols * cellW + (cols - 1) * gap)) / 2;
        for (int i = 0; i < langs.length; i++) {
            DesktopLocalization.Language l = langs[i];
            boolean sel = l == engine.language;
            drawButton(g2, sx + (i % cols) * (cellW + gap), 120 + (i / cols) * (cellH + gap), cellW, cellH, l.displayName,
                    sel ? new Color(0x77, 0x16, 0x24) : new Color(0x18, 0x14, 0x22),
                    sel ? new Color(0xFF, 0x66, 0x77) : new Color(0x44, 0x38, 0x55),
                    () -> engine.setLanguage(l));
        }

        drawButton(g2, w / 2 - 170, 400, 340, 50,
                engine.ambianceEnabled ? b.audioOn() : b.audioOff(),
                engine.ambianceEnabled ? new Color(0x28, 0x52, 0x36) : new Color(0x5A, 0x1E, 0x28),
                Color.LIGHT_GRAY,
                engine::toggleAmbiance);

        drawButton(g2, w / 2 - 120, 480, 240, 48, b.back(),
                new Color(0x1E, 0x18, 0x28), new Color(0x78, 0x66, 0x8E),
                () -> engine.screen = engine.returnScreen);
    }

    private void drawOpeningCutscene(Graphics2D g2, int w, int h, DesktopLocalization.Bundle b) {
        g2.setColor(new Color(0x06, 0x05, 0x0A));
        g2.fillRect(0, 0, w, h);
        String line = engine.introTimer < 3.0f ? b.introLine1()
                : (engine.introTimer < 6.0f ? b.introLine2() : b.introLine3());
        g2.setColor(new Color(0xE8, 0xDC, 0xD2));
        g2.setFont(new Font(Font.SERIF, Font.PLAIN, 24));
        g2.drawString(line, Math.max(40, (w - g2.getFontMetrics().stringWidth(line)) / 2), h / 2);

        drawButton(g2, w - 210, h - 76, 170, 48, "Skip [Space]",
                new Color(0x22, 0x1A, 0x2C), new Color(0x88, 0x66, 0x99),
                engine::skipIntro);
    }

    private void drawGameplay(Graphics2D g2, int w, int h, DesktopLocalization.Bundle b) {
        // Sky / ceiling and floor gradients
        g2.setColor(new Color(0x12, 0x0F, 0x1A));
        g2.fillRect(0, 0, w, h / 2);
        g2.setColor(new Color(0x1B, 0x16, 0x18));
        g2.fillRect(0, h / 2, w, h / 2);

        // Raycast 3D walls + doors in strips (60 FPS smooth PS1 aesthetic)
        int cols = Math.max(160, w / 4);
        int stripW = Math.max(1, (w + cols - 1) / cols);
        float fov = 1.05f;
        float lightReach = engine.flashlightOn ? 11.5f : 4.5f;
        int horizonOffset = engine.crouching ? -h / 12 : 0;

        float[] zBuffer = new float[cols];
        for (int i = 0; i < cols; i++) {
            float rayAngle = engine.playerYaw - fov * 0.5f + fov * (i / (float) cols);
            float dx = (float) Math.cos(rayAngle);
            float dz = (float) Math.sin(rayAngle);

            float dist = 0.05f;
            char hitTile = '.';
            while (dist < 18f) {
                float rx = engine.playerX + dx * dist;
                float rz = engine.playerZ + dz * dist;
                int gx = (int) Math.floor(rx);
                int gz = (int) Math.floor(rz);
                char ch = engine.tile(engine.floor, gx, gz);
                if (ch == '#') {
                    hitTile = '#';
                    break;
                }
                if (ch == 'D' || ch == 'M' || ch == 'E' || ch == 'W' || ch == 'S') {
                    DesktopGameEngine.Door d = engine.doorAt(engine.floor, gx, gz);
                    if (ch == 'W' || ch == 'S' || (d != null && !d.open)) {
                        hitTile = ch;
                        break;
                    }
                }
                dist += 0.04f;
            }
            float correctedDist = dist * (float) Math.cos(rayAngle - engine.playerYaw);
            zBuffer[i] = correctedDist;
            if (dist < 18f) {
                int wallH = Math.min(h * 2, (int) (h / Math.max(0.25f, correctedDist)));
                int top = h / 2 - wallH / 2 + horizonOffset;
                float shade = Math.max(0.08f, Math.min(1f, 1f - correctedDist / lightReach));
                Color base = switch (hitTile) {
                    case 'D' -> new Color(0x6E, 0x42, 0x26);
                    case 'M' -> new Color(0x3B, 0x62, 0x8A);
                    case 'E' -> new Color(0x8A, 0x4B, 0x22);
                    case 'W' -> new Color(0x52, 0x36, 0x24);
                    case 'S' -> new Color(0x62, 0x62, 0x70);
                    default -> switch (engine.floor) {
                        case 0 -> new Color(0x3B, 0x3D, 0x48);
                        case 2 -> new Color(0x5C, 0x23, 0x2B);
                        case 3 -> new Color(0x49, 0x35, 0x52);
                        default -> new Color(0x4E, 0x44, 0x3C);
                    };
                };
                g2.setColor(new Color(
                        (int) (base.getRed() * shade),
                        (int) (base.getGreen() * shade),
                        (int) (base.getBlue() * shade)
                ));
                g2.fillRect(i * stripW, top, stripW, wallH);
            }
        }

        // Draw enemies visible in FOV
        for (DesktopGameEngine.Enemy en : engine.enemies) {
            if (en.floor != engine.floor) continue;
            float dx = en.x - engine.playerX;
            float dz = en.z - engine.playerZ;
            float dist = (float) Math.hypot(dx, dz);
            if (dist < 0.25f || dist > 14f) continue;
            float rel = (float) Math.atan2(dz, dx) - engine.playerYaw;
            while (rel > Math.PI) rel -= (float) (Math.PI * 2);
            while (rel < -Math.PI) rel += (float) (Math.PI * 2);
            if (Math.abs(rel) < fov * 0.6f) {
                int sx = (int) ((0.5f + rel / fov) * w);
                int colIdx = Math.max(0, Math.min(cols - 1, sx / stripW));
                if (dist < zBuffer[colIdx] + 0.35f) {
                    int sprH = Math.min(h, (int) (h * 0.85f / dist));
                    int sprW = Math.max(16, sprH / 2);
                    int sy = h / 2 - sprH / 2 + horizonOffset + (en.tranquilizedTimer > 0f ? sprH / 3 : 0);
                    g2.setColor("NOSFERATU".equals(en.id) ? new Color(0x18, 0x10, 0x1C) : new Color(0x52, 0x26, 0x2A));
                    g2.fillRoundRect(sx - sprW / 2, sy, sprW, sprH, 10, 10);
                    // Glowing vampire/creature eyes
                    g2.setColor(en.tranquilizedTimer > 0f ? Color.GRAY : Color.RED);
                    g2.fillOval(sx - sprW / 5, sy + sprH / 6, Math.max(4, sprW / 6), Math.max(4, sprW / 6));
                    g2.fillOval(sx + sprW / 12, sy + sprH / 6, Math.max(4, sprW / 6), Math.max(4, sprW / 6));
                }
            }
        }

        // Draw items on floor
        for (DesktopGameEngine.WorldItem it : engine.items) {
            if (it.picked || it.floor != engine.floor) continue;
            float dx = it.x - engine.playerX;
            float dz = it.z - engine.playerZ;
            float dist = (float) Math.hypot(dx, dz);
            if (dist > 10f || dist < 0.2f) continue;
            float rel = (float) Math.atan2(dz, dx) - engine.playerYaw;
            while (rel > Math.PI) rel -= (float) (Math.PI * 2);
            while (rel < -Math.PI) rel += (float) (Math.PI * 2);
            if (Math.abs(rel) < fov * 0.55f) {
                int sx = (int) ((0.5f + rel / fov) * w);
                int sz = Math.max(8, (int) (36 / dist));
                g2.setColor(new Color(0xEE, 0xC8, 0x55));
                g2.fillOval(sx - sz / 2, h / 2 + sz + horizonOffset, sz, sz);
            }
        }

        // Hiding slats vignette
        if (engine.hiding) {
            g2.setColor(new Color(0, 0, 0, 195));
            g2.fillRect(0, 0, w / 3, h);
            g2.fillRect(w * 2 / 3, 0, w / 3, h);
        }

        // Crosshair
        g2.setColor(new Color(255, 255, 255, 175));
        g2.drawOval(w / 2 - 4, h / 2 - 4, 8, 8);

        // HUD Top Banner
        g2.setColor(new Color(0, 0, 0, 150));
        g2.fillRoundRect(16, 16, 330, 74, 12, 12);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        String floorLabel = switch (engine.floor) {
            case 0 -> b.floorBasement();
            case 1 -> b.floorMain();
            case 2 -> b.floorKings();
            default -> b.floorThird();
        };
        g2.drawString(b.dayLabel() + " " + engine.day + "/5  •  " + floorLabel, 28, 42);
        g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        g2.setColor(new Color(0xEC, 0xC4, 0x7A));
        g2.drawString((engine.carriedItem != null ? engine.carriedItem : "---") + "  |  Darts: " + engine.tranqDarts, 28, 68);

        // Controls footer
        g2.setColor(new Color(0, 0, 0, 145));
        g2.fillRoundRect(16, h - 44, w - 32, 30, 10, 10);
        g2.setColor(new Color(0xD8, 0xD2, 0xCC));
        g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        g2.drawString(b.controlsHint(), 28, h - 24);

        if (engine.toastTimer > 0f && !engine.toastText.isEmpty()) {
            g2.setColor(new Color(0x28, 0x10, 0x18, 220));
            int tw = g2.getFontMetrics().stringWidth(engine.toastText) + 40;
            g2.fillRoundRect((w - tw) / 2, 104, tw, 36, 12, 12);
            g2.setColor(new Color(0xFF, 0xE2, 0xB8));
            g2.drawString(engine.toastText, (w - tw) / 2 + 20, 127);
        }
    }

    private void drawPauseOverlay(Graphics2D g2, int w, int h, DesktopLocalization.Bundle b) {
        g2.setColor(new Color(0, 0, 0, 175));
        g2.fillRect(0, 0, w, h);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font(Font.SERIF, Font.BOLD, 34));
        g2.drawString(b.pauseTitle(), (w - g2.getFontMetrics().stringWidth(b.pauseTitle())) / 2, 190);

        drawButton(g2, w / 2 - 130, 250, 260, 50, b.resume(),
                new Color(0x88, 0x19, 0x26), Color.WHITE,
                () -> engine.screen = DesktopGameEngine.Screen.PLAYING);
        drawButton(g2, w / 2 - 130, 318, 260, 48, b.settings(),
                new Color(0x1E, 0x18, 0x28), Color.LIGHT_GRAY,
                () -> { engine.returnScreen = DesktopGameEngine.Screen.PAUSED; engine.screen = DesktopGameEngine.Screen.SETTINGS; });
        drawButton(g2, w / 2 - 130, 384, 260, 48, b.restart(),
                new Color(0x1E, 0x18, 0x28), Color.LIGHT_GRAY,
                engine::startNewGame);
    }

    private void drawCaptured(Graphics2D g2, int w, int h, DesktopLocalization.Bundle b) {
        g2.setColor(new Color(0x28, 0x05, 0x09));
        g2.fillRect(0, 0, w, h);
        g2.setColor(new Color(0xFF, 0x68, 0x74));
        g2.setFont(new Font(Font.SERIF, Font.BOLD, 34));
        String msg = b.caughtByLabel() + " " + DesktopLocalization.enemyName(engine.language, engine.caughtByEnemyId);
        g2.drawString(msg, (w - g2.getFontMetrics().stringWidth(msg)) / 2, h / 2);
    }

    private void drawEndScreen(Graphics2D g2, int w, int h, DesktopLocalization.Bundle b, boolean won) {
        g2.setColor(won ? new Color(0x0D, 0x18, 0x14) : new Color(0x14, 0x06, 0x09));
        g2.fillRect(0, 0, w, h);
        g2.setColor(won ? new Color(0x7E, 0xE8, 0xA8) : new Color(0xF0, 0x44, 0x55));
        g2.setFont(new Font(Font.SERIF, Font.BOLD, 34));
        String title = won ? b.victoryTitle() : b.gameOverTitle();
        g2.drawString(title, (w - g2.getFontMetrics().stringWidth(title)) / 2, 220);

        if (won && !engine.endingMessage.isEmpty()) {
            g2.setColor(Color.WHITE);
            g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
            g2.drawString(engine.endingMessage, (w - g2.getFontMetrics().stringWidth(engine.endingMessage)) / 2, 270);
        }

        drawButton(g2, w / 2 - 130, 340, 260, 52, b.tryAgain(),
                new Color(0x88, 0x19, 0x26), Color.WHITE,
                engine::startNewGame);
        drawButton(g2, w / 2 - 130, 412, 260, 48, b.back(),
                new Color(0x1A, 0x15, 0x24), Color.LIGHT_GRAY,
                () -> engine.screen = DesktopGameEngine.Screen.TITLE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Nosferato: Last Delivery");
            frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
            frame.getContentPane().setBackground(new Color(0x09, 0x07, 0x0E));
            NosferatoDesktopMain panel = new NosferatoDesktopMain();
            frame.add(panel);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    panel.engine.audio.shutdown();
                }
            });
            frame.setVisible(true);
            panel.requestFocusInWindow();
        });
    }
}
