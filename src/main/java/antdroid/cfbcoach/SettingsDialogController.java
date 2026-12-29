package antdroid.cfbcoach;

import android.app.Activity;
import androidx.appcompat.app.AlertDialog;
import android.content.DialogInterface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.View;
import android.view.ViewGroup;
import androidx.core.content.ContextCompat;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import simulation.FcsPromotionMode;
import simulation.League;
import simulation.LeagueRule;
import simulation.LeagueSettingsOptions;
import simulation.PlayoffFormat;

import java.util.EnumMap;
import java.util.Map;

/**
 * Controller for the League Settings dialog (parity with desktop {@code SettingsDialog}).
 */
public final class SettingsDialogController {

    private SettingsDialogController() {
    }

    public static void show(final MainActivity activity, final League simLeague) {
        show(activity, simLeague, false);
    }

    public static void showCareerSetup(final MainActivity activity, final League simLeague) {
        show(activity, simLeague, true);
    }

    private static void show(final MainActivity activity, final League simLeague, final boolean isNewGameSetup) {
        AlertDialog.Builder builder = Dialogs.builder(activity);
        String title = isNewGameSetup ? (simLeague.getYear() + " Head Coach Career Setup")
                : activity.getString(R.string.league_settings_title);
        builder.setTitle(title)
                .setView(activity.getLayoutInflater().inflate(R.layout.settings_menu, null, false));
        final AlertDialog dialog = builder.create(); dialog.setCancelable(false);
        PlatformUiHelper.showImmersive(dialog);

        final TextView footerHint = dialog.findViewById(R.id.textSettingsFooterHint);
        if (footerHint != null) {
            footerHint.setVisibility(isNewGameSetup ? View.GONE : View.VISIBLE);
        }

        final LeagueSettingsOptions now = LeagueSettingsOptions.fromLeague(simLeague);
        final Map<LeagueRule, CheckBox> boxes = new EnumMap<>(LeagueRule.class);
        for (LeagueRule rule : LeagueRule.values()) {
            CheckBox box = dialog.findViewById(boxId(rule));
            box.setChecked(rule.isOn(now));
            String locked = isNewGameSetup ? null : rule.lockedReason(simLeague);
            box.setEnabled(locked == null);
            describe(box, rule.title, locked == null ? rule.detail : rule.detail + " " + locked);
            boxes.put(rule, box);
        }
        final CheckBox checkboxRealignment = boxes.get(LeagueRule.REALIGNMENT);
        final CheckBox checkboxAdvRealignment = boxes.get(LeagueRule.WIDE_REALIGNMENT);
        final CheckBox checkboxProRelegation = boxes.get(LeagueRule.PROMOTION);
        if (!isNewGameSetup) {
            // Mid-career the league converts through its own button, which redraws the season.
            row(checkboxProRelegation).setVisibility(View.GONE);
            if (simLeague.enableUnivProRel) {
                row(checkboxRealignment).setVisibility(View.GONE);
                row(checkboxAdvRealignment).setVisibility(View.GONE);
            }
        }

        final Spinner spinnerPlayoff = dialog.findViewById(R.id.spinnerPlayoffFormat);
        bindPlayoffFormat(activity, spinnerPlayoff, dialog.findViewById(R.id.textPlayoffFormatDetail), now.playoffFormat,
                isNewGameSetup ? null : PlayoffFormat.lockedReason(simLeague));

        // FCS promotion: none / capped / unlimited, with the cap row shown only when capped.
        final View rowFcsPromotion = dialog.findViewById(R.id.rowFcsPromotion);
        final View rowFcsPromotionCap = dialog.findViewById(R.id.rowFcsPromotionCap);
        final Spinner spinnerFcsPromotion = dialog.findViewById(R.id.spinnerFcsPromotion);
        final Spinner spinnerFcsPromotionCap = dialog.findViewById(R.id.spinnerFcsPromotionCap);
        final TextView textFcsPromotionCap = dialog.findViewById(R.id.textFcsPromotionCap);
        final FcsPromotionMode[] fcsModes = FcsPromotionMode.values();
        if (spinnerFcsPromotion != null && spinnerFcsPromotionCap != null) {
            String[] modeLabels = new String[fcsModes.length];
            for (int i = 0; i < fcsModes.length; i++) {
                modeLabels[i] = fcsModes[i].label();
            }
            ArrayAdapter<String> modeAdapter = new ArrayAdapter<>(activity,
                    android.R.layout.simple_spinner_item, modeLabels);
            modeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spinnerFcsPromotion.setAdapter(modeAdapter);
            FcsPromotionMode currentMode = simLeague.fcsPromotionMode != null
                    ? simLeague.fcsPromotionMode
                    : FcsPromotionMode.UNLIMITED;
            spinnerFcsPromotion.setSelection(currentMode.ordinal());

            int maxCap = LeagueSettingsOptions.MAX_FCS_PROMOTION_CAP;
            String[] capLabels = new String[maxCap];
            for (int i = 0; i < maxCap; i++) {
                capLabels[i] = String.valueOf(i + 1);
            }
            ArrayAdapter<String> capAdapter = new ArrayAdapter<>(activity,
                    android.R.layout.simple_spinner_item, capLabels);
            capAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spinnerFcsPromotionCap.setAdapter(capAdapter);
            spinnerFcsPromotionCap.setSelection(Math.max(1, Math.min(maxCap, simLeague.fcsPromotionCap)) - 1);
            if (textFcsPromotionCap != null && simLeague.fcsPromotionsUsed > 0) {
                textFcsPromotionCap.setText(activity.getString(R.string.settings_fcs_promotion_cap)
                        + " \u00b7 " + simLeague.fcsPromotionsUsed + " used");
            }
        }

        if (isNewGameSetup) {
            final TextView textSettingsSublead = dialog.findViewById(R.id.textSettingsSublead);
            if (textSettingsSublead != null) textSettingsSublead.setText(R.string.settings_sublead_setup);
        } else {
            // In-season: the header card was left blank (only setup filled it in).
            final TextView textSettingsSublead = dialog.findViewById(R.id.textSettingsSublead);
            if (textSettingsSublead != null) textSettingsSublead.setText(R.string.settings_sublead_season);
        }

        // Lower-division schools only move up under wider realignment.
        final Runnable syncFcs = () -> {
            boolean on = checkboxAdvRealignment.isChecked();
            boolean capped = spinnerFcsPromotion.getSelectedItemPosition() == FcsPromotionMode.CAPPED.ordinal();
            rowFcsPromotion.setVisibility(on ? View.VISIBLE : View.GONE);
            rowFcsPromotionCap.setVisibility(on && capped ? View.VISIBLE : View.GONE);
        };
        checkboxAdvRealignment.setOnCheckedChangeListener((view, on) -> syncFcs.run());
        spinnerFcsPromotion.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                syncFcs.run();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        syncFcs.run();

        checkboxAdvRealignment.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                activity.uiSounds().play(simulation.AudioEvent.UI_TOGGLE);
                if (checkboxAdvRealignment.isChecked()) {
                    checkboxProRelegation.setChecked(false);
                    checkboxRealignment.setChecked(true);
                }
            }
        });

        checkboxRealignment.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                activity.uiSounds().play(simulation.AudioEvent.UI_TOGGLE);
                if (checkboxRealignment.isChecked()) {
                    checkboxProRelegation.setChecked(false);
                } else {
                    checkboxAdvRealignment.setChecked(false);
                }
            }
        });

        checkboxProRelegation.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                activity.uiSounds().play(simulation.AudioEvent.UI_TOGGLE);
                if (checkboxProRelegation.isChecked()) {
                    checkboxRealignment.setChecked(false);
                    checkboxAdvRealignment.setChecked(false);
                }
            }
        });

        // Sound section: background-music toggle. Set state before attaching
        // the listener so initialization doesn't click.
        final CheckBox checkboxMusic = dialog.findViewById(R.id.checkboxMusic);
        if (checkboxMusic != null) {
            checkboxMusic.setChecked(!activity.soundtrack().isMuted());
            checkboxMusic.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    activity.soundtrack().setMuted(!isChecked);
                    activity.getSharedPreferences("cfhc_home", Activity.MODE_PRIVATE)
                            .edit().putBoolean("cfhc_audio_bgm_muted", !isChecked).apply();
                    activity.uiSounds().play(simulation.AudioEvent.UI_TOGGLE);
                }
            });
        }

        final CheckBox checkboxSfx = dialog.findViewById(R.id.checkboxSfx);
        if (checkboxSfx != null) {
            checkboxSfx.setChecked(!activity.uiSounds().isMuted());
            checkboxSfx.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    activity.uiSounds().setMuted(!isChecked);
                    activity.getSharedPreferences("cfhc_home", Activity.MODE_PRIVATE)
                            .edit().putBoolean("cfhc_audio_sfx_muted", !isChecked).apply();
                    activity.uiSounds().play(simulation.AudioEvent.UI_TOGGLE);
                }
            });
        }

        // Toggle clicks for the plain checkboxes (listeners attached after
        // the initial setChecked calls above, so init is silent). The
        // realignment trio uses click listeners instead — wired inline.
        wireToggleSounds(activity, boxes.get(LeagueRule.POTENTIAL), boxes.get(LeagueRule.FULL_LOG),
                boxes.get(LeagueRule.CAREER), boxes.get(LeagueRule.NEVER_DECLINE), boxes.get(LeagueRule.TV));

        Button cancelButton = dialog.findViewById(R.id.buttonCancelSettings);
        Button okButton = dialog.findViewById(R.id.buttonOkSettings);
        Button gameEditorButton = dialog.findViewById(R.id.buttonGameEditor);
        Button fixBowlButton = dialog.findViewById(R.id.buttonFixBowls);
        Button fixProRel = dialog.findViewById(R.id.buttonProRel);

        if (isNewGameSetup) {
            if (cancelButton != null) cancelButton.setVisibility(View.INVISIBLE);
            if (gameEditorButton != null) gameEditorButton.setVisibility(View.INVISIBLE);
            if (fixBowlButton != null) fixBowlButton.setVisibility(View.INVISIBLE);
            if (fixProRel != null) fixProRel.setVisibility(View.INVISIBLE);
        } else {
            if (simLeague.currentWeek > 0 && fixProRel != null) fixProRel.setVisibility(View.INVISIBLE);
        }

        if (cancelButton != null) {
            cancelButton.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    dialog.dismiss();
                }
            });
        }

        if (gameEditorButton != null) {
            gameEditorButton.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    dialog.dismiss();
                    LeagueEditorDialogController.show(activity, simLeague);
                }
            });
        }

        if (fixBowlButton != null) {
            fixBowlButton.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    showFixBowlConfirmation(activity);
                }
            });
        }

        if (fixProRel != null) {
            fixProRel.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    showProRelConfirmation(activity, simLeague);
                }
            });
        }

        if (okButton != null) {
            okButton.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    boolean proRelWasEnabled = simLeague.enableUnivProRel;
                    boolean proRelRequested = checkboxProRelegation.isChecked();

                    LeagueSettingsOptions options = LeagueSettingsOptions.fromLeague(simLeague);
                    for (LeagueRule rule : LeagueRule.values()) rule.set(options, boxes.get(rule).isChecked());
                    options.playoffFormat = (PlayoffFormat) spinnerPlayoff.getSelectedItem();
                    if (spinnerFcsPromotion != null) {
                        int modePos = spinnerFcsPromotion.getSelectedItemPosition();
                        if (modePos >= 0 && modePos < fcsModes.length) {
                            options.fcsPromotionMode = fcsModes[modePos];
                        }
                    }
                    if (spinnerFcsPromotionCap != null && spinnerFcsPromotionCap.getSelectedItemPosition() >= 0) {
                        options.fcsPromotionCap = spinnerFcsPromotionCap.getSelectedItemPosition() + 1;
                    }

                    boolean allowPlayoffChange = isNewGameSetup || PlayoffFormat.lockedReason(simLeague) == null;
                    options.applyTo(simLeague, allowPlayoffChange, isNewGameSetup, false);

                    if (isNewGameSetup) {
                        if (proRelRequested && !proRelWasEnabled) {
                            activity.universalProRelAction();
                        }
                        activity.selectTeam();
                    }
                    activity.uiSounds().play(simulation.AudioEvent.CONFIRM);
                    dialog.dismiss();
                }
            });
        }
    }

    /** The playoff's size, with what the picked one means underneath. */
    private static void bindPlayoffFormat(Activity activity, Spinner picker, TextView detail, PlayoffFormat now, String locked) {
        ArrayAdapter<PlayoffFormat> formats = new ArrayAdapter<>(activity, android.R.layout.simple_spinner_item, PlayoffFormat.values());
        formats.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        picker.setAdapter(formats);
        picker.setSelection(now.ordinal());
        picker.setEnabled(locked == null);
        picker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String words = PlayoffFormat.values()[position].detail;
                detail.setText(locked == null ? words : words + " " + locked);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private static int boxId(LeagueRule rule) {
        switch (rule) {
            case CAREER: return R.id.checkboxCareerMode;
            case NEVER_DECLINE: return R.id.checkboxNeverRetire;
            case POTENTIAL: return R.id.checkboxShowPotential;
            case FULL_LOG: return R.id.checkboxShowFullGameLog;
            case TV: return R.id.checkboxTV;
            case REALIGNMENT: return R.id.checkboxConfRealignment;
            case WIDE_REALIGNMENT: return R.id.checkboxAdvConfRealignment;
            default: return R.id.checkboxProRelegation;
        }
    }

    private static View row(CheckBox box) {
        return (View) box.getParent();
    }

    /** Fills the label beside a box: what the rule is called, over what it does. */
    private static void describe(CheckBox box, String title, String detail) {
        TextView label = (TextView) ((ViewGroup) row(box)).getChildAt(0);
        SpannableString text = new SpannableString(title + "\n" + detail);
        int from = title.length() + 1;
        text.setSpan(new RelativeSizeSpan(0.85f), from, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(ContextCompat.getColor(box.getContext(), R.color.cf_text_secondary)),
                from, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        label.setText(text);
        int gap = Math.round(6 * box.getResources().getDisplayMetrics().density);
        label.setPadding(0, gap, 0, gap);
    }

    /** Plays a UI toggle click whenever any of these boxes changes. */
    private static void wireToggleSounds(final MainActivity activity, CheckBox... boxes) {
        for (final CheckBox cb : boxes) {
            if (cb == null) continue;
            cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    activity.uiSounds().play(simulation.AudioEvent.UI_TOGGLE);
                }
            });
        }
    }

    private static void showFixBowlConfirmation(final MainActivity activity) {
        AlertDialog.Builder builder = Dialogs.builder(activity);
        builder.setTitle("Confirmation")
                .setMessage("Are you sure you want to restore bowl names to game default names?")
                .setCancelable(false)
                .setPositiveButton(R.string.action_yes, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        activity.fixBowlNames();
                        Toast.makeText(activity, "Bowl Names Replaced!", Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    }
                })
                .setNegativeButton(R.string.action_no, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                    }
                });
        builder.show();
    }

    private static void showProRelConfirmation(final MainActivity activity, final League simLeague) {
        AlertDialog.Builder builder = Dialogs.builder(activity);
        builder.setTitle("Confirmation")
                .setMessage("Are you sure you want to convert to Promotion-Relegation Mode?")
                .setCancelable(false)
                .setPositiveButton(R.string.action_yes, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        simLeague.enableUnivProRel = true;
                        simLeague.convertUnivProRel();
                        simLeague.confRealignment = false;
                        simLeague.advancedRealignment = false;
                        Toast.makeText(activity, "Conversion Complete!", Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                        activity.updateSpinners();
                        activity.resetTeamUI();
                    }
                })
                .setNegativeButton(R.string.action_no, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                    }
                });
        builder.show();
    }
}
