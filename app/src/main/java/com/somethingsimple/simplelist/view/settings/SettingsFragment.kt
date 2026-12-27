package com.somethingsimple.simplelist.view.settings

import android.os.Build
import android.os.Bundle
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.somethingsimple.simplelist.R

class SettingsFragment : PreferenceFragmentCompat() {
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.preferences, rootKey)
        findPreference<Preference>(getString(R.string.dynamic_key))?.isVisible =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }
}
