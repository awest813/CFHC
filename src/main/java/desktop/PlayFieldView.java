package desktop;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;

import javax.accessibility.AccessibleContext;
import javax.swing.JComponent;
import javax.swing.Timer;

import desktop.scene.PlayScene;
import desktop.scene.PlayScene.Actor;
import simulation.Game;
import simulation.PlayRecord;
import simulation.Team;
import simulation.TeamColors;

/** A play seen from above: a dot for each player, the ball, and the lines that matter. It only draws a {@link PlayScene}. */
final class PlayFieldView extends JComponent {

    private static final Color GRASS = new Color(0x2E6B3A);
    private static final Color GRASS_DARK = new Color(0x2A6335);
    private static final Color CHALK = new Color(255, 255, 255, 150);
    private static final Color SCRIMMAGE = new Color(0x5AA9FF);
    static final Color TO_GAIN = new Color(0xFFD54A);
    private static final Color BALL = new Color(0x8A4B22);
    private static final Color DARK = new Color(0x0F172A);

    private final Game game;
    private final Color[] home;
    private final Color[] away;
    private PlayScene scene;
    private double time;
    private double speed = 1;
    private long last;
    private Runnable done;
    private Runnable onFrame = () -> { };
    private final Timer timer = new Timer(16, e -> tick());

    PlayFieldView(Game game) {
        this.game = game;
        home = colors(game.homeTeam, null);
        away = colors(game.awayTeam, home[0]);
        setPreferredSize(new Dimension(660, 430));
    }

    /** Fill, ring and letters of a side's dots: school colors that stand out from the grass and the other side. */
    static Color[] colors(Team team, Color taken) {
        Color[] choice = {TeamColors.primary(team.getAbbr()), TeamColors.secondary(team.getAbbr()), Color.WHITE, DARK};
        Color fill = null;
        for (Color c : choice) {
            if (fill == null && apart(c, GRASS) > 14_000 && (taken == null || apart(c, taken) > 60_000)) fill = c;
        }
        if (fill == null) fill = Color.WHITE;
        Color ring = null;
        for (Color c : choice) if (ring == null && apart(c, GRASS) > 14_000 && apart(c, fill) > 60_000) ring = c;
        if (ring == null) ring = light(fill) ? DARK : Color.WHITE;
        return new Color[]{fill, ring, light(fill) ? DARK : Color.WHITE};
    }

    static double apart(Color a, Color b) {
        int r = a.getRed() - b.getRed();
        int g = a.getGreen() - b.getGreen();
        int bl = a.getBlue() - b.getBlue();
        return 2 * r * r + 4 * g * g + 3 * bl * bl;
    }

    private static boolean light(Color c) {
        return 0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue() > 150;
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() { };
            accessibleContext.setAccessibleName("The play from above");
        }
        return accessibleContext;
    }

    /** Called after every frame. */
    void onFrame(Runnable action) {
        onFrame = action;
    }

    void play(PlayScene scene, double speed, Runnable done) {
        this.scene = scene;
        this.speed = speed;
        this.done = done;
        time = 0;
        last = System.nanoTime();
        timer.start();
        repaint();
    }

    /** Jumps to the end of the play. */
    void finish() {
        if (!timer.isRunning()) return;
        time = scene.seconds();
        over();
    }

    /** Stops without saying so. */
    void stop() {
        timer.stop();
        done = null;
    }

    void setSpeed(double speed) {
        this.speed = speed;
    }

    PlayRecord playing() {
        return scene == null ? null : scene.play();
    }

    double whistle() {
        return scene.whistle();
    }

    double time() {
        return time;
    }

    /** Shows one moment of a play, standing still. */
    void show(PlayScene scene, double time) {
        this.scene = scene;
        this.time = time;
        repaint();
    }

    private void tick() {
        long now = System.nanoTime();
        // A machine that stalls shows fewer frames, not a jump.
        time += Math.min(0.1, (now - last) / 1e9) * speed;
        last = now;
        if (time >= scene.seconds()) over();
        else {
            repaint();
            onFrame.run();
        }
    }

    private void over() {
        timer.stop();
        repaint();
        Runnable after = done;
        done = null;
        if (after != null) after.run();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Hud.smooth(g);
        g2.clip(new java.awt.geom.RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 12, 12));
        g2.setColor(GRASS_DARK);
        g2.fillRect(0, 0, getWidth(), getHeight());
        double scale = getHeight() / (PlayScene.WIDTH + 3);
        double wide = getWidth() / scale;
        double middle = scene == null ? 50 : camera();
        middle = wide >= 124 ? 50 : Math.max(-12 + wide / 2, Math.min(112 - wide / 2, middle));
        double left = middle - wide / 2;
        drawField(g2, left, scale);
        if (scene != null) drawPlay(g2, left, scale);
        g2.dispose();
    }

    /** Follows the ball without jerking: the middle of where it is about now. */
    private double camera() {
        double sum = 0;
        for (int i = -6; i <= 6; i++) sum += scene.ballX(Math.max(0, time + i * 0.1));
        return sum / 13;
    }

    private void drawField(Graphics2D g, double left, double s) {
        double top = 1.5 * s;
        double tall = PlayScene.WIDTH * s;
        for (int y = 0; y < 100; y += 10) {
            g.setColor(GRASS);
            g.fill(new Rectangle2D.Double((y - left) * s, top, 5 * s, tall));
        }
        endZone(g, game.awayTeam, -10, left, s, top, tall);
        endZone(g, game.homeTeam, 100, left, s, top, tall);
        g.setStroke(new BasicStroke(1));
        g.setColor(CHALK);
        for (int y = 0; y <= 100; y += 5) {
            double x = (y - left) * s;
            g.draw(new Line2D.Double(x, top, x, top + tall));
        }
        for (int y = 1; y < 100; y++) {
            double x = (y - left) * s;
            for (double at : new double[]{0.3, 20, PlayScene.WIDTH - 20.6, PlayScene.WIDTH - 0.9}) {
                g.draw(new Line2D.Double(x, top + at * s, x, top + (at + 0.6) * s));
            }
        }
        g.draw(new Rectangle2D.Double((-10 - left) * s, top, 120 * s, tall));
        g.setFont(DesktopTheme.font(Font.BOLD, (int) Math.max(11, 2.2 * s)));
        for (int y = 10; y < 100; y += 10) {
            String n = String.valueOf(Math.min(y, 100 - y));
            float x = (float) ((y - left) * s - g.getFontMetrics().stringWidth(n) / 2.0);
            g.drawString(n, x, (float) (top + 8 * s));
            g.drawString(n, x, (float) (top + tall - 6.5 * s));
        }
        g.setColor(TO_GAIN);
        g.setStroke(new BasicStroke((float) Math.max(2, 0.35 * s)));
        for (int x : new int[]{-10, 110}) {
            double at = (x - left) * s;
            g.draw(new Line2D.Double(at, top + (PlayScene.WIDTH / 2 - 3.08) * s, at, top + (PlayScene.WIDTH / 2 + 3.08) * s));
        }
    }

    private void endZone(Graphics2D g, Team team, int from, double left, double s, double top, double tall) {
        Color c = TeamColors.primary(team.getAbbr());
        g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 170));
        g.fill(new Rectangle2D.Double((from - left) * s, top, 10 * s, tall));
        Graphics2D turned = (Graphics2D) g.create();
        turned.translate((from + 5 - left) * s, top + tall / 2);
        turned.rotate(from < 0 ? -Math.PI / 2 : Math.PI / 2);
        turned.setFont(DesktopTheme.font(Font.BOLD, (int) (4.5 * s)));
        turned.setColor(new Color(255, 255, 255, 210));
        FontMetrics fm = turned.getFontMetrics();
        String name = team.getAbbr();
        turned.drawString(name, -fm.stringWidth(name) / 2f, (fm.getAscent() - fm.getDescent()) / 2f);
        turned.dispose();
    }

    private void drawPlay(Graphics2D g, double left, double s) {
        double top = 1.5 * s;
        PlayRecord p = scene.play();
        if (p.down() > 0) {
            line(g, PlayScene.fieldX(p, p.ballSpot()), SCRIMMAGE, left, s);
            if (p.ballSpot() + p.toGo() < 100) line(g, PlayScene.fieldX(p, p.ballSpot() + p.toGo()), TO_GAIN, left, s);
        }
        Actor with = scene.holder(time);
        double r = 1.05 * s;
        g.setFont(DesktopTheme.font(Font.BOLD, (int) Math.max(8, 0.95 * s)));
        java.util.List<Actor> order = new java.util.ArrayList<>(scene.actors());
        if (with != null) {
            // On top of the pile, so he is always seen.
            order.remove(with);
            order.add(with);
        }
        for (Actor a : order) {
            double x = (scene.x(a, time) - left) * s;
            double y = top + scene.y(a, time) * s;
            Color[] c = a.home() ? home : away;
            if (a == with) {
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Double(x - r * 1.35, y - r * 1.35, r * 2.7, r * 2.7));
            }
            g.setColor(c[1]);
            g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
            g.setColor(c[0]);
            g.fill(new Ellipse2D.Double(x - r * 0.82, y - r * 0.82, r * 1.64, r * 1.64));
            g.setColor(c[2]);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(a.position(), (float) (x - fm.stringWidth(a.position()) / 2.0), (float) (y + (fm.getAscent() - fm.getDescent()) / 2.0));
        }
        double bx = (scene.ballX(time) - left) * s;
        double by = top + scene.ballY(time) * s;
        double z = Math.max(0, scene.ballZ(time));
        if (with == null) {
            // Higher is bigger and further from its shadow.
            double size = s * (0.55 + Math.min(1.1, z * 0.07));
            g.setColor(new Color(0, 0, 0, 90));
            g.fill(new Ellipse2D.Double(bx - size * 0.8, by - size * 0.5, size * 1.6, size));
            double up = z * 0.35 * s;
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(bx - size - 1, by - up - size * 0.65 - 1, size * 2 + 2, size * 1.3 + 2));
            g.setColor(BALL);
            g.fill(new Ellipse2D.Double(bx - size, by - up - size * 0.65, size * 2, size * 1.3));
        } else if (with.player() != null) {
            String name = with.player().getInitialName();
            g.setFont(DesktopTheme.font(Font.BOLD, 12));
            FontMetrics fm = g.getFontMetrics();
            double w = fm.stringWidth(name) + 10;
            double x = Math.max(2, Math.min(getWidth() - w - 2, bx - w / 2));
            double y = by > getHeight() - 5 * s ? by - r * 1.6 - 18 : by + r * 1.6;
            g.setColor(new Color(0, 0, 0, 170));
            g.fill(new java.awt.geom.RoundRectangle2D.Double(x, y, w, 17, 8, 8));
            g.setColor(Color.WHITE);
            g.drawString(name, (float) x + 5, (float) y + 13);
        }
    }

    private void line(Graphics2D g, double at, Color color, double left, double s) {
        g.setColor(color);
        g.setStroke(new BasicStroke(2));
        double x = (at - left) * s;
        g.draw(new Line2D.Double(x, 1.5 * s, x, (1.5 + PlayScene.WIDTH) * s));
    }
}
