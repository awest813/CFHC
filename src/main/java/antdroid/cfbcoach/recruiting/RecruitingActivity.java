package antdroid.cfbcoach.recruiting;

import android.content.Context;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import antdroid.cfbcoach.AndroidGameFlowManager;
import antdroid.cfbcoach.CfhcTheme;
import antdroid.cfbcoach.Dialogs;
import antdroid.cfbcoach.GameNavigation;
import antdroid.cfbcoach.LinesDialog;
import antdroid.cfbcoach.PlatformUiHelper;
import antdroid.cfbcoach.R;
import recruiting.RecruitingBoard;
import recruiting.RecruitingPlayerRecord;
import recruiting.RecruitingSessionData;
import simulation.IoStreams;
import simulation.LeagueSaveStorage;
import simulation.PlatformLog;
import simulation.SimulationFacade;
import ui.LineList;

/**
 * Signing day: the board, a scouting report under the prospect tapped, roster needs and the class so far.
 * Every scouting report and signing is written to {@link #PROGRESS_FILE}, so nothing is lost when Android
 * closes the app.
 */
public class RecruitingActivity extends AppCompatActivity {

    private static final String PROGRESS_FILE = "recruiting_progress.txt";

    RecruitingSessionData session;
    RecruitingBoard board;
    ProspectRows prospects;
    private AndroidGameFlowManager flow;
    private Spinner lists;
    private Spinner orders;
    private SwitchCompat onlySignable;
    private ArrayAdapter<String> listNames;
    private boolean askFirst = true;

    @Override
    protected void onCreate(Bundle saved) {
        int theme = GameNavigation.getTheme(getIntent(), GameNavigation.DEFAULT_THEME);
        CfhcTheme.apply(this, theme);
        super.onCreate(saved);
        setContentView(R.layout.activity_recruiting);
        PlatformUiHelper.applySafeInsets(this);
        setSupportActionBar(findViewById(R.id.toolbar));

        flow = new AndroidGameFlowManager(this, theme);
        session = SimulationFacade.prepareRecruitingSessionFromPayload(GameNavigation.getUserTeamInfo(this, getIntent()));
        board = new RecruitingBoard(session);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.rec_title, session.teamName));
        }
        String progress = readProgress();
        if (saved != null) session.restoreProgress(progress);

        lists = findViewById(R.id.spinnerRec);
        orders = findViewById(R.id.spinnerRecOrder);
        onlySignable = findViewById(R.id.filterSwitch);
        listNames = choices(lists, board.lists());
        List<String> orderNames = new ArrayList<>();
        for (RecruitingBoard.Order o : RecruitingBoard.Order.values()) orderNames.add(o.label);
        choices(orders, orderNames);
        onlySignable.setOnCheckedChangeListener((v, on) -> list(true));

        RecyclerView list = findViewById(R.id.recruitList);
        list.setLayoutManager(new LinearLayoutManager(this));
        prospects = new ProspectRows(this);
        list.setAdapter(prospects);

        findViewById(R.id.buttonRecRoster).setOnClickListener(v -> showClass());
        findViewById(R.id.buttonDoneRecruiting).setOnClickListener(v -> askToFinish());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                askToFinish();
            }
        });
        refresh();
        if (saved == null && session.canRestore(progress)) offerToResume(progress);
    }

    private ArrayAdapter<String> choices(Spinner spinner, List<String> names) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, new ArrayList<>(names));
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        PlatformUiHelper.avoidSpinnerDropdownFocus(spinner);
        spinner.setAdapter(adapter);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                list(true);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        return adapter;
    }

    // ---- drawing --------------------------------------------------------------------

    private void refresh() {
        text(R.id.textRecBudget, getString(R.string.rec_money, session.recruitingBudget));
        text(R.id.textRecSpots, String.valueOf(board.spotsLeft()));
        text(R.id.textRecSigned, String.valueOf(session.playersRecruited.size()));
        String competition = board.competitionLine();
        findViewById(R.id.textRecruitSummary).setVisibility(competition.isEmpty() ? View.GONE : View.VISIBLE);
        text(R.id.textRecruitSummary, competition);
        List<String> names = board.lists();
        listNames.setNotifyOnChange(false); // the choice stays, only the needs in the names change
        listNames.clear();
        listNames.addAll(names);
        listNames.notifyDataSetChanged();
        list(false);
    }

    /** @param fresh a different list: start at the top with every report closed */
    private void list(boolean fresh) {
        if (prospects == null) return;
        List<RecruitingBoard.Row> rows = board.rows(Math.max(0, lists.getSelectedItemPosition()),
                RecruitingBoard.Order.values()[Math.max(0, orders.getSelectedItemPosition())], onlySignable.isChecked());
        prospects.show(rows, fresh);
        findViewById(R.id.textRecruitEmpty).setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        if (fresh) ((RecyclerView) findViewById(R.id.recruitList)).scrollToPosition(0);
    }

    private void text(int id, CharSequence text) {
        ((TextView) findViewById(id)).setText(text);
    }

    /** Five gold stars, the unearned ones dimmed. */
    static CharSequence stars(Context context, int stars) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (int i = 0; i < 5; i++) sb.append(i < stars ? '\u2605' : '\u2606');
        if (stars < 5) {
            sb.setSpan(new android.text.style.ForegroundColorSpan(ContextCompat.getColor(context, R.color.cf_text_muted)),
                    Math.max(0, stars), 5, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return sb;
    }

    // ---- what the coach does ------------------------------------------------------------

    void scout(RecruitingPlayerRecord r) {
        if (!session.scoutPlayer(r)) return;
        saveProgress();
        refresh();
    }

    void sign(RecruitingPlayerRecord r) {
        if (!askFirst) {
            signNow(r);
            return;
        }
        Dialogs.show(Dialogs.builder(this)
                .setTitle(R.string.rec_sign_title)
                .setMessage(board.signQuestion(r))
                .setPositiveButton(R.string.rec_sign, (d, w) -> signNow(r))
                .setNeutralButton(R.string.rec_sign_stop_asking, (d, w) -> {
                    askFirst = false;
                    signNow(r);
                })
                .setNegativeButton(R.string.action_cancel, null)
                .create());
    }

    void signNow(RecruitingPlayerRecord r) {
        String blocked = session.signingBlockReason(r);
        if (blocked != null) {
            PlatformUiHelper.snack(this, blocked + ".");
            return;
        }
        session.recruitPlayer(r);
        saveProgress();
        refresh();
        String lost = board.lostNotice();
        PlatformUiHelper.snack(this, getString(R.string.rec_signed_notice, r.name()) + (lost == null ? "" : " " + lost));
    }

    private void askToFinish() {
        Dialogs.show(Dialogs.builder(this)
                .setTitle(R.string.rec_finish_title)
                .setMessage(board.finishQuestion())
                .setPositiveButton(R.string.rec_finish, (d, w) -> {
                    flow.finishRecruiting(session.buildRecruitsSaveData());
                    deleteFile(PROGRESS_FILE);
                })
                .setNegativeButton(R.string.rec_keep_going, null)
                .create());
    }

    private void showClass() {
        new LinesDialog(this, getString(R.string.rec_class_title))
                .subtitle(board.classLine())
                .page(getString(R.string.rec_page_needs), this::needLines)
                .page(getString(R.string.rec_page_class), this::classLines)
                .show();
    }

    private List<LineList.Line> needLines() {
        List<LineList.Line> lines = new ArrayList<>();
        for (RecruitingBoard.Need n : board.needs()) {
            lines.add(new LineList.Line(n.position(), n.title(), n.best().isEmpty() ? getString(R.string.rec_have, n.have())
                    : getString(R.string.rec_have_best, n.have(), n.best()), n.text(), n.needed() > 0, false, null));
        }
        return lines;
    }

    private List<LineList.Line> classLines() {
        List<LineList.Line> lines = new ArrayList<>();
        for (RecruitingPlayerRecord r : session.playersRecruited) {
            lines.add(new LineList.Line(r.position(), r.name(), RecruitingBoard.line(r), "\u2605 " + r.stars(), false, false, null));
        }
        if (lines.isEmpty()) lines.add(LineList.Line.note(board.classLine() + "."));
        return lines;
    }

    // ---- progress ---------------------------------------------------------------------------

    /** The app was closed on an earlier visit to this board: carry on, or sign a class from scratch. */
    private void offerToResume(String progress) {
        AlertDialog dialog = Dialogs.builder(this)
                .setTitle(R.string.rec_resume_title)
                .setMessage(R.string.rec_resume_message)
                .setPositiveButton(R.string.rec_resume, (d, w) -> {
                    session.restoreProgress(progress);
                    refresh();
                })
                .setNegativeButton(R.string.rec_start_over, (d, w) -> deleteFile(PROGRESS_FILE))
                .create();
        dialog.setCancelable(false);
        Dialogs.show(dialog);
    }

    private void saveProgress() {
        LeagueSaveStorage.writeAtomically(new File(getFilesDir(), PROGRESS_FILE),
                session.progress().getBytes(StandardCharsets.UTF_8));
    }

    private String readProgress() {
        File file = new File(getFilesDir(), PROGRESS_FILE);
        if (!file.isFile()) return "";
        try (FileInputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            IoStreams.copy(in, out);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            PlatformLog.e("RecruitingActivity", "Could not read recruiting progress", ex);
            return "";
        }
    }
}
