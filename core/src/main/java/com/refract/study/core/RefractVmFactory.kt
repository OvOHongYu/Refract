package com.refract.study.core

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

/** Minimal ViewModel factory for the manual AppContainer graph (no DI framework needed). */
class RefractVmFactory<VM : ViewModel>(
    private val container: AppContainer,
    private val create: (AppContainer) -> VM,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = create(container) as T
}
