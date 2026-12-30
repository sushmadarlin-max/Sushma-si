package com.example.ui.navigation

object Routes {
    const val SPLASH = "splash"
    const val WELCOME = "welcome"
    const val HOME = "home_dashboard"
    const val CHAT = "ai_chat"
    const val VOICE = "voice_assistant"
    const val TOOLS = "ai_tools"
    const val TOOL_WORKSPACE = "tool_workspace/{moduleName}"
    const val NOTES = "notes"
    const val REMINDERS = "reminders"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val PROFILE = "profile"
    const val PRIVACY = "privacy"

    fun toolWorkspace(moduleName: String): String = "tool_workspace/$moduleName"
}
