package desktop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JLabel;

import positions.Player;
import simulation.FileSystemResourceProvider;
import simulation.League;
import simulation.PerfBenchmark;

public class PlayerCardTest {

    private static void labels(Component c, List<String> out) {
        if (c instanceof JLabel l && l.getText() != null) out.add(l.getText().replaceAll("<[^>]+>", ""));
        if (c instanceof Container k) for (Component x : k.getComponents()) labels(x, out);
    }

    @Test
    public void everyPlayerHasACard_withEachRatingOnce() {
        League league = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(5);
        for (Player p : league.userTeam.getAllPlayers()) {
            List<String> text = new ArrayList<>();
            labels(PlayerDetailView.page(p), text);
            assertTrue(p.name, text.contains(p.name));
            for (String rating : List.of(p.getPlayerRatings().split(",")[0], "Awareness", "Character", "Durability")) {
                assertEquals(p.position + " " + rating, 1, text.stream().filter(rating::equals).count());
            }
            assertTrue(text.toString(), text.contains("No games played yet."));
            assertEquals(PlayerDetailView.potentialShown(p), text.contains("Potential"));
        }
    }

    @Test
    public void status_saysHowLong() {
        League league = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(5);
        Player p = league.userTeam.getAllPlayers().get(0);
        assertEquals("Active", PlayerDetailView.status(p));
        p.isSuspended = true;
        p.weeksSuspended = 1;
        assertEquals("Suspended, 1 week left", PlayerDetailView.status(p));
        p.isSuspended = false;
        p.injury = new simulation.Injury(3, "Broken hand", p);
        assertEquals("Broken hand, 3 weeks left", PlayerDetailView.status(p));
        p.isInjured = false;
        assertEquals("Broken hand, playing hurt", PlayerDetailView.status(p));
    }
}
