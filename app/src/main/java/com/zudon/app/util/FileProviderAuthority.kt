package com.zudon.app.util

import com.zudon.app.BuildConfig

/** The same as in `AndroidManifest.xml`: files are handed to other apps under this address. */
const val FILE_PROVIDER_AUTHORITY = BuildConfig.APPLICATION_ID + ".fileprovider"
