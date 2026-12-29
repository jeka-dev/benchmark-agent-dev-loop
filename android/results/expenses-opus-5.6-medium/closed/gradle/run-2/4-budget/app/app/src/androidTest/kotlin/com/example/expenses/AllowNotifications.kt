package com.example.expenses

import android.Manifest
import android.os.Build
import androidx.test.rule.GrantPermissionRule

/** Must run before the activity starts, so that it does not ask for the permission. */
fun allowNotifications(): GrantPermissionRule =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
    } else {
        GrantPermissionRule.grant()
    }
