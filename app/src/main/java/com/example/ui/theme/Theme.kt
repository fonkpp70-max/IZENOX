package com.example.ui.theme

import androidx.compose.runtime.Composable
import com.example.design.ChronicleTheme

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    ChronicleTheme(content = content)
}
