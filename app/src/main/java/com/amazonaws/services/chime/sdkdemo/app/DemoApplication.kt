/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.app

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

/** Holds the demo's view model for the life of the process, so the meeting outlives any one activity. */
class DemoApplication : Application(), ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()

    val viewModel: DemoViewModel by lazy {
        ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(this))[DemoViewModel::class.java]
    }
}
