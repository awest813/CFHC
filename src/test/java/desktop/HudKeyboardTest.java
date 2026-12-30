package desktop;

import org.junit.Test;

import java.awt.event.ActionEvent;

import javax.swing.JPanel;
import javax.swing.KeyStroke;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Rows that answer a click must answer the keyboard too, and say what they are. */
public class HudKeyboardTest {

    @Test
    public void aLinkRow_worksWithoutAMouse() {
        int[] runs = {0};
        JPanel row = Hud.linkRow(Hud.row("1"), Hud.wrapped("Depth chart & more", 100, DesktopTheme.textPrimary()), null, "Open it", () -> runs[0]++);
        assertTrue(row.isFocusable());
        for (String key : new String[]{"ENTER", "SPACE"}) {
            Object name = row.getInputMap().get(KeyStroke.getKeyStroke(key));
            assertNotNull(key, name);
            row.getActionMap().get(name).actionPerformed(new ActionEvent(row, 0, ""));
        }
        assertEquals(2, runs[0]);
        assertEquals("1, Depth chart & more", row.getAccessibleContext().getAccessibleName());
        assertEquals("Open it", row.getAccessibleContext().getAccessibleDescription());
    }
}
