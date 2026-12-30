/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.config

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/**
 * Option values: schema defaults, then values the user saved, then the deep link the app was
 * opened with. Settings, deep links and share links all read and write through this class.
 */
class DemoConfig(context: Context, private val builtInServerUrl: String) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val values = mutableStateMapOf<String, Any?>()

    /** Persisted options as the user set them; link values change [values] for this visit only. */
    private val stored = HashMap<String, Any?>()

    var meeting by mutableStateOf("")
    var name by mutableStateOf(prefs.getString(KEY_NAME, "") ?: "")
    var region by mutableStateOf("")

    init {
        OPTIONS.forEach { values[it.key] = it.default }
        loadPersisted()
    }

    fun bool(key: String): Boolean = values[key] as? Boolean ?: false
    fun string(key: String): String = values[key] as? String ?: ""
    fun int(key: String): Int? = values[key] as? Int

    /** The label of [value], by default the current value, of a select option. */
    fun choiceLabel(key: String, value: String = string(key)): String {
        val choices = (OPTIONS_BY_KEY[key]?.type as? OptionType.Select)?.choices
        return choices?.firstOrNull { it.first == value }?.second ?: value
    }

    fun set(key: String, value: Any?) {
        val option = OPTIONS_BY_KEY[key] ?: return
        values[key] = value
        if (option.persist) {
            stored[key] = value
            savePersisted()
        }
    }

    val serverUrl: String
        get() {
            val raw = string("serverUrl").ifBlank { builtInServerUrl }.trim()
            return if (raw.isEmpty() || raw.endsWith("/")) raw else "$raw/"
        }

    fun rememberName() = prefs.edit().putString(KEY_NAME, name).apply()

    fun rememberedDevice(kind: String): String? = prefs.getString("$KEY_DEVICE$kind", null)
    fun rememberDevice(kind: String, id: String) = prefs.edit().putString("$KEY_DEVICE$kind", id).apply()

    var lastBackgroundEffect: String
        get() = prefs.getString(KEY_LAST_BACKGROUND, "blur") ?: "blur"
        set(value) = prefs.edit().putString(KEY_LAST_BACKGROUND, value).apply()

    /** Applies `chimesdkdemo://join?...` or a web join link. Developer options turn developer mode on for this visit. */
    fun applyLink(uri: Uri) {
        uri.getQueryParameter("m")?.let { meeting = it }
        uri.getQueryParameter("name")?.let { name = it.take(MAX_NAME) }
        uri.getQueryParameter("region")?.let { region = it }
        var developerParam = false
        for (option in OPTIONS.filter { it.linkable }) {
            val raw = uri.getQueryParameter(option.param) ?: continue
            val parsed = option.parse(raw) ?: continue
            values[option.key] = parsed
            if (option.audience == Audience.Developer) developerParam = true
        }
        if (developerParam) values["developerMode"] = true
    }

    /** The demo server serves its browser app at the root, so the same link also opens the meeting in a browser. */
    fun shareUrl(): String {
        val builder = Uri.parse(serverUrl).buildUpon()
        if (meeting.isNotEmpty()) builder.appendQueryParameter("m", meeting)
        if (region.isNotEmpty()) builder.appendQueryParameter("region", region)
        var developerParam = false
        for (option in OPTIONS) {
            if (option.persist || !option.linkable) continue
            val value = values[option.key]
            if (value == option.default) continue
            builder.appendQueryParameter(option.param, option.serialize(value))
            if (option.audience == Audience.Developer) developerParam = true
        }
        if (bool("developerMode") && !developerParam) builder.appendQueryParameter("dev", "1")
        return builder.build().toString()
    }

    /** Resets every option but developer mode; returns an undo. */
    fun resetToDefaults(): () -> Unit {
        val before = HashMap(values)
        val storedBefore = HashMap(stored)
        val blob = prefs.getString(KEY_VALUES, null)
        OPTIONS.filter { it.key != "developerMode" }.forEach {
            values[it.key] = it.default
            stored.remove(it.key)
        }
        savePersisted()
        return {
            values.putAll(before)
            stored.clear()
            stored.putAll(storedBefore)
            prefs.edit().putString(KEY_VALUES, blob).apply()
        }
    }

    private fun loadPersisted() {
        val saved = prefs.getString(KEY_VALUES, null) ?: return
        val json = runCatching { JSONObject(saved) }.getOrNull() ?: return
        for (option in OPTIONS.filter { it.persist }) {
            if (!json.has(option.key)) continue
            val raw = json.get(option.key)
            val value = when (option.type) {
                OptionType.Bool -> raw as? Boolean ?: continue
                is OptionType.Number -> (raw as? Number)?.toInt() ?: continue
                else -> (raw as? String)?.let { option.parse(it) } ?: continue
            }
            values[option.key] = value
            stored[option.key] = value
        }
    }

    private fun savePersisted() {
        val json = JSONObject()
        for (option in OPTIONS.filter { it.persist && stored.containsKey(it.key) }) {
            val value = stored[option.key]
            if (value != option.default) json.put(option.key, value)
        }
        prefs.edit().putString(KEY_VALUES, json.toString()).apply()
    }

    companion object {
        private const val PREFS = "amazon-chime-sdk-demo.preferences"
        private const val KEY_VALUES = "values"
        private const val KEY_NAME = "name"
        private const val KEY_DEVICE = "device."
        private const val KEY_LAST_BACKGROUND = "lastBackgroundEffect"
        private const val MAX_NAME = 55
    }
}
