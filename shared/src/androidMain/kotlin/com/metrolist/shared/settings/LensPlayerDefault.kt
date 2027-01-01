package com.metrolist.shared.settings

import android.content.res.Configuration
import android.content.res.Resources

internal actual val usesLensPlayerByDefault: Boolean =
    Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_TYPE_MASK != Configuration.UI_MODE_TYPE_TELEVISION
