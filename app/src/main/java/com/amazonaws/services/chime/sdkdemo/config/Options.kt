/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.config

enum class Audience { User, Developer }

enum class Applies { Live, Join, Create }

enum class Group(val label: String) {
    General("General"),
    Audio("Audio"),
    Video("Video"),
    Captions("Captions"),
    MeetingCreation("Meeting creation"),
    Replica("Replica meeting"),
    AttendeeCreation("Attendee creation"),
    Hidden("")
}

sealed class OptionType {
    object Bool : OptionType()
    data class Select(val choices: List<Pair<String, String>>, val segmented: Boolean = false) : OptionType()
    data class Text(val placeholder: String = "", val pattern: Regex? = null, val multiline: Boolean = false) : OptionType()
    data class Number(val min: Int, val max: Int, val placeholder: String = "") : OptionType()
}

class Option(
    val key: String,
    val param: String,
    val label: String,
    val type: OptionType,
    val default: Any?,
    val audience: Audience = Audience.User,
    val group: Group = Group.Hidden,
    val applies: Applies = Applies.Live,
    val persist: Boolean = false,
    val linkable: Boolean = true,
    val help: String? = null,
    val section: String? = null,
    val showIf: ((DemoConfig) -> Boolean)? = null
) {
    fun parse(raw: String): Any? = when (type) {
        OptionType.Bool -> when (raw.lowercase()) {
            "", "1", "true" -> true
            "0", "false" -> false
            else -> null
        }
        is OptionType.Select -> raw.takeIf { v -> type.choices.any { it.first == v } }
        is OptionType.Text -> raw.takeIf { type.pattern == null || type.pattern.matches(it) }
        is OptionType.Number -> raw.toIntOrNull()?.takeIf { it in type.min..type.max }
    }

    fun serialize(value: Any?): String = when (value) {
        is Boolean -> if (value) "1" else "0"
        null -> ""
        else -> value.toString()
    }
}

private val capabilityChoices = listOf(
    "SendReceive" to "Send and receive",
    "Send" to "Send only",
    "Receive" to "Receive only",
    "None" to "None"
)

private val transcribeOn: (DemoConfig) -> Boolean = { it.string("transcriptionEngine") == "transcribe" }

val OPTIONS: List<Option> = listOf(
    Option("theme", "theme", "Appearance", OptionType.Select(listOf("auto" to "Match system", "dark" to "Dark", "light" to "Light")), "auto", group = Group.General, persist = true),
    Option("logLevel", "log-level", "SDK log level", OptionType.Select(listOf("debug" to "Debug", "info" to "Info", "warn" to "Warning", "error" to "Error", "off" to "Off")), "debug", Audience.Developer, Group.General, Applies.Join),
    Option("serverUrl", "server-url", "Server URL", OptionType.Text("https://…/Prod/"), "", Audience.Developer, Group.General, Applies.Join, persist = true, linkable = false, help = "The demo server that creates meetings. Empty uses the one built into the app."),
    Option(
        "joinInfoOverride", "join-info-override", "Override join info", OptionType.Text(multiline = true), "", Audience.Developer, Group.General, Applies.Join, linkable = false,
        help = "Join a meeting created outside the demo server: paste {\"JoinInfo\": {\"Meeting\": <GetMeeting response>, \"Attendee\": <CreateAttendee response>}}. Continue then skips the demo server. Clear it to join normally."
    ),
    Option("joinMuted", "join-muted", "Join muted", OptionType.Bool, false, applies = Applies.Join, persist = true),
    Option("cameraOnAtJoin", "camera-on", "Join with camera on", OptionType.Bool, true, applies = Applies.Join, persist = true),
    Option("mirrorSelfView", "mirror", "Mirror my video", OptionType.Bool, true, persist = true),
    Option("noiseSuppression", "voice-focus", "Noise suppression (Amazon Voice Focus)", OptionType.Bool, false, group = Group.Audio, persist = true),
    Option("echoReduction", "echo-reduction", "Echo reduction", OptionType.Bool, false, group = Group.Audio, applies = Applies.Create),
    Option("audioMode", "audio-mode", "Audio mode", OptionType.Select(listOf("stereo48k" to "Stereo 48 kHz", "mono48k" to "Mono 48 kHz", "mono16k" to "Mono 16 kHz")), "stereo48k", Audience.Developer, Group.Audio, Applies.Join),
    Option("audioDevices", "audio-devices", "Audio devices", OptionType.Select(listOf("inputAndOutput" to "Input and output", "outputOnly" to "Output only", "none" to "None")), "inputAndOutput", Audience.Developer, Group.Audio, Applies.Join),
    Option("disableAudioRedundancy", "disable-audio-redundancy", "Disable audio redundancy (RED)", OptionType.Bool, false, Audience.Developer, Group.Audio, Applies.Join),
    Option("reconnectTimeoutMs", "reconnect-timeout-ms", "Reconnect timeout (ms)", OptionType.Number(0, 600000, "180000"), null, Audience.Developer, Group.Audio, Applies.Join),
    Option("videoOnlyStage", "video-only", "Show only people with video", OptionType.Bool, false, group = Group.Video, persist = true, help = "Leave the name tiles of people with their camera off out of the stage.", section = "Options"),
    Option("backgroundEffect", "background", "Background", OptionType.Select(listOf("none" to "None", "blur" to "Blur", "color" to "Color", "image" to "Image")), "none", group = Group.Video, persist = true, section = "Background"),
    Option("backgroundBlurStrength", "background-blur", "Blur strength", OptionType.Select(listOf("low" to "Light", "medium" to "Medium", "high" to "Strong"), segmented = true), "medium", group = Group.Video, persist = true, section = "Background", showIf = { it.string("backgroundEffect") == "blur" }),
    Option("backgroundColor", "background-color", "Background color", OptionType.Text(pattern = Regex("^#[0-9a-f]{6}$")), "#1d4ed8", persist = true),
    Option("backgroundImage", "background-image", "Background image", OptionType.Text(pattern = Regex("^image-[0-9]+$")), "", persist = true, linkable = false),
    Option("optimizeForVideoClip", "optimize-for-video-clip", "Optimize for video clip", OptionType.Bool, false, linkable = false),
    Option("maxContentShare", "max-content-share", "Allow the maximum number of simultaneous content shares", OptionType.Bool, false, Audience.Developer, Group.Video, section = "Content share"),
    Option("captionsSize", "captions-size", "Caption size", OptionType.Select(listOf("small" to "Small", "medium" to "Medium", "large" to "Large"), segmented = true), "medium", group = Group.Captions, persist = true),
    Option(
        "captionsLanguage", "captions-language", "Captions language",
        OptionType.Select(
            listOf(
                "en-US" to "English (US)", "en-GB" to "English (UK)", "en-AU" to "English (Australia)", "es-US" to "Spanish (US)",
                "fr-CA" to "French (Canada)", "fr-FR" to "French (France)", "it-IT" to "Italian", "de-DE" to "German",
                "pt-BR" to "Portuguese (Brazil)", "ja-JP" to "Japanese", "ko-KR" to "Korean", "zh-CN" to "Chinese (Simplified)",
                "hi-IN" to "Hindi", "th-TH" to "Thai"
            )
        ),
        "en-US", group = Group.Captions, persist = true, help = "Used when you start captions. Applies to the next start.",
        showIf = { transcribeOn(it) && !it.bool("transcriptionIdentifyLanguage") }
    ),
    Option("transcriptionEngine", "transcription-engine", "Transcription engine", OptionType.Select(listOf("transcribe" to "Amazon Transcribe", "transcribe_medical" to "Amazon Transcribe Medical")), "transcribe", Audience.Developer, Group.Captions),
    Option(
        "transcriptionRegion", "transcription-region", "Transcription region",
        OptionType.Select(
            listOf(
                "auto" to "Automatic", "" to "Not specified", "us-east-1" to "us-east-1", "us-east-2" to "us-east-2", "us-west-2" to "us-west-2",
                "ap-northeast-1" to "ap-northeast-1", "ap-northeast-2" to "ap-northeast-2", "ap-southeast-1" to "ap-southeast-1", "ap-southeast-2" to "ap-southeast-2",
                "ca-central-1" to "ca-central-1", "eu-central-1" to "eu-central-1", "eu-west-1" to "eu-west-1", "eu-west-2" to "eu-west-2", "sa-east-1" to "sa-east-1"
            )
        ),
        "auto", Audience.Developer, Group.Captions
    ),
    Option("transcriptionIdentifyLanguage", "transcription-identify-language", "Identify the spoken language automatically", OptionType.Bool, false, Audience.Developer, Group.Captions, showIf = transcribeOn),
    Option("transcriptionLanguageOptions", "transcription-language-options", "Language options", OptionType.Text("en-US,es-US"), "", Audience.Developer, Group.Captions, showIf = { transcribeOn(it) && it.bool("transcriptionIdentifyLanguage") }),
    Option("transcriptionPreferredLanguage", "transcription-preferred-language", "Preferred language", OptionType.Text("en-US"), "", Audience.Developer, Group.Captions, showIf = { transcribeOn(it) && it.bool("transcriptionIdentifyLanguage") }),
    Option("transcriptionCustomLanguageModel", "transcription-language-model", "Custom language model", OptionType.Text("Model name (optional)"), "", Audience.Developer, Group.Captions, showIf = { transcribeOn(it) && !it.bool("transcriptionIdentifyLanguage") }),
    Option("transcriptionPartialStabilization", "transcription-partial-stabilization", "Partial results stabilization", OptionType.Bool, false, Audience.Developer, Group.Captions, showIf = transcribeOn),
    Option("transcriptionStability", "transcription-stability", "Stability", OptionType.Select(listOf("" to "Default (high)", "low" to "Low", "medium" to "Medium", "high" to "High")), "", Audience.Developer, Group.Captions, showIf = { transcribeOn(it) && it.bool("transcriptionPartialStabilization") }),
    Option("transcriptionPiiIdentification", "transcription-pii-identification", "Identify personal information (PII, or PHI for Transcribe Medical)", OptionType.Bool, false, Audience.Developer, Group.Captions, showIf = { !transcribeOn(it) || !it.bool("transcriptionIdentifyLanguage") }),
    Option("transcriptionPiiRedaction", "transcription-pii-redaction", "Redact personal information (PII)", OptionType.Bool, false, Audience.Developer, Group.Captions, showIf = { transcribeOn(it) && !it.bool("transcriptionIdentifyLanguage") && !it.bool("transcriptionPiiIdentification") }),
    Option("transcriptionPiiEntityTypes", "transcription-pii-entity-types", "PII entity types", OptionType.Text("All"), "", Audience.Developer, Group.Captions, help = "Comma-separated, e.g. NAME,PHONE,SSN. Empty means all.", showIf = { transcribeOn(it) && (it.bool("transcriptionPiiIdentification") || it.bool("transcriptionPiiRedaction")) }),
    Option("videoMaxResolution", "video-max-resolution", "Meeting maximum camera resolution", OptionType.Select(listOf("none" to "Camera video disabled", "hd" to "HD 720p", "fhd" to "FHD 1080p (requires max attendees)")), "hd", Audience.Developer, Group.MeetingCreation, Applies.Create, showIf = { !it.bool("replicaMeeting") }),
    Option("contentMaxResolution", "content-max-resolution", "Meeting maximum content share resolution", OptionType.Select(listOf("none" to "Content share disabled", "fhd" to "FHD 1080p", "uhd" to "UHD 2160p (requires max attendees)")), "fhd", Audience.Developer, Group.MeetingCreation, Applies.Create, showIf = { !it.bool("replicaMeeting") }),
    Option("maxAttendeeCount", "max-attendees", "Maximum attendees (1 - 250)", OptionType.Number(1, 250, "Service default"), null, Audience.Developer, Group.MeetingCreation, Applies.Create, showIf = { !it.bool("replicaMeeting") }),
    Option("replicaMeeting", "replica", "Create meeting as a replica", OptionType.Bool, false, Audience.Developer, Group.Replica, Applies.Create, help = "The meeting creation options do not apply to a replica."),
    Option("primaryMeetingId", "primary-meeting", "Primary meeting title or ID", OptionType.Text(), "", Audience.Developer, Group.Replica, Applies.Create, showIf = { it.bool("replicaMeeting") }),
    Option("audioCapability", "audio-capability", "Attendee audio capability", OptionType.Select(capabilityChoices, segmented = true), "SendReceive", Audience.Developer, Group.AttendeeCreation, Applies.Join),
    Option("videoCapability", "video-capability", "Attendee video capability", OptionType.Select(capabilityChoices, segmented = true), "SendReceive", Audience.Developer, Group.AttendeeCreation, Applies.Join),
    Option("contentCapability", "content-capability", "Attendee content capability", OptionType.Select(capabilityChoices, segmented = true), "SendReceive", Audience.Developer, Group.AttendeeCreation, Applies.Join),
    Option("developerMode", "dev", "Show developer options", OptionType.Bool, false, persist = true)
)

val OPTIONS_BY_KEY: Map<String, Option> = OPTIONS.associateBy { it.key }

val REGIONS: List<Pair<String, String>> = listOf(
    "us-east-1" to "United States (N. Virginia)",
    "ap-northeast-1" to "Japan (Tokyo)",
    "ap-southeast-1" to "Singapore",
    "af-south-1" to "South Africa (Cape Town)",
    "eu-south-1" to "Italy (Milan)",
    "ap-south-1" to "India (Mumbai)",
    "ap-northeast-2" to "South Korea (Seoul)",
    "ap-southeast-2" to "Australia (Sydney)",
    "ca-central-1" to "Canada",
    "eu-central-1" to "Germany (Frankfurt)",
    "eu-north-1" to "Sweden (Stockholm)",
    "eu-west-1" to "Ireland",
    "eu-west-2" to "United Kingdom (London)",
    "eu-west-3" to "France (Paris)",
    "sa-east-1" to "Brazil (São Paulo)",
    "il-central-1" to "Israel (Tel Aviv)",
    "us-east-2" to "United States (Ohio)",
    "us-west-1" to "United States (N. California)",
    "us-west-2" to "United States (Oregon)",
    "us-gov-west-1" to "GovCloud (US-West)",
    "us-gov-east-1" to "GovCloud (US-East)"
)

fun regionName(code: String): String = REGIONS.firstOrNull { it.first == code }?.second ?: code
