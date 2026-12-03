/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.session

import com.amazonaws.services.chime.sdkdemo.config.DemoConfig
import com.amazonaws.services.chime.sdkdemo.config.Strings
import org.json.JSONObject

/** What the demo server's `start_transcription` route takes, built from the Captions settings. */
class TranscriptionRequest(val engine: String, val language: String?, val region: String, val params: JSONObject) {
    companion object {
        fun from(config: DemoConfig): TranscriptionRequest {
            val engine = config.string("transcriptionEngine")
            val params = JSONObject()
            fun assign(key: String, option: String) {
                config.string(option).trim().takeIf { it.isNotEmpty() }?.let { params.put(key, it) }
            }
            var language: String? = null
            if (engine == "transcribe_medical") {
                language = "en-US"
                if (config.bool("transcriptionPiiIdentification")) params.put("contentIdentificationType", "PHI")
            } else if (config.bool("transcriptionIdentifyLanguage")) {
                val options = config.string("transcriptionLanguageOptions").split(",").map { it.trim() }.filter { it.isNotEmpty() }
                require(options.size >= 2) { Strings.languageOptionsNeedTwo }
                params.put("identifyLanguage", true)
                params.put("languageOptions", options.joinToString(","))
                assign("preferredLanguage", "transcriptionPreferredLanguage")
            } else {
                language = config.string("captionsLanguage")
                if (config.bool("transcriptionPiiIdentification")) {
                    params.put("contentIdentificationType", "PII")
                } else if (config.bool("transcriptionPiiRedaction")) {
                    params.put("contentRedactionType", "PII")
                }
                if (params.has("contentIdentificationType") || params.has("contentRedactionType")) assign("piiEntityTypes", "transcriptionPiiEntityTypes")
                assign("languageModelName", "transcriptionCustomLanguageModel")
            }
            if (engine == "transcribe" && config.bool("transcriptionPartialStabilization")) {
                params.put("enablePartialResultsStability", true)
                assign("partialResultsStability", "transcriptionStability")
            }
            return TranscriptionRequest(engine, language, config.string("transcriptionRegion"), params)
        }
    }
}
