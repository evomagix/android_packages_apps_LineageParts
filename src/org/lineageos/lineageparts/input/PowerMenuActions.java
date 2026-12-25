/*
 * SPDX-FileCopyrightText: 2014-2015 The CyanogenMod Project
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-FileCopyrightText: 2026 CustomOS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import static org.lineageos.internal.util.PowerMenuConstants.*;

import android.Manifest;
import android.content.Context;
import android.content.pm.UserInfo;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.Settings;
import android.service.controls.ControlsProviderService;
import android.text.TextUtils;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.SwitchPreferenceCompat;

import com.android.internal.util.EmergencyAffordanceManager;
import com.android.settingslib.applications.ServiceListing;
import com.android.settingslib.widget.LayoutPreference;

import lineageos.app.LineageGlobalActions;

import org.lineageos.internal.util.PowerMenuConstants;
import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.utils.TelephonyUtils;

import java.util.ArrayList;
import java.util.List;

public class PowerMenuActions extends SettingsPreferenceFragment {
    final static String TAG = "PowerMenuActions";

    private static final String KEY_PREVIEW = "power_menu_preview";
    private static final String CATEGORY_POWER_MENU_ITEMS = "power_menu_items";
    private static final String KEY_ADVANCED_REBOOT = "advanced_reboot";
    private static final String KEY_BLOCK_LOCKSCREEN_POWER = "custom_lockscreen_block_power";

    private LayoutPreference mPreviewPref;
    private PreferenceCategory mPowerMenuItemsCategory;

    private SwitchPreferenceCompat mScreenshotPref;
    private SwitchPreferenceCompat mAirplanePref;
    private SwitchPreferenceCompat mUsersPref;
    private SwitchPreferenceCompat mBugReportPref;
    private SwitchPreferenceCompat mEmergencyPref;
    private SwitchPreferenceCompat mDeviceControlsPref;
    private SwitchPreferenceCompat mAdvancedRebootPref;
    private SwitchPreferenceCompat mBlockLockscreenPref;

    private LineageGlobalActions mLineageGlobalActions;

    private EmergencyAffordanceManager mEmergencyAffordanceManager;
    private boolean mForceEmergCheck = false;

    Context mContext;
    private UserManager mUserManager;

    private static final class PreviewChip {
        final int iconRes;
        final int labelRes;

        PreviewChip(int iconRes, int labelRes) {
            this.iconRes = iconRes;
            this.labelRes = labelRes;
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.power_menu_settings);
        requireActivity().setTitle(R.string.power_menu_title);
        mContext = requireActivity().getApplicationContext();
        mUserManager = UserManager.get(mContext);
        mLineageGlobalActions = LineageGlobalActions.getInstance(mContext);
        mEmergencyAffordanceManager = new EmergencyAffordanceManager(mContext);

        mPreviewPref = findPreference(KEY_PREVIEW);
        mPowerMenuItemsCategory = findPreference(CATEGORY_POWER_MENU_ITEMS);
        mAdvancedRebootPref = findPreference(KEY_ADVANCED_REBOOT);
        mBlockLockscreenPref = findPreference(KEY_BLOCK_LOCKSCREEN_POWER);

        if (mAdvancedRebootPref != null) {
            mAdvancedRebootPref.setOnPreferenceChangeListener((pref, newValue) -> {
                updatePreview(true, Boolean.TRUE.equals(newValue));
                return true;
            });
        }

        for (String action : PowerMenuConstants.getAllActions()) {
            if (action.equals(GLOBAL_ACTION_KEY_SCREENSHOT)) {
                mScreenshotPref = findPreference(GLOBAL_ACTION_KEY_SCREENSHOT);
            } else if (action.equals(GLOBAL_ACTION_KEY_AIRPLANE)) {
                mAirplanePref = findPreference(GLOBAL_ACTION_KEY_AIRPLANE);
            } else if (action.equals(GLOBAL_ACTION_KEY_USERS)) {
                mUsersPref = findPreference(GLOBAL_ACTION_KEY_USERS);
            } else if (action.equals(GLOBAL_ACTION_KEY_BUGREPORT)) {
                mBugReportPref = findPreference(GLOBAL_ACTION_KEY_BUGREPORT);
            } else if (action.equals(GLOBAL_ACTION_KEY_EMERGENCY)) {
                mEmergencyPref = findPreference(GLOBAL_ACTION_KEY_EMERGENCY);
            } else if (action.equals(GLOBAL_ACTION_KEY_DEVICECONTROLS)) {
                mDeviceControlsPref = findPreference(GLOBAL_ACTION_KEY_DEVICECONTROLS);
            }
        }

        if (!TelephonyUtils.isVoiceCapable(requireActivity())) {
            mPowerMenuItemsCategory.removePreference(mEmergencyPref);
            mEmergencyPref = null;
        }
    }

    @Override
    public void onStart() {
        super.onStart();

        if (mScreenshotPref != null) {
            mScreenshotPref.setChecked(mLineageGlobalActions.userConfigContains(
                    GLOBAL_ACTION_KEY_SCREENSHOT));
        }

        if (mAirplanePref != null) {
            mAirplanePref.setChecked(mLineageGlobalActions.userConfigContains(
                    GLOBAL_ACTION_KEY_AIRPLANE));
        }

        if (mUsersPref != null) {
            if (!UserHandle.MU_ENABLED || !UserManager.supportsMultipleUsers()) {
                mPowerMenuItemsCategory.removePreference(mUsersPref);
                mUsersPref = null;
            } else {
                List<UserInfo> users = mUserManager.getUsers();
                boolean enabled = (users.size() > 1);
                mUsersPref.setChecked(mLineageGlobalActions.userConfigContains(
                        GLOBAL_ACTION_KEY_USERS) && enabled);
                mUsersPref.setEnabled(enabled);
            }
        }

        if (mBugReportPref != null) {
            mBugReportPref.setChecked(mLineageGlobalActions.userConfigContains(
                    GLOBAL_ACTION_KEY_BUGREPORT));
        }

        if (mEmergencyPref != null) {
            mForceEmergCheck = mEmergencyAffordanceManager.needsEmergencyAffordance();
            mEmergencyPref.setChecked(mLineageGlobalActions.userConfigContains(
                    GLOBAL_ACTION_KEY_EMERGENCY) || mForceEmergCheck);
            mEmergencyPref.setEnabled(!mForceEmergCheck);
        }

        if (mDeviceControlsPref != null) {
            mDeviceControlsPref.setChecked(mLineageGlobalActions.userConfigContains(
                    GLOBAL_ACTION_KEY_DEVICECONTROLS));

            // Enable preference if any device control app is installed
            ServiceListing serviceListing = new ServiceListing.Builder(mContext)
                    .setIntentAction(ControlsProviderService.SERVICE_CONTROLS)
                    .setPermission(Manifest.permission.BIND_CONTROLS)
                    .setNoun("Controls Provider")
                    .setSetting("controls_providers")
                    .setTag("controls_providers")
                    .build();
            serviceListing.addCallback(services -> {
                mDeviceControlsPref.setEnabled(!services.isEmpty());
                updatePreview(false, isAdvancedRebootChecked());
            });
            serviceListing.reload();
        }

        if (mBlockLockscreenPref != null) {
            boolean blocked = Settings.Secure.getIntForUser(getContentResolver(),
                    KEY_BLOCK_LOCKSCREEN_POWER, 0, UserHandle.USER_CURRENT) == 1;
            mBlockLockscreenPref.setChecked(blocked);
        }

        updatePreferences();
        updatePreview(false, isAdvancedRebootChecked());
    }

    @Override
    public void onResume() {
        super.onResume();
        updatePreferences();
        updatePreview(false, isAdvancedRebootChecked());
    }

    @Override
    public boolean onPreferenceTreeClick(Preference preference) {
        boolean value;

        if (preference == mScreenshotPref) {
            value = mScreenshotPref.isChecked();
            mLineageGlobalActions.updateUserConfig(value, GLOBAL_ACTION_KEY_SCREENSHOT);

        } else if (preference == mAirplanePref) {
            value = mAirplanePref.isChecked();
            mLineageGlobalActions.updateUserConfig(value, GLOBAL_ACTION_KEY_AIRPLANE);

        } else if (preference == mUsersPref) {
            value = mUsersPref.isChecked();
            mLineageGlobalActions.updateUserConfig(value, GLOBAL_ACTION_KEY_USERS);

        } else if (preference == mBugReportPref) {
            value = mBugReportPref.isChecked();
            mLineageGlobalActions.updateUserConfig(value, GLOBAL_ACTION_KEY_BUGREPORT);
            Settings.Global.putInt(getContentResolver(),
                    Settings.Global.BUGREPORT_IN_POWER_MENU, value ? 1 : 0);

        } else if (preference == mEmergencyPref) {
            value = mEmergencyPref.isChecked();
            mLineageGlobalActions.updateUserConfig(value, GLOBAL_ACTION_KEY_EMERGENCY);

        } else if (preference == mDeviceControlsPref) {
            value = mDeviceControlsPref.isChecked();
            mLineageGlobalActions.updateUserConfig(value, GLOBAL_ACTION_KEY_DEVICECONTROLS);

        } else if (preference == mBlockLockscreenPref) {
            value = mBlockLockscreenPref.isChecked();
            Settings.Secure.putIntForUser(getContentResolver(),
                    KEY_BLOCK_LOCKSCREEN_POWER, value ? 1 : 0, UserHandle.USER_CURRENT);
            return true;

        } else {
            return super.onPreferenceTreeClick(preference);
        }
        updatePreview(true, isAdvancedRebootChecked());
        return true;
    }

    private void updatePreferences() {
        UserInfo currentUser = mUserManager.getUserInfo(UserHandle.myUserId());
        boolean developmentSettings = Settings.Global.getInt(
                getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1;
        boolean bugReport = Settings.Global.getInt(
                getContentResolver(), Settings.Global.BUGREPORT_IN_POWER_MENU, 0) == 1;
        boolean isPrimaryUser = currentUser == null || currentUser.isPrimary();
        if (mBugReportPref != null) {
            mBugReportPref.setEnabled(developmentSettings && isPrimaryUser);
            if (!developmentSettings) {
                mBugReportPref.setChecked(false);
                mBugReportPref.setSummary(R.string.power_menu_bug_report_devoptions_unavailable);
            } else if (!isPrimaryUser) {
                mBugReportPref.setChecked(false);
                mBugReportPref.setSummary(R.string.power_menu_bug_report_unavailable_for_user);
            } else {
                mBugReportPref.setChecked(bugReport);
                mBugReportPref.setSummary(R.string.power_menu_bug_report_summary);
            }
        }
        if (mEmergencyPref != null) {
            if (mForceEmergCheck) {
                mEmergencyPref.setSummary(R.string.power_menu_emergency_affordance_enabled);
            } else {
                mEmergencyPref.setSummary(R.string.power_menu_emergency_summary);
            }
        }
    }

    private boolean isAdvancedRebootChecked() {
        return mAdvancedRebootPref != null && mAdvancedRebootPref.isChecked();
    }

    private void updatePreview(boolean animate, boolean advancedReboot) {
        if (mPreviewPref == null || !isAdded()) {
            return;
        }
        ViewGroup root = mPreviewPref.findViewById(R.id.power_menu_preview_root);
        TextView countView = mPreviewPref.findViewById(R.id.power_menu_preview_count);
        TextView restartLabel = mPreviewPref.findViewById(R.id.power_menu_preview_restart_label);
        LinearLayout extrasContainer = mPreviewPref.findViewById(R.id.power_menu_preview_extras);
        if (root == null || countView == null || restartLabel == null || extrasContainer == null) {
            return;
        }

        final Context uiContext = root.getContext();
        if (animate && root.isAttachedToWindow()) {
            TransitionManager.beginDelayedTransition(root, new AutoTransition().setDuration(220));
        }

        restartLabel.setText(advancedReboot
                ? R.string.power_menu_preview_restart_advanced
                : R.string.power_menu_preview_restart);

        List<PreviewChip> active = new ArrayList<>();
        if (isActive(mScreenshotPref)) {
            active.add(new PreviewChip(R.drawable.ic_lp_screenshot,
                    R.string.power_menu_screenshot_title));
        }
        if (isActive(mAirplanePref)) {
            active.add(new PreviewChip(R.drawable.ic_lp_airplane,
                    R.string.power_menu_airplane_title));
        }
        if (isActive(mUsersPref)) {
            active.add(new PreviewChip(R.drawable.ic_person,
                    R.string.power_menu_users_title));
        }
        if (isActive(mBugReportPref)) {
            active.add(new PreviewChip(R.drawable.ic_lp_bug,
                    R.string.power_menu_bug_report_title));
        }
        if (isActive(mEmergencyPref)) {
            active.add(new PreviewChip(R.drawable.ic_lp_emergency,
                    R.string.power_menu_emergency_title));
        }
        if (isActive(mDeviceControlsPref)) {
            active.add(new PreviewChip(R.drawable.ic_lp_home_controls,
                    R.string.power_menu_devicecontrols_title));
        }

        // Power off + Restart are always shown, plus active optional actions
        countView.setText(uiContext.getString(
                R.string.power_menu_preview_active_count, 2 + active.size()));

        extrasContainer.removeAllViews();
        if (active.isEmpty()) {
            extrasContainer.setVisibility(View.GONE);
            return;
        }

        extrasContainer.setVisibility(View.VISIBLE);
        int gap = dp(uiContext, 8);
        for (int i = 0; i < active.size(); i += 2) {
            LinearLayout row = new LinearLayout(uiContext);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) {
                rowLp.topMargin = gap;
            }

            View first = buildPreviewChip(uiContext, active.get(i));
            LinearLayout.LayoutParams firstLp = new LinearLayout.LayoutParams(
                    0, dp(uiContext, 42), 1f);
            if (i + 1 < active.size()) {
                firstLp.setMarginEnd(gap / 2);
                row.addView(first, firstLp);

                View second = buildPreviewChip(uiContext, active.get(i + 1));
                LinearLayout.LayoutParams secondLp = new LinearLayout.LayoutParams(
                        0, dp(uiContext, 42), 1f);
                secondLp.setMarginStart(gap / 2);
                row.addView(second, secondLp);
            } else {
                row.addView(first, firstLp);
            }
            extrasContainer.addView(row, rowLp);
        }
    }

    private static boolean isActive(SwitchPreferenceCompat pref) {
        return pref != null && pref.isVisible() && pref.isEnabled() && pref.isChecked();
    }

    private static View buildPreviewChip(Context context, PreviewChip chip) {
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.HORIZONTAL);
        container.setGravity(Gravity.CENTER_VERTICAL);
        container.setBackgroundResource(R.drawable.bg_power_menu_chip);
        int padH = dp(context, 12);
        container.setPadding(padH, 0, padH, 0);

        int fgColor = context.getColor(
                com.android.settingslib.widget.theme.R.color
                        .settingslib_materialColorOnSecondaryContainer);

        ImageView icon = new ImageView(context);
        icon.setImageResource(chip.iconRes);
        icon.setImageTintList(ColorStateList.valueOf(fgColor));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int iconSize = dp(context, 16);
        container.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView label = new TextView(context);
        label.setText(chip.labelRes);
        label.setTextColor(fgColor);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelLp.setMarginStart(dp(context, 8));
        container.addView(label, labelLp);
        return container;
    }

    private static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics()));
    }
}
