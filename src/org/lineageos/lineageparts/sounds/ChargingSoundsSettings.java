/*
 * SPDX-FileCopyrightText: 2016 The CyanogenMod Project
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.sounds;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.ArraySet;
import android.util.Log;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.preference.Preference;

import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.search.BaseSearchIndexProvider;
import org.lineageos.lineageparts.search.Searchable;

import java.util.Set;

public class ChargingSoundsSettings
        extends SettingsPreferenceFragment implements Searchable {
    private static final String TAG = "ChargingSoundsSettings";

    private static final String KEY_CHARGING_VIBRATION_ENABLED = "charging_vibration_enabled";
    private static final String KEY_WIRELESS_CHARGING_SOUNDS = "wireless_charging_sounds";

    // Used for power notification uri string if set to silent
    private static final String RINGTONE_SILENT_URI_STRING = "silent";

    private static final String DEFAULT_WIRED_CHARGING_SOUND =
            "/product/media/audio/ui/ChargingStarted.ogg";
    private static final String DEFAULT_WIRELESS_CHARGING_SOUND =
            "/product/media/audio/ui/WirelessChargingStarted.ogg";
    private static final String DEFAULT_LOW_BATTERY_SOUND =
            "/product/media/audio/ui/LowBattery.ogg";

    private static final class Sound {
        final String key;
        final String setting;
        final String defaultFile;
        final int titleRes;
        Preference preference;
        Uri defaultUri;

        Sound(String key, String setting, String defaultFile, int titleRes) {
            this.key = key;
            this.setting = setting;
            this.defaultFile = defaultFile;
            this.titleRes = titleRes;
        }
    }

    private final Sound[] mSounds = {
            new Sound("charging_sounds", Settings.Global.CHARGING_STARTED_SOUND,
                    DEFAULT_WIRED_CHARGING_SOUND, R.string.wired_charging_sounds_title),
            new Sound(KEY_WIRELESS_CHARGING_SOUNDS, Settings.Global.WIRELESS_CHARGING_STARTED_SOUND,
                    DEFAULT_WIRELESS_CHARGING_SOUND, R.string.wireless_charging_sounds_title),
            new Sound("blueos_charging_stopped_sound", "blueos_charging_stopped_sound",
                    null, R.string.blueos_charging_stopped_sound_title),
            new Sound("blueos_battery_full_sound", "blueos_battery_full_sound",
                    null, R.string.blueos_battery_full_sound_title),
            new Sound("blueos_low_battery_sound", Settings.Global.LOW_BATTERY_SOUND,
                    DEFAULT_LOW_BATTERY_SOUND, R.string.blueos_low_battery_sound_title),
    };

    private Sound mPicking;

    private final ActivityResultLauncher<Intent> mActivityResultLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() != Activity.RESULT_OK || mPicking == null) {
                            return;
                        }
                        Intent data = result.getData();
                        if (data == null) {
                            return;
                        }
                        Uri uri = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                                Uri.class);

                        if (uri == null) {
                            updateSound(mPicking, RINGTONE_SILENT_URI_STRING);
                            return;
                        }

                        String mimeType = requireContext().getContentResolver().getType(uri);
                        if (mimeType == null) {
                            Log.e(TAG, "call to updateSound for URI:" + uri
                                    + " ignored: failure to find mimeType "
                                    + "(no access from this context?)");
                            return;
                        }

                        if (!isSupportedMimeType(mimeType)) {
                            Log.e(TAG, "call to updateSound for URI:" + uri
                                    + " ignored: associated mimeType:" + mimeType
                                    + " is not an audio type");
                            return;
                        }

                        updateSound(mPicking, uri.toString());
            });

    private boolean isSupportedMimeType(String mimeType) {
        return mimeType.startsWith("audio/") || mimeType.equals("application/ogg");
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.charging_sounds_settings);

        Vibrator vibrator = requireActivity().getSystemService(Vibrator.class);
        if (vibrator == null || !vibrator.hasVibrator()) {
            removePreference(KEY_CHARGING_VIBRATION_ENABLED);
        }

        for (Sound sound : mSounds) {
            sound.preference = findPreference(sound.key);
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        for (Sound sound : mSounds) {
            if (sound.preference == null) continue;
            sound.defaultUri = sound.defaultFile != null
                    ? audioFileToUri(requireContext(), sound.defaultFile) : null;
            updateSound(sound, Settings.Global.getString(getContentResolver(), sound.setting));
        }
    }

    private Uri audioFileToUri(@NonNull Context context, String audioFile) {
        Cursor cursor = context.getContentResolver().query(
                MediaStore.Audio.Media.INTERNAL_CONTENT_URI,
                new String[] { MediaStore.Audio.Media._ID },
                MediaStore.Audio.Media.DATA + "=? ",
                new String[] { audioFile }, null);
        if (cursor == null) {
            return null;
        }
        if (!cursor.moveToFirst()) {
            cursor.close();
            return null;
        }
        int id = cursor.getInt(cursor.getColumnIndex(MediaStore.MediaColumns._ID));
        cursor.close();
        return Uri.withAppendedPath(MediaStore.Audio.Media.INTERNAL_CONTENT_URI,
                Integer.toString(id));
    }

    private void updateSound(Sound sound, String toneUriString) {
        final String toneTitle;

        if ((toneUriString == null || toneUriString.equals(sound.defaultFile))
                && sound.defaultUri != null) {
            toneUriString = sound.defaultUri.toString();
        } else if (toneUriString != null && toneUriString.startsWith("/")) {
            final Uri fileUri = audioFileToUri(requireContext(), toneUriString);
            if (fileUri != null) {
                toneUriString = fileUri.toString();
            }
        }

        if (toneUriString != null && !toneUriString.equals(RINGTONE_SILENT_URI_STRING)) {
            final Ringtone ringtone = RingtoneManager.getRingtone(getActivity(),
                    Uri.parse(toneUriString));
            if (ringtone != null) {
                toneTitle = ringtone.getTitle(getActivity());
            } else {
                toneTitle = "";
                toneUriString = Settings.System.DEFAULT_NOTIFICATION_URI.toString();
            }
        } else {
            toneTitle = getString(R.string.charging_sounds_ringtone_silent);
            toneUriString = RINGTONE_SILENT_URI_STRING;
        }

        sound.preference.setSummary(toneTitle);
        Settings.Global.putString(getContentResolver(), sound.setting, toneUriString);
    }

    @Override
    public boolean onPreferenceTreeClick(Preference preference) {
        for (Sound sound : mSounds) {
            if (preference == sound.preference) {
                launchNotificationSoundPicker(sound,
                        Settings.Global.getString(getContentResolver(), sound.setting));
                break;
            }
        }
        return super.onPreferenceTreeClick(preference);
    }

    private void launchNotificationSoundPicker(Sound sound, String toneUriString) {
        final Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);

        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,
                RingtoneManager.TYPE_NOTIFICATION);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, getString(sound.titleRes));
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, sound.defaultUri);
        if (toneUriString != null && !toneUriString.equals(RINGTONE_SILENT_URI_STRING)) {
            Uri uri = Uri.parse(toneUriString);
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, uri);
        }
        mPicking = sound;
        mActivityResultLauncher.launch(intent);
    }

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {

        @Override
        public Set<String> getNonIndexableKeys(Context context) {
            final Set<String> result = new ArraySet<>();

            if (!context.getResources().getBoolean(org.lineageos.platform.internal.R.bool
                    .config_deviceSupportsWirelessCharging)) {
                result.add(KEY_WIRELESS_CHARGING_SOUNDS);
            }
            return result;
        }
    };
}
