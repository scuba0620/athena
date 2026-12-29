package com.limelight.preferences;

import android.content.Context;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;

import com.limelight.updates.AppUpdater;

public class UpdatePreference extends Preference {
    public UpdatePreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public void onClick() {
        AppUpdater.checkNow(getContext());
    }
}
