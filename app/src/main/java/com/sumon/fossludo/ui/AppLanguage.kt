// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/** Platform per-app locale on API 33+, context-local override on API 24–32. */
object AppLanguage {
    val tags=listOf("","en","bn","hi")
    private const val KEY="appLanguage"
    private fun prefs(context:Context)=context.getSharedPreferences("ludo",Context.MODE_PRIVATE)
    fun current(context:Context):String{
        val tag=if(Build.VERSION.SDK_INT>=33){
            val list=context.getSystemService(LocaleManager::class.java)?.applicationLocales
            if(list==null||list.isEmpty)"" else list[0].language
        }else prefs(context).getString(KEY,"").orEmpty()
        return tag.takeIf{it in tags}?:""
    }
    fun wrap(base:Context):Context{
        if(Build.VERSION.SDK_INT>=33)return base
        val tag=current(base)
        if(tag.isEmpty())return base
        val config=Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }
    fun select(activity:Activity,tag:String){
        require(tag in tags)
        if(Build.VERSION.SDK_INT>=33){
            activity.getSystemService(LocaleManager::class.java)?.applicationLocales=LocaleList.forLanguageTags(tag)
        }else{
            // apply updates the in-process preference immediately, queues disk I/O,
            // and lets the recreated context see the new language without a main-thread commit.
            prefs(activity).edit().putString(KEY,tag).apply()
            activity.recreate()
        }
    }
}
