package com.codewall
import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        // прогресс переживает переустановку и обновление: при пустых настройках читаем снимок
        try { AutoSave.restoreIfEmpty(this) } catch (e: Throwable) { CrashLog.add(this, "Восстановление автосейва", e) }
    }
}