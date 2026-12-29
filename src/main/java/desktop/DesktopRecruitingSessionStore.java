package desktop;

import recruiting.RecruitingSessionData;
import simulation.IoStreams;
import simulation.League;
import simulation.LeagueSaveStorage;
import simulation.PlatformLog;
import simulation.SimulationFacade;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * The open recruiting board on signing day. Its progress is kept in a file beside the league save
 * and written with it, so the two always tell the same story.
 */
final class DesktopRecruitingSessionStore {
    private static final String TAG = "DesktopRecruitingSessionStore";

    private RecruitingSessionData session;

    /** The open board, or null outside signing day. */
    RecruitingSessionData session() {
        return session;
    }

    static File progressFile(File leagueSave) {
        return new File(leagueSave.getAbsolutePath() + ".recruiting");
    }

    /** Opens the user's board if it is not open yet, with what was signed when {@code leagueSave} was written. */
    RecruitingSessionData open(League league, File leagueSave) {
        if (session != null) return session;
        session = SimulationFacade.prepareRecruitingSession(league.userTeam);
        File file = leagueSave == null ? null : progressFile(leagueSave);
        if (file != null && file.isFile()) {
            // java.nio.file would fail Android's lint, which checks this file too.
            try (InputStream in = new FileInputStream(file)) {
                ByteArrayOutputStream text = new ByteArrayOutputStream();
                IoStreams.copy(in, text);
                session.restoreProgress(new String(text.toByteArray(), StandardCharsets.UTF_8));
            } catch (IOException ex) {
                PlatformLog.w(TAG, "Could not read recruiting progress: " + ex.getMessage());
            }
        }
        return session;
    }

    /** Signing day is over. The progress file stays until the league is saved again: the save beside it still needs it. */
    void close() {
        session = null;
    }

    /** Call after the league was written to {@code leagueSave}. @return false when the progress could not be written */
    boolean saved(File leagueSave) {
        File file = progressFile(leagueSave);
        if (session != null) return LeagueSaveStorage.writeAtomically(file, session.progress().getBytes(StandardCharsets.UTF_8));
        if (file.isFile() && !file.delete()) PlatformLog.w(TAG, "Could not delete " + file.getAbsolutePath());
        return true;
    }
}
