/*
 * Copyright (C) 2017  Iddo Hoeve
 *
 * Squore is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.doubleyellow.scoreboard.match;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Color;
import android.text.Editable;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.*;

import androidx.annotation.ColorInt;

import com.doubleyellow.android.util.ColorUtil;
import com.doubleyellow.android.view.ColorPickerView;
import com.doubleyellow.android.view.CountryTextView;
import com.doubleyellow.android.view.SatValHueColorPicker;
import com.doubleyellow.android.view.ViewUtil;
import com.doubleyellow.android.view.EnumSpinner;
import com.doubleyellow.prefs.RWValues;
import com.doubleyellow.scoreboard.Brand;
import com.doubleyellow.scoreboard.R;
import com.doubleyellow.scoreboard.activity.IntentKeys;
import com.doubleyellow.scoreboard.dialog.ButtonUpdater;
import com.doubleyellow.scoreboard.dialog.MyDialogBuilder;
import com.doubleyellow.scoreboard.feed.FeedMatchSelector;
import com.doubleyellow.scoreboard.model.*;
import com.doubleyellow.scoreboard.prefs.*;
import com.doubleyellow.scoreboard.view.PlayerTextView;
import com.doubleyellow.scoreboard.view.PreferenceACTextView;
import com.doubleyellow.util.Feature;
import com.doubleyellow.util.JsonUtil;
import com.doubleyellow.util.ListUtil;
import com.doubleyellow.util.StringUtil;
import com.doubleyellow.view.NextFocusDownListener;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.doubleyellow.scoreboard.util.MaterialUtil;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * MatchView used by both the Match activity (post match selection from a list) and the MatchFragment (MatchTabbed).
 *
 * Used to define the
 * - players
 * - match format
 * - event details
 * - referee details
 * - optionally player colors
 */
public class MatchView extends ScrollView
{
    private static final String TAG = "SB." + MatchView.class.getSimpleName();

    private NewMatchLayout m_layout = NewMatchLayout.AllFields;

    /**
     * @param model is null when used in MatchFragment
     */
    public MatchView(Context context, boolean bIsDoubles, Model model, NewMatchLayout layout) {
        super(context);
        m_layout = layout;
        init(bIsDoubles, model);
        if ( hideElementsBasedOnSport() == false ) {
            initExpandCollapse();
        }
    }

    void setReferees(String sName, String sMarker, String sAssessor) {
        txtRefereeName.setText(sName);
        txtMarkerName .setText(sMarker);
        txtAssessorName.setText(sAssessor);
    }

    /** wrapper introduced to be able to quickly turn it off during development */
    private boolean requestFocusFor(View v) {
        //if ( true ) { return false; }
        if ( v == null ) {
            return false;
        }
        return v.requestFocus();
    }

    void setEvent(String sName, String sDivision, String sRound, String sLocation, String sCourt, String sSourceID) {
        boolean bFocusOnIfEmpty = false;
        boolean bUseLastValuesAsDefault = PreferenceValues.useEventPreviousValuesAsDefault(getContext());
        txtEventName.setText(sName);
        if ( ViewUtil.areAllNonEmpty(txtEventName) ) {
            if (bFocusOnIfEmpty) requestFocusFor(txtEventDivision);
        }
        txtEventDivision.useLastValueAsDefault(bUseLastValuesAsDefault && StringUtil.isEmpty(sName)); // only fill division with previous if name was also not specified
        txtEventDivision.setText(sDivision);
        if ( ViewUtil.areAllNonEmpty(txtEventName, txtEventDivision) ) {
            if (bFocusOnIfEmpty) requestFocusFor(txtEventRound);
        }
        txtEventRound.useLastValueAsDefault(bUseLastValuesAsDefault && StringUtil.isEmpty(sName)); // only fill round with previous if name was also not specified
        txtEventRound.setText(sRound);
        if ( ViewUtil.areAllNonEmpty(txtEventName, txtEventDivision, txtEventRound) ) {
            if (bFocusOnIfEmpty) requestFocusFor(txtEventLocation);
        }
        txtEventLocation.useLastValueAsDefault(bUseLastValuesAsDefault && StringUtil.isEmpty(sName)); // only fill location with previous if name was also not specified
        txtEventLocation.setText(sLocation);
        if ( ViewUtil.areAllNonEmpty(txtEventName, txtEventDivision, txtEventRound, txtEventLocation) ) {
            requestFocusFor(txtPlayerA);
        }
        if ( (ViewUtil.areAllEmpty(txtEventName, txtEventDivision, txtEventRound, txtEventLocation) == false) && bEventCollapsed) {
            findViewById(R.id.lblEvent).callOnClick(); // to expand the parent area by default
            bEventCollapsed = true;
        }

        if ( txtCourt != null ) {
            txtCourt.useLastValueAsDefault(bUseLastValuesAsDefault && StringUtil.isEmpty(sName)); // only fill court with previous if name was also not specified
            txtCourt.setText(sCourt);
        }
        if ( txtEventID != null ) {
            txtEventID.setText(sSourceID);
            int visibility = StringUtil.isEmpty(sSourceID) ? GONE : VISIBLE;
            txtEventID.setVisibility(visibility);
        }
    }

    //private static final String[] sExpandedCollapsed = {"\u2303", "\u2304"};
    private static final String[] sExpandedCollapsed = {"\u2191", "\u2193"}; // up & down
    //private static final String[] sExpandedCollapsed = {"\u21A5", "\u21A7"}; // arrow with a bar
    //private static final String[] sExpandedCollapsed = {"\u2B06", "\u2B07"}; // pretty fat arrow (maybe a little TO in your face)

    private boolean bEventCollapsed     = false;
    private boolean bClubsCollapsed     = false;
    private boolean bCountriesCollapsed = false;
    private void initExpandCollapse() {
        final int[] iToggleClubs = {R.id.til_match_clubA, R.id.til_match_clubB};
        bClubsCollapsed = (ViewUtil.editTextsAreAllEmpty(this, iToggleClubs));
        ViewUtil.installExpandCollapse(this, R.id.lblClubs, iToggleClubs, (bClubsCollapsed ? GONE : VISIBLE), sExpandedCollapsed);

        final int[] iToggleCountries = {R.id.til_match_countryA, R.id.til_match_countryB};
        bCountriesCollapsed = (ViewUtil.editTextsAreAllEmpty(this, iToggleCountries));
        ViewUtil.installExpandCollapse(this, R.id.lblCountries, iToggleCountries, (bCountriesCollapsed ? GONE : VISIBLE), sExpandedCollapsed);

        final int[] iToggleEventViews = {R.id.ll_match_event_texts, R.id.ll_match_event_texts1, R.id.ll_match_event_texts2, R.id.ll_match_event_texts3};
        bEventCollapsed = (ViewUtil.editTextsAreAllEmpty(this, iToggleEventViews));
        ViewUtil.installExpandCollapse(this, R.id.lblEvent, iToggleEventViews, (bEventCollapsed ? GONE : VISIBLE), sExpandedCollapsed);

        final int[] iToggleRefViews = {R.id.til_match_referee, R.id.til_match_marker, R.id.til_match_assessor, R.id.ll_AnnouncementLanguage};
        final boolean bRefTxtsAreEmpty = ViewUtil.editTextsAreAllEmpty(this, iToggleRefViews);
        final boolean bLanguageDeviates = PreferenceValues.announcementLanguageDeviates(getContext());
        int iInitialState = bRefTxtsAreEmpty && (bLanguageDeviates == false) ? GONE : VISIBLE;
        ViewUtil.installExpandCollapse(this, R.id.lblReferee, iToggleRefViews, iInitialState, sExpandedCollapsed);

        // make list (brand dependant) of what elements to toggle when lblFormat is expanded collapsed
        List<Integer> lToggleFormatViews = new ArrayList<>();
        lToggleFormatViews.add(R.id.llPoints);
        lToggleFormatViews.add(R.id.llTieBreakFormat);
        lToggleFormatViews.add(R.id.llNonFinalSetFinish);
        lToggleFormatViews.add(R.id.llFinalSetFinish);
        lToggleFormatViews.add(R.id.llNewBalls);
        lToggleFormatViews.add(R.id.llPauseDuration);
        lToggleFormatViews.add(R.id.llPauseDurationBetweenSets);
        lToggleFormatViews.add(R.id.llScoringType);
        lToggleFormatViews.add(R.id.llLiveScore);
        if ( m_bIsDoubles ) {
            lToggleFormatViews.add(R.id.ll_doubleServeSequence);
        }
        SportType sportType = Brand.getSport();
        switch (sportType) {
            case Tabletennis:
                lToggleFormatViews.add(R.id.llNumberOfServesPerPlayer);
                break;
            case Racketlon:
                lToggleFormatViews.add(R.id.llDisciplineStart);
                break;
            case Badminton:
                //lToggleFormatViews.remove(R.id.llTieBreakFormat); // TODO: at 20 sudden death, or 2 points difference until 29-all and then sudden death
                break;
            case Squash:
                lToggleFormatViews.add(R.id.useHandInHandOutScoring);
                lToggleFormatViews.add(R.id.llHandicapFormat);
                break;
        }
        if ( Brand.supportsDoubleServeSequence() == false ) {
            lToggleFormatViews.remove((Integer) R.id.ll_doubleServeSequence);
        }
        if ( Brand.supportsTiebreakFormat() == false ) {
            lToggleFormatViews.remove((Integer) R.id.llTieBreakFormat);
        }
        if ( Brand.isGameSetMatch() == false ) {
            lToggleFormatViews.remove((Integer) R.id.llNonFinalSetFinish );
            lToggleFormatViews.remove((Integer) R.id.llFinalSetFinish );
            lToggleFormatViews.remove((Integer) R.id.llNewBalls );
            lToggleFormatViews.remove((Integer) R.id.llPauseDurationBetweenSets );
        }

/*
        int[] iToggleFormatViews = new int[] {R.id.llPoints, R.id.llTieBreakFormat, R.id.llHandicapFormat, R.id.useHandInHandOutScoring, R.id.llPauseDuration, R.id.llDisciplineStart, R.id.llNumberOfServesPerPlayer, R.id.llScoringType, R.id.llLiveScore};
        if ( m_bIsDoubles ) {
            iToggleFormatViews = new int[]   {R.id.llPoints, R.id.llTieBreakFormat, R.id.llHandicapFormat, R.id.useHandInHandOutScoring, R.id.llPauseDuration, R.id.llDisciplineStart, R.id.llNumberOfServesPerPlayer, R.id.llScoringType, R.id.llLiveScore, R.id.ll_doubleServeSequence};
        }
*/
        ViewUtil.installExpandCollapse(this, R.id.lblFormat, lToggleFormatViews, VISIBLE, sExpandedCollapsed);
    }

    private boolean hideElementsBasedOnSport() {
        // hide some elements base on sport
        SportType sportType = Brand.getSport();
        boolean bTrueGoneFalseInvisible = true || ViewUtil.isPortraitOrientation(getContext()) || m_layout.equals(NewMatchLayout.Simple); // in portrait each element is on a single line, layout is not screwed up when GONE is used. In landscape layout IS screwed up
        switch (sportType) {
            case Badminton:
                ViewUtil.hideViewsForEver(this, bTrueGoneFalseInvisible
                        , R.id.llDisciplineStart
                      //, R.id.llScoringType /* hand-in/hand-out was actually used in badminton in the past as well */
                        , R.id.til_match_marker, R.id.til_match_assessor
                        , R.id.ll_AnnouncementLanguage
                        , R.id.llNumberOfServesPerPlayer
                );
                break;
            case Tabletennis:
                ViewUtil.hideViewsForEver(this, bTrueGoneFalseInvisible
                        , R.id.llDisciplineStart
                        , R.id.llScoringType
                        , R.id.til_match_marker, R.id.til_match_assessor
                        , R.id.ll_AnnouncementLanguage
                );
                break;
            case Racketlon:
                ViewUtil.hideViewsForEver(this, bTrueGoneFalseInvisible
                        //, R.id.lblMatch_BestOf
                        , R.id.tbBestOf_or_TotalOf
                        , R.id.spNumberOfGamesToWin
                        , R.id.llHandicapFormat
                        , R.id.llScoringType
                        , R.id.llNumberOfServesPerPlayer
                        , R.id.til_match_marker, R.id.til_match_assessor
                        , R.id.ll_AnnouncementLanguage
                );
                break;
            case Squash:
                ViewUtil.hideViewsForEver(this, bTrueGoneFalseInvisible
                        , R.id.llDisciplineStart
                        , R.id.llNumberOfServesPerPlayer
                );
                break;
            case Racquetball:
                ViewUtil.hideViewsForEver(this
                        , R.id.llHandicapFormat
                        , R.id.llDisciplineStart
                        , R.id.llNumberOfServesPerPlayer
                      //, R.id.llScoringType
                );
                break;
            case Padel:
            case TennisPadel:
                ViewUtil.hideViewsForEver(this, bTrueGoneFalseInvisible
                        //, R.id.lblMatch_BestOf
                        //, R.id.tbBestOf_or_TotalOf
                        , R.id.til_match_marker, R.id.til_match_assessor
                );
                break;
        }
        if ( PreferenceValues.useReferees(getContext()) == false ) {
            ViewUtil.hideViewsForEver(this, bTrueGoneFalseInvisible
                    , R.id.lblReferee
                    , R.id.ll_referees
            );
        }
        if ( Brand.supportsDoubleServeSequence() == false ) {
            ViewUtil.hideViewsForEver(this, R.id.ll_doubleServeSequence);
        }
        if ( Brand.supportsTiebreakFormat() == false ) {
            ViewUtil.hideViewsForEver(this, R.id.llTieBreakFormat);
        }
        if ( Brand.isGameSetMatch() ) {
            ViewUtil.hideViewsForEver(this, R.id.llHandicapFormat);
            ViewUtil.hideViewsForEver(this, R.id.llScoringType);
            ViewUtil.hideViewsForEver(this, R.id.llDisciplineStart);
            ViewUtil.hideViewsForEver(this, R.id.llNumberOfServesPerPlayer);
            ViewUtil.hideViewsForEver(this, R.id.ll_AnnouncementLanguage);
            Feature feature = PreferenceValues.useOfficialAnnouncementsFeature(getContext());
            if ( feature.equals(Feature.DoNotUse) ) {
                ViewUtil.hideViewsForEver(this, R.id.llNewBalls);
            }
        } else {
            ViewUtil.hideViewsForEver(this, R.id.llNonFinalSetFinish);
            ViewUtil.hideViewsForEver(this, R.id.llFinalSetFinish);

            ViewUtil.hideViewsForEver(this, R.id.llPauseDurationBetweenSets);
            ViewUtil.hideViewsForEver(this, R.id.lblPauseDurationSets);       // land
            ViewUtil.hideViewsForEver(this, R.id.spPauseDurationBetweenSets); // land
            ViewUtil.hideViewsForEver(this, R.id.cbPauseDurationBetweenSets); // land

            ViewUtil.hideViewsForEver(this, R.id.llNewBalls);
            ViewUtil.hideViewsForEver(this, R.id.llChangesSidesWhen);
            ViewUtil.hideViewsForEver(this, R.id.llScoringTypeGSM);
        }
        if ( PreferenceValues.useWarmup(getContext()) == false ) {
            ViewUtil.hideViewsForEver(this, R.id.lblWarmupDuration);
            ViewUtil.hideViewsForEver(this, R.id.spWarmupDuration);
            ViewUtil.hideViewsForEver(this, R.id.cbWarmupDuration);
        }
        return true;
    }

    /** invoked from com.doubleyellow.scoreboard.match.Match */
    void setPlayers(String sA, String sB, String sCountryA, String sCountryB, String sAvatarA, String sAvatarB, String sClubA, String sClubB, JSONArray lTeamPlayersA, JSONArray lTeamPlayersB) {
        int iNames = 0;
        if ( StringUtil.isNotEmpty(sA) ) {
            if ( m_bIsDoubles ) {
                String[] saNames = sA.split("/");
                txtPlayerA.setText(saNames[0]);
                if ( saNames.length > 1 ) {
                    txtPlayerA2.setText(saNames[1]);
                }
            } else {
                txtPlayerA.setText(sA);
            }
            iNames++;
        } else {
            if ( JsonUtil.isNotEmpty(lTeamPlayersA) && txtPlayerA instanceof AutoCompleteTextView ) {
                AutoCompleteTextView actv = (AutoCompleteTextView) txtPlayerA;
                actv.setAdapter(getStringArrayAdapter(getContext(), JsonUtil.asListOfStrings(lTeamPlayersA), null));
                actv.setThreshold(0);
            }
        }
        if ( StringUtil.isNotEmpty(sB) ) {
            if ( m_bIsDoubles ) {
                String[] saNames = sB.split("/");
                txtPlayerB.setText(saNames[0]);
                if ( saNames.length > 1 ) {
                    txtPlayerB2.setText(saNames[1]);
                }
            } else {
                txtPlayerB.setText(sB);
            }
            iNames++;
        } else {
            if ( JsonUtil.isNotEmpty(lTeamPlayersB) && txtPlayerB instanceof AutoCompleteTextView ) {
                AutoCompleteTextView actv = (AutoCompleteTextView) txtPlayerB;
                actv.setAdapter(getStringArrayAdapter(getContext(), JsonUtil.asListOfStrings(lTeamPlayersB), null));
                actv.setThreshold(0);
            }
        }

        if ( (txtCountryA != null) && (txtCountryB != null) ) {
            if ( StringUtil.isNotEmpty(sCountryA) ) {
                txtCountryA.setText(sCountryA);
                if ( txtCountryA instanceof CountryTextView) {
                    CountryTextView textView = (CountryTextView) this.txtCountryA;
                    textView.setCountryCode(sCountryA);
                }
                PreferenceValues.downloadImage(getContext(), null, sCountryA);
            }
            if ( StringUtil.isNotEmpty(sCountryB) ) {
                txtCountryB.setText(sCountryB);
                if ( txtCountryB instanceof CountryTextView) {
                    CountryTextView textView = (CountryTextView) this.txtCountryB;
                    textView.setCountryCode(sCountryB);
                }
                PreferenceValues.downloadImage(getContext(), null, sCountryB);
            }
            if ( StringUtil.areAllEmpty(sCountryA, sCountryB) ) {
                if ( PreferenceValues.useCountries(getContext()) == false ) {
                    ViewUtil.hideViews(this, R.id.ll_match_countries);
                }
            } else {
                if ( bCountriesCollapsed ) {
                    findViewById(R.id.lblCountries).callOnClick(); // to expand the parent area by default
                    bCountriesCollapsed = false;
                }
            }
        }

        saAvatars[Player.A.ordinal()] = sAvatarA;
        saAvatars[Player.B.ordinal()] = sAvatarB;
        for(Player p: Player.values() ) {
            if ( StringUtil.isNotEmpty(saAvatars[p.ordinal()]) ) {
                PreferenceValues.downloadAvatar(getContext(), null, saAvatars[p.ordinal()]);
            }
        }

        if ( (txtClubA != null) && (txtClubB != null) ) {
            if ( StringUtil.areAllEmpty(sClubA, sClubB) == false ) {
                if ( StringUtil.isNotEmpty(sClubA) ) {
                    txtClubA.setText(sClubA);
                }
                if ( StringUtil.isNotEmpty(sClubB) ) {
                    txtClubB.setText(sClubB);
                }
                if ( bClubsCollapsed ) {
                    findViewById(R.id.lblClubs).callOnClick(); // to expand the parent area by default
                    bClubsCollapsed = false;
                }
            }
        }

        // try setting the focus to something else than the playertextview elements to prevent keyboard to pop-up if names
        // are already specified
        if ( iNames == 2 ) {
            View viewById = findViewById(R.id.spNumberOfGamesToWin);
            if ( viewById != null ) {
                viewById.setFocusable(true);
                viewById.setFocusableInTouchMode(true);
                requestFocusFor(viewById);
            }
        }
    }
  //private NumberPicker         npGameEndScore = null;
    private View                 vGameEndScore; // e.g. used in landscape but not in portrait
    private View                 vNumberOfGamesToWin;
    private View                 spNumberOfServesPerPlayer; // TableTennis
    private View                 spTieBreakFormat;
    private View                 spNonFinalSetFinish;
    private View                 spFinalSetFinish;
    private View                 spNewBalls;
    private View                 spHandicap;
    private View                 spDisciplineStart; // Racketlon
    private View                 spWarmupDuration;
    private ToggleButton         cbWarmupDuration; /* If only 2 options available */

    private View                 spPauseDuration;
    private ToggleButton         cbPauseDuration; /* If only 2 options available */

    private View                 spPauseDurationBetweenSets;
    private ToggleButton         cbPauseDurationBetweenSets; /* If only 2 options available */

    private ToggleButton         tbBestOf_or_TotalOf;
    private View                 spAnnouncementLanguage;
    private View                 spDoublesServeSequence;
    private CompoundButton       cbUseEnglishScoring;
    private CheckBox             cbUseLiveScoring;
    private CheckBox             cbStartTieBreakOnGameEarlyGSM;
    private View                 spUseGoldenPoint;
    private PreferenceACTextView txtRefereeName;
    private PreferenceACTextView txtMarkerName;
    private PreferenceACTextView txtAssessorName;
    private PreferenceACTextView txtEventName;
    private PreferenceACTextView txtEventDivision;
    private PreferenceACTextView txtEventRound;
    private PreferenceACTextView txtEventLocation;
    private PreferenceACTextView txtCourt;
    private TextView             txtEventID;
    private EditText             txtPlayerA;  // singles and doubles
    private EditText             txtPlayerA2; // doubles
    private EditText             txtPlayerB;  // singles and doubles
    private EditText             txtPlayerB2; // doubles
    private TextView             txtCountryA;
    private TextView             txtCountryB;
    private String[]             saAvatars = new String[2];
    private PreferenceACTextView txtClubA;
    private PreferenceACTextView txtClubB;
    private CheckBox[]           cbChangesSidesWhen;

/*
    private TextView.OnEditorActionListener onEditorActionListener = new TextView.OnEditorActionListener() {
        @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
            if ((actionId == EditorInfo.IME_ACTION_SEARCH) || (actionId == EditorInfo.IME_ACTION_DONE) ) {
                // close a possible open autocomplete
                if ( v instanceof AutoCompleteTextView ) {
                    AutoCompleteTextView acv = (AutoCompleteTextView) v;
                    if ( acv.isPopupShowing() ) {
                        acv.dismissDropDown();
                    }
                }
            }
            return false;
        }
    };
*/

    private TextView[] tvsPlayers   = null;
    private TextView[] tvsCountries = null;
    private TextView[] tvsClubs     = null;
    private View[]     tvsReferee   = null;
    private TextView[] tvsEvent     = null;
    private Button[]   btnsColor    = null;
    @ColorInt
    private Integer    m_iNoColor   = null;

    boolean clearEventFields() {
        return clearFields(tvsEvent);
    }

    boolean clearRefereeFields() {
        return clearFields(tvsReferee);
    }

    boolean clearAllFields() {
        clearPlayerFields();
        clearClubFields();
        clearCountryFields();
        clearEventFields();
        clearRefereeFields();
        return true;
    }
    boolean clearPlayerFields() {
/*
        for (TextView tv: tvsPlayers ) {
            Log.d(TAG, String.format("%s %d .nfd : %d", tv.getHint(), tv.getId(), tv.getNextFocusDownId()));
        }
*/
        return clearFields(tvsPlayers);
    }

    boolean clearCountryFields() {
        return clearFields(tvsCountries);
    }
    boolean clearClubFields() {
        return clearFields(tvsClubs);
    }

    private static int iForceTextSize = 0; // only used for enum spinners for now
    private static ArrayAdapter<String> getStringArrayAdapter(Context context, List<String> list, TextView tvRefTxtSize) {
        return getStringArrayAdapter(context, list, tvRefTxtSize, null);
    }
    private static ArrayAdapter<String> getStringArrayAdapter(Context context, List<String> list, TextView tvRefTxtSize, int[] iaDisabled) {
        if ( tvRefTxtSize != null ) {
            iForceTextSize = (int) tvRefTxtSize.getTextSize();
        }
        return EnumSpinner.getStringArrayAdapter(context, list, iForceTextSize, iaDisabled);
    }
    private <T extends Enum<T>> void initEnumSpinner(View view, Class<T> clazz, T value, T excludeValue, int iResourceDisplayValues) {
        initEnumSpinner(view, clazz, value, excludeValue, iResourceDisplayValues, null);
    }
    private <T extends Enum<T>> void initEnumSpinner(View view, Class<T> clazz, T value, T excludeValue, int iResourceDisplayValues, int[] iaDisabled) {
        if ( view instanceof Spinner spinner) {
            EnumSpinner.init(spinner, getContext(), clazz, value, excludeValue, iResourceDisplayValues, iForceTextSize, iaDisabled);
        } else if ( view instanceof TextInputLayout til ) {
            T[] enumConstants = (T[])(clazz.getEnumConstants());
            String[] sDisplayValues = null;
            Context context = getContext();
            if (iResourceDisplayValues != 0) {
                try {
                    sDisplayValues = context.getResources().getStringArray(iResourceDisplayValues);
                } catch (Resources.NotFoundException e) {
                    e.printStackTrace();
                }
            }

            if (value == null) {
                value = enumConstants[0];
            }

            List<String> list = new ArrayList<>();
            int    iSelectedIndex = 0;
            String sSelectedText  = "";

            for(int iIdx = 0; iIdx < enumConstants.length; ++iIdx) {
                T val = enumConstants[iIdx];
                if (!val.equals(excludeValue)) {

                    String sDisplayValue = ViewUtil.getDisplayValue(clazz, sDisplayValues, val, context);
                    if (val.equals(value)) {
                        iSelectedIndex = iIdx;
                        sSelectedText = sDisplayValue;
                    }
                    list.add(sDisplayValue);
                }
            }
            ArrayAdapter<String> dataAdapter = EnumSpinner.getStringArrayAdapter(context, list, iForceTextSize, iaDisabled);
            AutoCompleteTextView editText = (AutoCompleteTextView) til.getEditText();
            editText.setText(sSelectedText);
            editText.setAdapter(dataAdapter);
            //editText.setSelection(iSelectedIndex);
        }
    }
    private void initTextViews(View[] tvs) {
        for ( View v:tvs ) {
            NextFocusDownListener.mimicPreSdk19(this, v);
            //v.setOnEditorActionListener(onEditorActionListener);
        }
    }

    private boolean clearFields(View[] tvs) {
        if ( tvs == null ) {
            return false;
        }
        for(View v:tvs) {
            if ( v instanceof TextView ) {
                TextView tv = (TextView) v;
                ViewUtil.emptyField(tv);
                if (v instanceof PreferenceACTextView) {
                    PreferenceACTextView v1 = (PreferenceACTextView) v;
                    v1.useLastValueAsDefault(false);
                    v1.getTextAndPersist(true);
                }
                if ( v instanceof CountryTextView ) {
                    CountryTextView ctv = (CountryTextView) v;
                    ctv.setCountryCode("");
                }
            }
        }
        return true;
    }

    private boolean m_bIsDoubles = false;

    /**
     * Is null for when entering match manually from match fragment, else it is used to
     * - pass on 'uneditable' info
     * - pre-set match format preferences passed on from feed
     **/
    private Model   m_model      = null;

    private EditText getEditText(int id) {
        View v = findViewById(id);
        if ( v instanceof EditText ) {
            return (EditText) v;
        }
        if ( v instanceof com.google.android.material.textfield.TextInputLayout ) {
            com.google.android.material.textfield.TextInputLayout til = (TextInputLayout) v;
            return til.getEditText();
        }
        return null;
    }

    /**
     * @param model is null when used on MatchFragment
     */
    private void init(boolean bIsDoubles, final Model model) {
        final Context context = getContext();

        //iForceTextSize = IBoard.iTxtSizePx_FinishedGameScores;

        m_bIsDoubles = bIsDoubles; // attrs.getAttributeBooleanValue(APPLICATION_NS, "isDoubles", false);
        m_model = model;

        LayoutInflater inflater = (LayoutInflater)context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        inflater.inflate(m_layout.getLayoutResId(), this, true);

        List<Integer> lViewsToHide = new ArrayList<Integer>();
        List<Integer> lViewsToShow = new ArrayList<Integer>();
        lViewsToShow.add(R.id.ll_match_clubs);
        lViewsToShow.add(R.id.ll_match_countries);
        if ( bIsDoubles ) {
            lViewsToHide.add(R.id.ll_match_singles);
            lViewsToShow.add(R.id.ll_match_doubles);
            if ( Brand.supportsDoubleServeSequence() == false ) {
                lViewsToHide.add(R.id.ll_doubleServeSequence);
            }
        } else {
            lViewsToShow.add(R.id.ll_match_singles);
            lViewsToHide.add(R.id.ll_match_doubles);
            lViewsToHide.add(R.id.ll_doubleServeSequence);
        }
        ViewUtil.hideViews(this, lViewsToHide);
        //showViews(lViewsToShow);

        // get references for late use
        txtEventName     = findViewById(R.id.match_event);
        txtEventDivision = findViewById(R.id.match_division);
        txtEventRound    = findViewById(R.id.match_round);
        txtEventLocation = findViewById(R.id.match_location);
        txtEventID       = findViewById(R.id.match_id);
        txtCourt         = findViewById(R.id.match_court);
        tvsEvent = new TextView[]{txtEventName,txtEventDivision,txtEventRound,txtEventLocation, txtCourt};

        txtRefereeName   = findViewById(R.id.match_referee);
        txtMarkerName    = findViewById(R.id.match_marker);
        txtAssessorName  = findViewById(R.id.match_assessor);
        spAnnouncementLanguage = findViewById(R.id.spAnnouncementLanguage);
        tvsReferee = new View[]{txtRefereeName,txtMarkerName,txtAssessorName, spAnnouncementLanguage};

        if ( bIsDoubles ) {
            txtPlayerA  = getEditText(R.id.match_playerA1);
            txtPlayerA2 = getEditText(R.id.match_playerA2);
            txtPlayerB  = getEditText(R.id.match_playerB1);
            txtPlayerB2 = getEditText(R.id.match_playerB2);

            if ( txtPlayerA instanceof PlayerTextView) {
                PlayerTextView ptvA = (PlayerTextView) txtPlayerA;
                ptvA.addListener(new DoublesNameCopier(txtPlayerA2));
            }
            if ( txtPlayerB instanceof PlayerTextView) {
                PlayerTextView ptvB = (PlayerTextView) txtPlayerB;
                ptvB.addListener(new DoublesNameCopier(txtPlayerB2));
            }
            tvsPlayers  = new TextView[]{txtPlayerA,txtPlayerA2,txtPlayerB,txtPlayerB2};
            clearPlayerFields();
        } else {
            txtPlayerA = getEditText(R.id.match_playerA);
            txtPlayerB = getEditText(R.id.match_playerB);
            tvsPlayers = new TextView[]{txtPlayerA,txtPlayerB};
            clearPlayerFields();
        }
        if ( txtPlayerA instanceof PlayerTextView ) {
            PlayerTextView p = (PlayerTextView) txtPlayerA;
            p.addSibling((PlayerTextView) txtPlayerB);
            if ( bIsDoubles ) {
                p.addSibling((PlayerTextView) txtPlayerA2);
                p.addSibling((PlayerTextView) txtPlayerB2);
            }
        }

        txtCountryA  = (EditText)             findViewById(R.id.match_countryA);
        txtCountryB  = (EditText)             findViewById(R.id.match_countryB);
        txtClubA     = (PreferenceACTextView) findViewById(R.id.match_clubA);
        txtClubB     = (PreferenceACTextView) findViewById(R.id.match_clubB);
        tvsCountries = new TextView[]{txtCountryA,txtCountryB};
        tvsClubs     = new TextView[]{txtClubA   ,txtClubB   };
        initCountries(context, txtCountryA, txtPlayerA, bIsDoubles);
        initCountries(context, txtCountryB, txtPlayerB, bIsDoubles);
        initClubs(context, txtClubA, txtPlayerA);
        initClubs(context, txtClubB, txtPlayerB);

        initTextViews(tvsEvent);
        initTextViews(tvsReferee);
        initTextViews(tvsPlayers);
        //initTextViews(tvsCountries);
        //initTextViews(tvsClubs);
        initForEasyClearingFields();

        if ( bIsDoubles ) {
            btnsColor  = new Button[] { findViewById(R.id.match_colorA12), findViewById(R.id.match_colorB12) };
        } else {
            btnsColor  = new Button[] { findViewById(R.id.match_colorA  ), findViewById(R.id.match_colorB  ) };
        }
        m_iNoColor = ColorPrefs.getTarget2colorMapping(context).get(ColorPrefs.ColorTarget.playerButtonBackgroundColor); // TODO : scoreButtonBackgroundColor ?
        for(final Player p: Player.values() ) {
            Button btnColor = btnsColor[p.ordinal()];
            if ( btnColor == null ) { continue; }
            btnColor.setTag(m_iNoColor);
            btnColor.setTag(R.string.lbl_player, p);
            btnColor.setOnClickListener(m_onColorButtonClicker);
        }

        // optionally get player names passed in from a match selection
        requestFocusFor(txtPlayerA); // does not work if focus was impossible (.e.g not the initial tab in MatchTabbed)

        // take values from preferences as default values
        int iGameEndPref        = Model.UNDEFINED_VALUE;
        int iNrOfGamesToWinPref = Model.UNDEFINED_VALUE;
        if ( m_model != null ) {
            iGameEndPref        = m_model.getNrOfPointsToWinGame();
            iNrOfGamesToWinPref = m_model.getNrOfGamesToWinMatch();
            if ( m_model instanceof GSMModel ) {
                GSMModel m = (GSMModel) m_model;
                iGameEndPref = m.getNrOfGamesToWinSet();
            }
        }
        if ( iGameEndPref == Model.UNDEFINED_VALUE ) {
            iGameEndPref = PreferenceValues.numberOfPointsToWinGame(context);
        }
        if ( iNrOfGamesToWinPref == Model.UNDEFINED_VALUE ) {
            iNrOfGamesToWinPref = PreferenceValues.numberOfGamesToWinMatch(context);
        }
/*
        npGameEndScore = null; // (NumberPicker) findViewById(R.id.npGameEndScore);
        if ( npGameEndScore != null ) {
            npGameEndScore.setMinValue(2);
            npGameEndScore.setMaxValue(Math.max(21, iGameEndPref));
            npGameEndScore.setValue(iGameEndPref);
            npGameEndScore.setWrapSelectorWheel(false);
        }
*/
        {
            cbStartTieBreakOnGameEarlyGSM = findViewById(R.id.cbStartTieBreakOnGameEarlyGSM);
            if ( cbStartTieBreakOnGameEarlyGSM != null ) {
                boolean bAllow = Brand.isGameSetMatch(); // iGameEndPref < GSMModel.NUMBER_OF_GAMES_TO_WIN_SET_DEFAULT;
                cbStartTieBreakOnGameEarlyGSM.setVisibility(bAllow ? VISIBLE: GONE);
                cbStartTieBreakOnGameEarlyGSM.setOnClickListener(new OnClickListener() {
                    @Override public void onClick(View v) {
                        if ( v instanceof CheckBox ) {
                            CheckBox cb = (CheckBox) v;
                            Object selectedItem = getSpinnerOrTIL_Value(vGameEndScore); //  spGameEndScore.getSelectedItem();
                            Integer iNrOfGamesToWinSet = Integer.parseInt(String.valueOf(selectedItem).trim());
                            int iStartTiebreakAt = iNrOfGamesToWinSet - ( cb.isChecked() ? 1 : 0 );
                            String sMsg = getContext().getString(R.string.pref_StartTieBreakOneGameEarly_CheckUncheckMsg, iStartTiebreakAt);
                            Toast.makeText(getContext(), sMsg, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        }

        vGameEndScore = findViewById(R.id.spGameEndScore);
        initGameEndScore(context, vGameEndScore, iGameEndPref, 2, txtPlayerA, cbStartTieBreakOnGameEarlyGSM);

        int max = Math.max(iNrOfGamesToWinPref, MatchView.MAX_NR_OF_GAMES_TO_WIN);
/*
        npNumberOfGamesToWin = (NumberPicker) findViewById(R.id.npNumberOfGamesToWin);

        if ( npNumberOfGamesToWin != null ) {
            String[] saValues = new String[max];
            for(int iIdx=0; iIdx < max;iIdx++ ) {
                saValues[iIdx] = "" + ((iIdx+1) * 2 - 1);
            }
            npNumberOfGamesToWin.setMinValue(0);
            npNumberOfGamesToWin.setMaxValue(saValues.length - 1);
            npNumberOfGamesToWin.setDisplayedValues(saValues);
            npNumberOfGamesToWin.setValue(iNrOfGamesToWinPref-1);
            npNumberOfGamesToWin.setWrapSelectorWheel(false);
        }
*/

        vNumberOfGamesToWin = (View) findViewById(R.id.spNumberOfGamesToWin);
        initNumberOfGamesToWin(context, vNumberOfGamesToWin, iNrOfGamesToWinPref, max, txtPlayerA);

        spNumberOfServesPerPlayer = findViewById(R.id.spNumberOfServesPerPlayer);
        initNumberOfServesPerPlayer(context, spNumberOfServesPerPlayer, PreferenceValues.numberOfServesPerPlayer(context), 1, 5, txtPlayerA);
        {
            TieBreakFormat tbfPref = PreferenceValues.getTiebreakFormat(context);
            if ( model != null ) {
                tbfPref = model.getTiebreakFormat();
            }
            spTieBreakFormat = findViewById(R.id.spTieBreakFormat);
            if ( spTieBreakFormat != null ) {
                // Currently instanceof Spinner, not EnumSpinner
                if ( spTieBreakFormat instanceof EnumSpinner esp ) {
                    esp.setSelected(tbfPref);
                } else {
                    int[] iaDisabled = null;
                    if ( Brand.isBadminton() ) {
                        // remove options that are not for badminton
                        iaDisabled = new int[] { TieBreakFormat.SelectOneOrTwo.ordinal(), TieBreakFormat.SelectOneOrThree.ordinal(), TieBreakFormat.SelectOneTwoOrThree.ordinal()  };
                    }
                    initEnumSpinner(spTieBreakFormat, TieBreakFormat.class, tbfPref, null, R.array.tiebreakFormatDisplayValues, iaDisabled);
                }
            }
        }
        {
            NonFinalSetFinish fsfPref = PreferenceValues.getNonFinalSetFinish(context);
            spNonFinalSetFinish = findViewById(R.id.spNonFinalSetFinish);
            if ( spNonFinalSetFinish != null ) {
                // Currently instanceof Spinner, not EnumSpinner
                if ( spNonFinalSetFinish instanceof EnumSpinner ) {
                    EnumSpinner<NonFinalSetFinish> sp = (EnumSpinner<NonFinalSetFinish>) spNonFinalSetFinish;
                    sp.setSelected(fsfPref);
                } else {
                    int[] iaDisabled = null;
                    initEnumSpinner(spNonFinalSetFinish, NonFinalSetFinish.class, fsfPref, null, R.array.nonFinalSetFinishDisplayValues, iaDisabled);
                }
            }
        }
        {
            FinalSetFinish fsfPref = PreferenceValues.getFinalSetFinish(context);
            spFinalSetFinish = findViewById(R.id.spFinalSetFinish);
            if ( spFinalSetFinish != null ) {
                // Currently instanceof Spinner, not EnumSpinner
                if ( spFinalSetFinish instanceof EnumSpinner ) {
                    EnumSpinner<FinalSetFinish> sp = (EnumSpinner<FinalSetFinish>) spFinalSetFinish;
                    sp.setSelected(fsfPref);
                } else {
                    int[] iaDisabled = null;
                    initEnumSpinner(spFinalSetFinish, FinalSetFinish.class, fsfPref, null, R.array.finalSetFinishDisplayValues, iaDisabled);
                }
            }
        }
        {
            NewBalls fsfPref = PreferenceValues.getNewBalls(context);
            spNewBalls = findViewById(R.id.spNewBalls);
            if ( spNewBalls != null ) {
                // Currently instanceof Spinner, not EnumSpinner
                if ( spNewBalls instanceof EnumSpinner ) {
                    EnumSpinner<NewBalls> sp = (EnumSpinner<NewBalls>) spNewBalls;
                    sp.setSelected(fsfPref);
                } else {
                    int[] iaDisabled = null;
                    initEnumSpinner(spNewBalls, NewBalls.class, fsfPref, null, R.array.NewBallsDisplayValues, iaDisabled);
                }
            }
        }

        int iTotNrOfValuesToSelectFrom = 0;
        {
            List<String> lValues = Preferences.syncAndClean_warmupValues(context);
            int iDuration = PreferenceValues.getWarmupDuration(context);

            cbWarmupDuration = findViewById(R.id.cbWarmupDuration);
            spWarmupDuration = findViewById(R.id.spWarmupDuration);
            iTotNrOfValuesToSelectFrom += initDuration(context, cbWarmupDuration, spWarmupDuration, txtPlayerA, lValues, iDuration);
        }
        {
            List<String> lValues = Preferences.syncAndClean_pauseBetweenGamesValues(context);
            int iDuration = PreferenceValues.getPauseDuration(context);

            cbPauseDuration = findViewById(R.id.cbPauseDuration);
            spPauseDuration = findViewById(R.id.spPauseDuration);
            iTotNrOfValuesToSelectFrom += initDuration(context, cbPauseDuration, spPauseDuration, txtPlayerA, lValues, iDuration);
        }
        if ( Brand.isGameSetMatch() ) {
            List<String> lValues = Preferences.syncAndClean_pauseBetweenSetsValues(context);
            int iDuration = PreferenceValues.getPauseDurationBetweenSets(context);

            cbPauseDurationBetweenSets = findViewById(R.id.cbPauseDurationBetweenSets);
            spPauseDurationBetweenSets = findViewById(R.id.spPauseDurationBetweenSets);
            iTotNrOfValuesToSelectFrom += initDuration(context, cbPauseDurationBetweenSets, spPauseDurationBetweenSets, txtPlayerA, lValues, iDuration);
        }

        int iHideIfValuesToSelectFromIsLessThen = Brand.isGameSetMatch() ? 3 : 2;
        if ( iTotNrOfValuesToSelectFrom <= iHideIfValuesToSelectFromIsLessThen ) {
            ViewParent parent = spPauseDuration.getParent();
            if ( parent instanceof ViewGroup) {
                ((ViewGroup) parent).setVisibility(GONE);
            }
        }

        tbBestOf_or_TotalOf = findViewById(R.id.tbBestOf_or_TotalOf);
        if ( tbBestOf_or_TotalOf != null ) {
            if ( m_model != null ) {
                tbBestOf_or_TotalOf.setChecked(m_model.playAllGames());
            } else {
                tbBestOf_or_TotalOf.setChecked(PreferenceValues.playAllGames(context));
            }
        }

        {
            if ( PreferenceValues.useOfficialAnnouncementsFeature(context).equals(Feature.DoNotUse)
              && PreferenceValues.useSpeechFeature(context).equals(Feature.DoNotUse) ) {
                ViewUtil.hideViewsForEver(this, R.id.ll_AnnouncementLanguage);
            } else {
                spAnnouncementLanguage = findViewById(R.id.spAnnouncementLanguage);
                if (spAnnouncementLanguage != null) {
                    AnnouncementLanguage language = PreferenceValues.officialAnnouncementsLanguage(context);
                    if (spAnnouncementLanguage instanceof EnumSpinner) {
                        EnumSpinner<AnnouncementLanguage> sp = (EnumSpinner<AnnouncementLanguage>) spAnnouncementLanguage;
                        sp.setSelected(language);
                    } else {
                        initEnumSpinner(spAnnouncementLanguage, AnnouncementLanguage.class, language, null, 0);
                    }
                }
            }
        }
        {
            HandicapFormat hdcPref = PreferenceValues.getHandicapFormat(context);
            spHandicap = findViewById(R.id.spHandicapFormat);
            if ( spHandicap != null ) {
                if ( spHandicap instanceof EnumSpinner ) {
                    EnumSpinner<HandicapFormat> sp = (EnumSpinner<HandicapFormat>) spHandicap;
                    sp.setSelected(hdcPref);
                } else {
                    initEnumSpinner(spHandicap, HandicapFormat.class, hdcPref, null, R.array.handicapFormatDisplayValues);
                }
            }
        }
        {
            EnumSet<Sport> sports = PreferenceValues.getDisciplineSequence(context);
            spDisciplineStart = findViewById(R.id.spDisciplineStart);
            Sport first = sports.iterator().next();
            if ( spDisciplineStart != null ) {
                if ( spDisciplineStart instanceof EnumSpinner ) {
                    EnumSpinner<Sport> sp = (EnumSpinner<Sport>) spDisciplineStart;
                    sp.setSelected(first);
                } else {
                    initEnumSpinner(spDisciplineStart, Sport.class, first, null, 0);
                }
            }
        }

        if ( bIsDoubles ) {
            if ( Brand.supportsDoubleServeSequence() ) {
                DoublesServeSequence dssPref = PreferenceValues.getDoublesServeSequence(context);
                spDoublesServeSequence = findViewById(R.id.spDoublesServeSequence);
                if ( spDoublesServeSequence != null ) {
                    if ( spDoublesServeSequence instanceof EnumSpinner ) {
                        EnumSpinner<DoublesServeSequence> sp = (EnumSpinner<DoublesServeSequence>) spDoublesServeSequence;
                        sp.setSelected(dssPref); // TODO: set selected
                    } else {
                        int[] iaDisabled = null;
                        if ( false && Brand.isBadminton() ) {
                            // remove options that are not for badminton
                            iaDisabled = new int[] { DoublesServeSequence.A2B1B2_then_A1A2B1B2.ordinal(), DoublesServeSequence.A1A2B1B2.ordinal(), DoublesServeSequence.A1B1A1B1.ordinal()  };
                        }
                        initEnumSpinner(spDoublesServeSequence, DoublesServeSequence.class, dssPref, DoublesServeSequence.NA, R.array.doublesServeSequence, iaDisabled);
                    }
                }
            }
        }

        cbUseLiveScoring = (CheckBox) findViewById(R.id.cbUseLivescore);
        if ( cbUseLiveScoring != null ) {
            cbUseLiveScoring.setChecked(PreferenceValues.isConfiguredForLiveScore(context));
        }

        cbUseEnglishScoring = (CompoundButton) findViewById(R.id.useHandInHandOutScoring);
        if ( cbUseEnglishScoring != null ) {
            boolean useHandInHandOutScoring = PreferenceValues.useHandInHandOutScoring(context);
            if ( model != null ) {
                useHandInHandOutScoring = model.isEnglishScoring();
            }
            cbUseEnglishScoring.setChecked(useHandInHandOutScoring);
        }
        spUseGoldenPoint = findViewById(R.id.goldenPointFormat);
        if ( spUseGoldenPoint != null ) {
            GoldenPointFormat goldenPointFormatPref = PreferenceValues.goldenPointFormat(context);
            initEnumSpinner(spUseGoldenPoint, GoldenPointFormat.class, goldenPointFormatPref, null, R.array.goldenPointFormatDisplayValues, null);
        }

        // initialize checkboxes array for 'Change Sides When'
        Feature ffChangesSide = PreferenceValues.useChangeSidesFeature(context);
        if ( Feature.DoNotUse.equals(ffChangesSide) == false ) {
            ViewGroup llChangesSidesWhen = findViewById(R.id.llChangesSidesWhen);
            if ( llChangesSidesWhen != null ) {
                ViewGroup llChangesSidesCheckboxes = llChangesSidesWhen.findViewById(R.id.llChangesSidesCheckboxes);
                if ( llChangesSidesCheckboxes != null ) {
                    EnumSet<ChangeSidesWhen_GSM> checkedValues = PreferenceValues.changeSidesWhen_GSM(context);
                    ChangeSidesWhen_GSM[] values = ChangeSidesWhen_GSM.values();
                    String [] saDisplayValues = context.getResources().getStringArray(R.array.changeSidesWhen_GSM_DisplayValues);
                    cbChangesSidesWhen = new CheckBox[values.length];
                    for (int i = 0; i < values.length; i++) {
                        CheckBox cb = new MaterialCheckBox(context);
                        String saDisplayValue = i < saDisplayValues.length ? saDisplayValues[i] : StringUtil.capitalize(values[i]);
                        cb.setText(saDisplayValue);
                        ChangeSidesWhen_GSM eValue = values[i];
                        boolean bChecked = checkedValues.contains(eValue);
                        cb.setChecked(bChecked);
                        cb.setTag(eValue);

                        cbChangesSidesWhen[i] = cb;
                        llChangesSidesCheckboxes.addView(cb);
                    }
                }
            }
        }
    }

    /** must be invoked after the view is added to its parent, else the color of the button will not show up */
    void initPlayerColors() {
        for(final Player p: Player.values() ) {
            Button btnColor = btnsColor[p.ordinal()];
            if ( btnColor == null ) { continue; }
            btnColor.setTag(R.string.lbl_player, p);

            Integer iInitialColor = m_iNoColor;
            if ( m_model != null ) {
                // e.g. when editing a match in progress, or getting settings from mylist or feed
                String sPlayerColor = m_model.getColor(p);
                if ( StringUtil.isNotEmpty(sPlayerColor) ) {
                    iInitialColor = Color.parseColor(sPlayerColor);
                } else if ( m_model.hasStarted() == false ) {
                    // new manual match
                    PlayerColorsNewMatch playerColorsNewMatch = PreferenceValues.playerColorsNewMatch(getContext());
                    iInitialColor = ColorPrefs.getInitialPlayerColor(getContext(), p, iInitialColor, playerColorsNewMatch);
                }
            } else {
                // new match
                PlayerColorsNewMatch playerColorsNewMatch = PreferenceValues.playerColorsNewMatch(getContext());
                iInitialColor = ColorPrefs.getInitialPlayerColor(getContext(), p, iInitialColor, playerColorsNewMatch);
            }
            btnColor.setTag(iInitialColor);
            MaterialUtil.setButtonColor(btnColor, iInitialColor); // todo: already coming from feed, e.g. a club color
            btnColor.invalidate();
            btnColor.setText(btnColor.getHint());
        }
    }

    private final OnClickListener m_onColorButtonClicker = new OnClickListener() {
        private Player m_forPlayer = null;
        private String m_sColor    = null;
        private int    m_iColor    = 0;
        @Override public void onClick(View btn) {
            final Context context     = getContext();
            final Button  colorButton = (Button) btn;
            m_forPlayer = (Player) colorButton.getTag(R.string.lbl_player);
            m_iColor    = (int) colorButton.getTag();
            m_sColor    = ColorUtil.getRGBString(m_iColor);

            // prepare the view, and if a color is chosen in the view
            ColorPickerView cpv = getColorPickerView(context);
            if ( m_sColor != null ) {
                cpv.setColor(Color.parseColor(m_sColor));
            }

            // update clicked button when dialog is closed
            DialogInterface.OnClickListener listener = new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    switch (which) {
                        case DialogInterface.BUTTON_NEGATIVE:
                            break;
                        case DialogInterface.BUTTON_NEUTRAL:
                            colorButton.setTag(m_iNoColor);
                            MaterialUtil.setButtonColor(colorButton, m_iNoColor);
                            colorButton.invalidate();
                            colorButton.setText(""); // hint text should still be showing
                          //int noColorTxt = ColorUtil.getBlackOrWhiteFor(m_iNoColor);
                          //colorButton.setTextColor(noColorTxt);
                            break;
                        case DialogInterface.BUTTON_POSITIVE:
                            colorButton.setTag(m_iColor);
                            MaterialUtil.setButtonColor(colorButton, m_iColor);
                            colorButton.invalidate();
                            colorButton.setText(colorButton.getHint());
                          //int colorTxt = ColorUtil.getBlackOrWhiteFor(m_iColor);
                          //colorButton.setTextColor(colorTxt);
                            break;
                    }
                }
            };
            MyDialogBuilder adb = new MyDialogBuilder(context);
            if ( ViewUtil.isWearable(context) == false ) {
                String sTitle = context.getString(R.string.lbl_color) + ": " + tvsPlayers[m_forPlayer.ordinal()].getText(); // not for wearable
                adb.setTitle(sTitle);
            }
            adb.setPositiveButton(R.string.cmd_ok    , listener)
               .setNeutralButton (R.string.cmd_none  , listener)
               .setNegativeButton(R.string.cmd_cancel, listener)
               .setView((View) cpv);

            // ensure cancel button will have the current choosen color
            ButtonUpdater buttonUpdater = new ButtonUpdater(context, AlertDialog.BUTTON_NEGATIVE, m_iColor, AlertDialog.BUTTON_POSITIVE, m_iColor);
            final AlertDialog dialog = adb.show(buttonUpdater);

            // update OK button when a color is selected
            cpv.setOnColorChangedListener(new ColorPickerView.OnColorChangedListener() {
                @Override public void onColorChanged(int newColor) {
                    m_iColor = newColor;
                    m_sColor = ColorUtil.getRGBString(m_iColor);
                    Button btnOK = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
                    MaterialUtil.setButtonColor(btnOK, Color.parseColor(m_sColor));
                  //btnOK.setTextColor(ColorUtil.getBlackOrWhiteFor(m_sColor));
                }
            });
        }
    };

    private ColorPickerView getColorPickerView(Context context) {
        ColorPickerView cpv = new SatValHueColorPicker(context);
        //if ( false ) cpv = new LineColorPicker(context, null);

        ViewGroup.LayoutParams layoutParams = new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        ((View) cpv).setLayoutParams(layoutParams);
        return cpv;
    }


    public static int initDuration(Context context, ToggleButton cbDuration, View spDuration, TextView tvRefTxtSize, List<String> lValues, int iDuration) {
        if ( (cbDuration != null) && ListUtil.size(lValues) == 2 ) {
            cbDuration.setVisibility(VISIBLE);
            if ( spDuration != null ) {
                spDuration.setVisibility(GONE); // assume a related spinner will allow user to set more than 2 values
            }
            cbDuration.setTextOff(lValues.get(0));
            cbDuration.setTextOn(lValues.get(1));
            cbDuration.setChecked(lValues.get(1).equals(String.valueOf(iDuration)));
            return 2;
        }

        if ( spDuration != null ) {
            spDuration.setVisibility(VISIBLE);
            if ( cbDuration != null ) {
                cbDuration.setVisibility(GONE); // assume a related spinner will allow user to set more than 2 values
            }

            initSpinnerOrTIL_WithAdapterAndIndex(context, spDuration, tvRefTxtSize, lValues, lValues.indexOf(String.valueOf(iDuration)));
            return ListUtil.size(lValues);
        }
        return 0;
    }

    private static void initClubs(final Context context, final PreferenceACTextView spClub, final TextView txtPlayer) {
        if ( spClub == null ) { return; }
        if ( txtPlayer != null ) {
            spClub.setOnFocusChangeListener(new OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean hasFocus) {
                    if ( (v instanceof AutoCompleteTextView actv) && (hasFocus == false) && ViewUtil.areAllEmpty(txtPlayer)) {
                        txtPlayer.setText(actv.getText());
                    }
                }
            });
        }
    }

    private static void initCountries(final Context context, final TextView spCountry, final TextView txtPlayer, boolean bIsDoubles) {
        if ( spCountry == null ) { return; }
        if ( spCountry instanceof CountryTextView ac ) {
            int iSuggestAfterAtLeast = PreferenceValues.numberOfCharactersBeforeAutocompleteCountry(context);

            // tmp: fix old default from 3 to 1
            int iRunCount = PreferenceValues.getRunCount(context, PreferenceKeys.numberOfCharactersBeforeAutocompleteCountry);
            if ( (iRunCount <= 1) && (iSuggestAfterAtLeast == 3) /* Old default */ ) {
                iSuggestAfterAtLeast = 1;
                RWValues.setNumber(PreferenceKeys.numberOfCharactersBeforeAutocompleteCountry, context, iSuggestAfterAtLeast);
            }

            ac.setThreshold(iSuggestAfterAtLeast);
            ac.setAutoCompleteLayoutResourceId(R.layout.expandable_match_selector_item);
            if ( txtPlayer != null ) {
                ac.addListener(new CountryTextView.Listener() {
                    @Override public void onSelected(String sCode, String sCountryName) {
                        if ( ViewUtil.areAllEmpty(txtPlayer) ) {
                            txtPlayer.setText(sCountryName);
                        }
                    }
                });

                if ( PreferenceValues.useCountries(context) /*&& (bIsDoubles == false)*/ ) {
                    // fill country if player is selected from autocomplete list with country code in it
                    if (txtPlayer instanceof PlayerTextView ptv) {
                        ptv.addListener(new CountryCodeCopier(ac));
                    }
                }
            }
            ac.addListener(new CountryTextView.Listener() {
                @Override public void onSelected(String sCode, String sCountryName) {
                    PreferenceValues.downloadImage(context, null, sCode);
                }
            });
        }
    }

    private static class CountryCodeCopier implements PlayerTextView.Listener {
        private CountryTextView ac = null;
        CountryCodeCopier(CountryTextView ac) {
            this.ac = ac;
        }
        @Override public void onSelected(String sName, PlayerTextView ptv) {
            if ( sName.matches(CountryTextView.S_EXTRACT_COUNTRYCODE_REGEXP) ) {
                String sCountryCode = sName.replaceAll(CountryTextView.S_EXTRACT_COUNTRYCODE_REGEXP, "$2");
                if ( ViewUtil.areAllEmpty(ac) && StringUtil.isNotEmpty(sCountryCode) ) {
                    ac.setCountryCode(sCountryCode);
                    ptv.setText(sName.replaceAll(CountryTextView.S_EXTRACT_COUNTRYCODE_REGEXP, "$1"));
                }
            }
        }
    }
    /** if for the first player of a doubles team a name like Player A1/Player A2 is choosen, split it and 'prepop' the second player */
    private static class DoublesNameCopier implements PlayerTextView.Listener {
        private EditText etOther = null;
        DoublesNameCopier(EditText etOther) {
            this.etOther = etOther;
        }
        @Override public void onSelected(String sName, PlayerTextView ptv) {
            String[] saNames = sName.split(Model.REGEXP_SPLIT_DOUBLES_NAMES);
            if ( saNames.length == 2 ) {
                ptv.setText(saNames[0]);
                if ( ViewUtil.areAllEmpty(etOther) ) {
                    // only copy if empty
                    etOther.setText(saNames[1]);
                }
            }
        }
    }
    /** Invoked from EditFormat as well. For GSM this is 'nr of games to win set' */
    public static void initGameEndScore(Context context, final View spGameEndScore, int iGameEndPref, int iValueOffset, TextView refTxtSize, CheckBox cbStartTieBreakOnGameEarlyGSM) {
        if ( spGameEndScore == null ) { return; }

        List<String> list = new ArrayList<String>();
        int iSelectedIndex = 0;
        for (int iIdx = 0; iIdx <= Math.max(19, iGameEndPref); iIdx++) {
            int iValue = iIdx + iValueOffset;
            if (iValue == iGameEndPref) {
                iSelectedIndex = iIdx;
            }
            list.add(" " + iValue + " ");
        }
        final String sMORE = context.getResources().getString(R.string.uc_more);
        list.add(sMORE);
        final ArrayAdapter<String> dataAdapter = getStringArrayAdapter(context, list, refTxtSize);
        initSpinnerOrTIL_WithAdapterAndIndex(context, spGameEndScore, refTxtSize, list, iSelectedIndex);

        AdapterView.OnItemSelectedListener onGameEndScoreSelectedListener = new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Object selectedItem = getSpinnerOrTIL_Value(spGameEndScore);
                if (selectedItem.toString().equals(sMORE)) {
                    dataAdapter.remove(sMORE); // add it again after numbers have been added
                    for (int i = position + 2; i <= position + 101; i++) {
                        dataAdapter.add("" + i);
                    }
                    dataAdapter.add(sMORE);
                    dataAdapter.notifyDataSetChanged();
                }
                if (Brand.isGameSetMatch()) {
                    boolean bAllowStartTiebreakOneGameEarly = true; //position + iValueOffset < GSMModel.NUMBER_OF_GAMES_TO_WIN_SET_DEFAULT;
                    if (cbStartTieBreakOnGameEarlyGSM != null) {
                        cbStartTieBreakOnGameEarlyGSM.setVisibility(bAllowStartTiebreakOneGameEarly ? View.VISIBLE : View.GONE);
                    }
                }
            }

            @Override public void onNothingSelected(AdapterView<?> parent) {}
        };
        if (spGameEndScore instanceof AdapterView adapterView) {
            adapterView.setOnItemSelectedListener(onGameEndScoreSelectedListener);
        } else if ( spGameEndScore instanceof TextInputLayout tilGameEndScore ) {
            EditText editText = tilGameEndScore.getEditText();
            if (editText instanceof AutoCompleteTextView autoCompleteTextView) {
                autoCompleteTextView.setOnItemSelectedListener(onGameEndScoreSelectedListener); // does not seem to work, hence the following

                autoCompleteTextView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                    @Override public void onItemClick(AdapterView<?> adapterView, View view, int position, long id) {
                        Log.w(TAG, "test");
                        onGameEndScoreSelectedListener.onItemSelected(adapterView, view, position, id);
                    }
                });
            }
        }
    }

    public static final int MAX_NR_OF_GAMES_TO_WIN = 50;
    /** Invoked from EditFormat as well. For GSM this is number of sets to win match */
    public static void initNumberOfGamesToWin(Context context, View vNumberOfGamesToWin, int iNrOfGamesToWinPref, int max, TextView refTxtSize) {
        if ( vNumberOfGamesToWin == null ) { return; }
        List<String> list = new ArrayList<String>();
        int iSelectedIndex = 0;
        for ( int iIdx=0; iIdx < max; iIdx++ ) {
            int iNrOfGamesToWin = (iIdx + 1);
            int iBestOf = iNrOfGamesToWin * 2 - 1;
            if ( iNrOfGamesToWin == iNrOfGamesToWinPref) {
                iSelectedIndex = iIdx;
            }
            list.add("" + iBestOf);
        }
        initSpinnerOrTIL_WithAdapterAndIndex(context, vNumberOfGamesToWin, refTxtSize, list, iSelectedIndex);
    }

    private static void initSpinnerOrTIL_WithAdapterAndIndex(Context context, View vSpinnerOrTIL, TextView refTxtSize, List<String> list, int iSelectedIndex) {
        ArrayAdapter<String> dataAdapter = getStringArrayAdapter(context, list, refTxtSize);
        if ( vSpinnerOrTIL instanceof Spinner sp) {
            sp.setAdapter(dataAdapter);
            sp.setSelection(iSelectedIndex);
        } else if ( vSpinnerOrTIL instanceof TextInputLayout til ) {
            AutoCompleteTextView editText = (AutoCompleteTextView) til.getEditText();
            String item = dataAdapter.getItem(iSelectedIndex);
            editText.setText(item);
            editText.setAdapter(dataAdapter);
        }
    }
    private static String getSpinnerOrTIL_Value(View vSpinnerOrTIL) {
        String text = "";
        if ( vSpinnerOrTIL instanceof Spinner spinner ) {
            text = spinner.getSelectedItem().toString();
        } else if ( vSpinnerOrTIL instanceof TextInputLayout til) {
            AutoCompleteTextView editText = (AutoCompleteTextView) til.getEditText();
            text = editText.getText().toString();
        }
        return text.trim();
    }
    private static int getSpinnerOrTIL_selectedIndex(View vSpinnerOrTIL) {
        int iIdx = -1;
        if ( vSpinnerOrTIL instanceof Spinner spinner ) {
            iIdx = spinner.getSelectedItemPosition();
        } else if ( vSpinnerOrTIL instanceof TextInputLayout til) {
            AutoCompleteTextView editText = (AutoCompleteTextView) til.getEditText();
            String text = editText.getText().toString().trim(); // for enum, this will be a 'display' value
            ListAdapter adapter = editText.getAdapter();
            for (int i = 0; i < 20; i++) {
                // TODO: does not work if some Enum values were disabled
                Object item = adapter.getItem(i);
                if ( String.valueOf(item).trim().equals(text)) {
                    iIdx = i;
                    break;
                }
            }
        }
        return iIdx;
    }

    public static void initNumberOfServesPerPlayer(Context context, View sp, int iCurrent, int iMin, int max, TextView txtRefTxtSize) {
        if ( sp == null ) { return; }
        List<String> list = new ArrayList<String>();
        int iSelectedIndex = 0;
        for ( int iIdx=iMin; iIdx <= max; iIdx++ ) {
            if ( iIdx == iCurrent) {
                iSelectedIndex = iIdx-iMin;
            }
            list.add("" + iIdx);
        }
        initSpinnerOrTIL_WithAdapterAndIndex(context, sp, txtRefTxtSize, list, iSelectedIndex);
    }

    private void initForEasyClearingFields() {
        TextView lblPlayersD = findViewById(R.id.lblPlayersD);
        if ( lblPlayersD != null ) {
            lblPlayersD.setOnLongClickListener(new OnLongClickListener() {
                @Override public boolean onLongClick(View view) {
                    clearPlayerFields();
                    return true;
                }
            });
        }
        TextView lblPlayersS = findViewById(R.id.lblPlayersS);
        if ( lblPlayersS != null ) {
            lblPlayersS.setOnLongClickListener(new OnLongClickListener() {
                @Override public boolean onLongClick(View view) {
                    clearPlayerFields();
                    return true;
                }
            });
        }
        TextView lblCountries = findViewById(R.id.lblCountries);
        if ( lblCountries != null ) {
            lblCountries.setOnLongClickListener(new OnLongClickListener() {
                @Override public boolean onLongClick(View view) {
                    clearCountryFields();
                    return true;
                }
            });
        }
        TextView lblClubs = (TextView) findViewById(R.id.lblClubs);
        if ( lblClubs != null ) {
            lblClubs.setOnLongClickListener(new OnLongClickListener() {
                @Override public boolean onLongClick(View view) {
                    clearClubFields();
                    return true;
                }
            });
        }
        TextView lblEvent = (TextView) findViewById(R.id.lblEvent);
        if ( lblEvent != null ) {
            lblEvent.setOnLongClickListener(new OnLongClickListener() {
                @Override public boolean onLongClick(View view) {
                    clearEventFields();
                    return true;
                }
            });
        }
        TextView lblRef = (TextView) findViewById(R.id.lblReferee);
        if ( lblRef != null ) {
            lblRef.setOnLongClickListener(new OnLongClickListener() {
                @Override public boolean onLongClick(View view) {
                    clearRefereeFields();
                    return true;
                }
            });
        }
    }

/*
    DoublesServeSequence getDoublesServeSequence() {
        if ( (spDoublesServeSequence != null) && (spDoublesServeSequence.getVisibility() != View.GONE) ) {
            return DoublesServeSequence.values()[spDoublesServeSequence.getSelectedItemPosition()];
        }
        return DoublesServeSequence.NA;
    }
*/

    /** uses Model */
    Intent getIntent(String sSource, String sSourceID, boolean bBackPressed, boolean bIsEditMatch) {
        TextView[] textViews = {txtPlayerA, txtPlayerB};
        int msg_enter_player_names = R.string.msg_enter_both_player_names;
        if ( m_bIsDoubles ) {
            textViews = new TextView[] {txtPlayerA, txtPlayerA2, txtPlayerB, txtPlayerB2};
            msg_enter_player_names = R.string.msg_enter_all_player_names;
        } else {
            // use club names as player names if player names are not entered
            TextView[] tvClubs = { txtClubA, txtClubB };
            if ( ViewUtil.areAllNonEmpty(tvClubs) && ViewUtil.areAllEmpty(textViews) ) {
                for(int i=0; i < tvClubs.length; i++) {
                    textViews[i].setText(tvClubs[i].getText());
                }
            }
        }
        for ( TextView txt: textViews ) {
            if ( txt == null ) { continue; }
            if ( txt.getText().toString().trim().length() == 0 ){
                //txt.setError(getString(msg_enter_player_names)); // To aggressive
                MaterialUtil.setFieldMessage((EditText) txt, getContext().getString(msg_enter_player_names));
                if ( bBackPressed == false ) {
                    Toast.makeText(getContext(), msg_enter_player_names, Toast.LENGTH_SHORT).show();
                }
                return null;
            } else {
                MaterialUtil.setFieldMessage((EditText) txt, null);
            }
        }
        // get values from either a NumberPicker or Spinner element
        int iNrOfPoints2Win = PreferenceValues.numberOfPointsToWinGame(getContext());
/*
        if ( npGameEndScore != null ) {
            iNrOfPoints2Win = npGameEndScore.getValue();
        } else
*/
        if ( vGameEndScore != null ) {
          //String s = spGameEndScore.getSelectedItem().toString().trim();
            String s = getSpinnerOrTIL_Value(vGameEndScore);
            iNrOfPoints2Win = Integer.parseInt(s);
        }

        int iNrOfGamesToWinMatch = PreferenceValues.numberOfGamesToWinMatch(getContext()); // TODO: test for both spinner and numberpicker
        /*if ( npNumberOfGamesToWin != null ) {
            iNrOfGamesToWinMatch = (npNumberOfGamesToWin.getValue() + 1);
        } else*/
        String text = String.valueOf(iNrOfGamesToWinMatch);
               text = getSpinnerOrTIL_Value(vNumberOfGamesToWin);
        iNrOfGamesToWinMatch = (Integer.parseInt(text) + 1) / 2;

        Intent intent = new Intent();
        Model model = ModelFactory.getTemp("To return match json with chosen options");
        //Model model = ModelFactory.getModel(Brand.getSport()); // 2022-10-04 not using getTemp() here anymore. The additional settings are
        fillModel(/*iNrOfPoints2Win, iNrOfGamesToWinMatch*/ model);
        if ( model instanceof GSMModel gsmModel ) {
            gsmModel.setNrOfPointsToWinGame(iNrOfPoints2Win);
            gsmModel.setNrOfGamesToWinMatch(iNrOfGamesToWinMatch);
            if ( (spNonFinalSetFinish != null) && (spNonFinalSetFinish.getVisibility() != View.GONE) ) {
                int iSelectedItemPosition = getSpinnerOrTIL_selectedIndex(spNonFinalSetFinish);
                if ( iSelectedItemPosition != -1 ) {
                    NonFinalSetFinish nfsf = NonFinalSetFinish.values()[iSelectedItemPosition];
                    gsmModel.setNonFinalSetFinish(nfsf);
                }
            }
            if ( (spFinalSetFinish != null) && (spFinalSetFinish.getVisibility() != View.GONE) ) {
                int iSelectedItemPosition = getSpinnerOrTIL_selectedIndex(spFinalSetFinish);
                if ( iSelectedItemPosition != -1 ) {
                    FinalSetFinish fsf = FinalSetFinish.values()[iSelectedItemPosition];
                    gsmModel.setFinalSetFinish(fsf);
                }
            }
            if ( (spNewBalls != null) && (spNewBalls.getVisibility() != View.GONE) ) {
                int iSelectedItemPosition = getSpinnerOrTIL_selectedIndex(spNewBalls);
                if ( iSelectedItemPosition != -1 ) {
                    NewBalls fsf = NewBalls.values()[iSelectedItemPosition];
                    gsmModel.setNewBalls(fsf);
                }
            }
            if ( spUseGoldenPoint != null) {
                int iSelectedItemPosition = getSpinnerOrTIL_selectedIndex(spUseGoldenPoint);
                if ( iSelectedItemPosition != -1 ) {
                    GoldenPointFormat goldenPointFormat = GoldenPointFormat.values()[iSelectedItemPosition];
                    gsmModel.setGoldenPointFormat(goldenPointFormat);
                }
            }
            gsmModel.setStartTiebreakOneGameEarly(   cbStartTieBreakOnGameEarlyGSM!= null
                                                  && cbStartTieBreakOnGameEarlyGSM.getVisibility() == View.VISIBLE
                                                  && cbStartTieBreakOnGameEarlyGSM.isChecked());
        } else {
            model.setNrOfPointsToWinGame(iNrOfPoints2Win);
            model.setNrOfGamesToWinMatch(iNrOfGamesToWinMatch);
        }
        if ( StringUtil.isNotEmpty(sSource) ) {
            model.setSource(sSource, sSourceID);
        }
        if ( bIsEditMatch ) {
            intent.putExtra(IntentKeys.EditMatch.toString(), model);
        } else {
            String sJson = model.toJsonString(null);
            intent.putExtra(IntentKeys.NewMatch.toString(), sJson); // this is read by ScoreBoard.onActivityResult
        }

        return intent;
    }


    private void fillModel(/*int iNrOfPoints2Win, int iNrOfGamesToWinMatch*/Model m) {
        if ( m_bIsDoubles == false ) {
            m.setPlayerName(Player.A, txtPlayerA.getText().toString());
            m.setPlayerName(Player.B, txtPlayerB.getText().toString());
        }
        for(Player p : Player.values() ) {
            Button btnColor = btnsColor[p.ordinal()];
            if ( btnColor != null ) {
                Integer iColor = (Integer) btnColor.getTag();
                if ( (iColor != null) && (iColor.equals(m_iNoColor) == false ) ) {
                    String sColor = ColorUtil.getRGBString(iColor);
                    m.setPlayerColor(p, sColor);
                }
            }
        }
        if ( (txtCountryA != null) && (txtCountryB != null) ) {
            String sCountryA = txtCountryA.getText().toString();
            String sCountryB = txtCountryB.getText().toString();
            if ( (txtCountryA instanceof CountryTextView) && (txtCountryB instanceof CountryTextView) ) {
                String sCCA = ((CountryTextView)txtCountryA).getCountryCode();
                String sCCB = ((CountryTextView)txtCountryB).getCountryCode();
                if ( StringUtil.isNotEmpty(sCCA) ) {
                    sCountryA = sCCA;
                }
                if ( StringUtil.isNotEmpty(sCCB) ) {
                    sCountryB = sCCB;
                }
            }
            m.setPlayerCountry(Player.A, sCountryA);
            m.setPlayerCountry(Player.B, sCountryB);
        }
        m.setPlayerAvatar(Player.A, saAvatars[Player.A.ordinal()]);
        m.setPlayerAvatar(Player.B, saAvatars[Player.B.ordinal()]);

        if ( (txtClubA != null) && (txtClubB != null) ) {
            m.setPlayerClub(Player.A, txtClubA.getTextAndPersist().toString());
            m.setPlayerClub(Player.B, txtClubB.getTextAndPersist().toString());
        }
        if ( txtEventName != null ) {
            m.setEvent( txtEventName    .getTextAndPersist().toString()
                      , txtEventDivision.getTextAndPersist().toString()
                      , txtEventRound   .getTextAndPersist().toString()
                      , txtEventLocation.getTextAndPersist().toString()
            );
        }
        if ( txtRefereeName != null ) {
            m.setReferees( txtRefereeName .getTextAndPersist().toString()
                         , txtMarkerName  .getTextAndPersist().toString()
                         , txtAssessorName.getTextAndPersist().toString()
                         );
        }
/*
        m.setNrOfPointsToWinGame(iNrOfPoints2Win);
        m.setNrOfGamesToWinMatch(iNrOfGamesToWinMatch);
*/
        if ( txtCourt != null ) {
            m.setCourt(txtCourt.getTextAndPersist().toString());
        }
        if ((spTieBreakFormat != null) && (spTieBreakFormat.getVisibility() != View.GONE)) {
            int iSelectedItemPosition = getSpinnerOrTIL_selectedIndex(spTieBreakFormat);
            if (iSelectedItemPosition != -1) {
                TieBreakFormat tbf = TieBreakFormat.values()[iSelectedItemPosition];
                m.setTiebreakFormat(tbf);
            }
        }

        if ( (spHandicap != null) && (spHandicap.getVisibility() != View.GONE) ) {
            int iSelectedItemPosition = getSpinnerOrTIL_selectedIndex(spHandicap);
            if (iSelectedItemPosition != -1) {
                HandicapFormat hdc = HandicapFormat.values()[iSelectedItemPosition];
                m.setHandicapFormat(hdc);
            }
        }
        if ( Brand.isRacketlon() && spDisciplineStart != null ) {
            RacketlonModel rm = (RacketlonModel) m;
            int iSelectedItemPosition = getSpinnerOrTIL_selectedIndex(spDisciplineStart);
            if (iSelectedItemPosition != -1) {
                Sport sport = Sport.values()[iSelectedItemPosition];
                if ( sport.equals(Sport.Tabletennis) == false ) {
                    rm.setDiscipline(0, sport);
                }
            }
        }
        if ( Brand.isTabletennis() && (spNumberOfServesPerPlayer != null) ) {
            int iSelectedItemPosition = getSpinnerOrTIL_selectedIndex(spNumberOfServesPerPlayer);
            String sSelectedValue = getSpinnerOrTIL_Value(spNumberOfServesPerPlayer);
            if (iSelectedItemPosition != -1) {
                int iNrOfServesPerPlayer = Integer.parseInt(sSelectedValue);
                m.setNrOfServesPerPlayer(iNrOfServesPerPlayer);
            }
        }
        if ( (spAnnouncementLanguage != null) && (spAnnouncementLanguage.getVisibility() != View.GONE) ) {
            int iSelectedItemPosition = getSpinnerOrTIL_selectedIndex(spAnnouncementLanguage);
            if (iSelectedItemPosition != -1) {
                AnnouncementLanguage languageNew = AnnouncementLanguage.values()[iSelectedItemPosition];
                PreferenceValues.setAnnouncementLanguage(languageNew, getContext());
            }
        }

        getValueFromSelectListOrToggleAndStoreAsPref(getContext(), cbWarmupDuration, spWarmupDuration, PreferenceKeys.timerWarmup           , PreferenceValues.getWarmupDuration(getContext()));
        getValueFromSelectListOrToggleAndStoreAsPref(getContext(), cbPauseDuration, spPauseDuration  , PreferenceKeys.timerPauseBetweenGames, PreferenceValues.getPauseDuration (getContext()));
        if ( Brand.isGameSetMatch() ) {
            getValueFromSelectListOrToggleAndStoreAsPref(getContext(), cbPauseDurationBetweenSets, spPauseDurationBetweenSets  , PreferenceKeys.timerPauseBetweenSets, PreferenceValues.getPauseDurationBetweenSets (getContext()));
        }

        if ( tbBestOf_or_TotalOf != null ) {
            m.setPlayAllGames(tbBestOf_or_TotalOf.isChecked());
        }

        m.setEnglishScoring((cbUseEnglishScoring != null) && cbUseEnglishScoring.isChecked());
        if ( (cbUseLiveScoring != null) && cbUseLiveScoring.isChecked() ) {
            PreferenceValues.initForLiveScoring(getContext(), false);
        } else {
            PreferenceValues.initForNoLiveScoring(getContext());
        }
        PreferenceValues.setOverwrites(FeedMatchSelector.mFeedPrefOverwrites);

        // for doubles
        if ( m_bIsDoubles ) {
            if ( (spDoublesServeSequence != null) && (spDoublesServeSequence.getVisibility() != View.GONE) ) {
                if ( Brand.supportsDoubleServeSequence() ) {
                    int iSelectedItemPosition = getSpinnerOrTIL_selectedIndex(spDoublesServeSequence);
                    if ( iSelectedItemPosition != -1 ) {
                        DoublesServeSequence dss = DoublesServeSequence.values()[iSelectedItemPosition];
                        m.setDoublesServeSequence(dss);
                    }
                }
            }
            if ( (txtPlayerA2 != null) && (txtPlayerB2 != null) ) {
                m.setPlayerName(Player.A, txtPlayerA.getText() + "/" + txtPlayerA2.getText());
                m.setPlayerName(Player.B, txtPlayerB.getText() + "/" + txtPlayerB2.getText());
            }
        }
        if ( m_model != null ) {
            m.setSource(m_model.getSource() , m_model.getSourceID() );
            m.setAdditionalPostParams (m_model.getAdditionalPostParams());
            for(Player p: Player.values()) {
                m.setPlayerId(p, m_model.getPlayerId(p));
            }
        }

        if ( ListUtil.isNotEmpty(cbChangesSidesWhen) ) {
            EnumSet<ChangeSidesWhen_GSM> newPrefValues = EnumSet.noneOf(ChangeSidesWhen_GSM.class);
            for(CheckBox cb: cbChangesSidesWhen) {
                if ( cb.isChecked() ) {
                    ChangeSidesWhen_GSM checkedEnum = (ChangeSidesWhen_GSM) cb.getTag();
                    newPrefValues.add(checkedEnum);
                }
            }
            PreferenceValues.setStringSet(PreferenceKeys.changeSidesWhen_GSM, newPrefValues, getContext());
        }
    }

    public static void getValueFromSelectListOrToggleAndStoreAsPref(Context ctx, ToggleButton cbDuration, View spDuration, PreferenceKeys prefKey, int iCurrentPrefValue) {
        if ( (spDuration != null) && (spDuration.getVisibility() != View.GONE) ) {
            String sDuration = getSpinnerOrTIL_Value(spDuration);
            if ( StringUtil.isNotEmpty(sDuration) ) {
                int iDuration = Integer.parseInt(sDuration);
                if ( iDuration != iCurrentPrefValue) {
                    PreferenceValues.setNumber(prefKey, ctx, iDuration);
                }
            }
        }
        if ((cbDuration != null) && (cbDuration.getVisibility() != View.GONE)) {
            CharSequence sDuration = cbDuration.isChecked() ? cbDuration.getTextOn() : cbDuration.getTextOff();
            if (StringUtil.isNotEmpty(sDuration)) {
                int iDuration = Integer.parseInt(sDuration.toString());
                if (iDuration != iCurrentPrefValue) {
                    PreferenceValues.setNumber(prefKey, ctx, iDuration);
                }
            }
        }
    }
}
