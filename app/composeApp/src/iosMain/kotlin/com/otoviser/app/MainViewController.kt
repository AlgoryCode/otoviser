package com.otoviser.app

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

private val container by lazy { AppContainer(IosSessionStorage()) }

@Suppress("FunctionName", "unused") // Called from Swift.
fun MainViewController(): UIViewController = ComposeUIViewController { App(container) }
