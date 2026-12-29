package desktop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.JPanel;

import simulation.FileSystemResourceProvider;
import simulation.League;
import simulation.PerfBenchmark;
import simulation.Team;
import simulation.TransferPortalView;

/** The user's side of the transfer portal window, and the team picker. */
public class DesktopTransferSummaryTest {

    private League league;

    @Before
    public void setUp() {
        league = new PerfBenchmark(new FileSystemResourceProvider(System.getProperty("user.dir"))).newLeague(9);
    }

    private static List<String> labels(Component c) {
        List<String> out = new ArrayList<>();
        if (c instanceof JLabel l && l.getText() != null) out.add(l.getText());
        if (c instanceof Container k) for (Component x : k.getComponents()) out.addAll(labels(x));
        return out;
    }

    private List<String> side() {
        JPanel page = Hud.page();
        TransferPortalDialog.fillYours(page, null, league, new TransferPortalView(league));
        return labels(page);
    }

    @Test
    public void emptyTransfers_showFriendlyCopy() {
        league.userTransfers = "";
        assertTrue(side().contains("Nobody left."));
        assertTrue(side().contains("Nobody joined."));
        league.userTransfers = null;
        assertTrue(side().contains("Nobody left."));
    }

    @Test
    public void settledTransfers_sayWhoLeftAndWhoCame() {
        league.userTransfers = "Transfers Out:\n\nQB Jane Doe, Jr  Ovr: 88 (State)\n\nRB Al Poe, So  Ovr: 71 (Stayed)\n\n"
                + "\n\nTransfers In:\n\nWR Lee Roe Sr Ovr: 80 (Tech)\n\n";
        List<String> text = side();
        assertTrue(text.toString(), text.indexOf("To State") == text.indexOf("Jane Doe") + 1);
        assertTrue(text.toString(), text.indexOf("Came back") == text.indexOf("Al Poe") + 1);
        assertTrue(text.toString(), text.indexOf("From Tech") == text.indexOf("Lee Roe") + 1);
        assertTrue(text.toString(), text.contains("88"));
    }

    @Test
    public void teamPicker_listsEverySchool_andReportsTheChoice() {
        List<Team> picked = new ArrayList<>();
        TeamPicker picker = new TeamPicker(league, picked::add, () -> { });
        assertNull(picker.selected());
        assertTrue(picker.teamList().getModel().getSize() > 0);
        picker.teamList().setSelectedIndex(0);
        assertNotNull(picker.selected());
        assertEquals(picker.selected(), picked.get(picked.size() - 1));
        for (int i = 1; i < picker.teamList().getModel().getSize(); i++) {
            assertTrue(picker.teamList().getModel().getElementAt(i - 1).getTeamPrestige()
                    >= picker.teamList().getModel().getElementAt(i).getTeamPrestige());
        }
    }
}
